package com.lhrc.inventorycount.repository

import com.lhrc.inventorycount.db.DatabaseHelper
import com.lhrc.inventorycount.local.LocalCountEntry
import com.lhrc.inventorycount.model.CountEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Handles server-side data operations for counting:
 *  - Pulling room snapshot from server at claim time (saved locally by caller)
 *  - Submitting completed local counts to inventory_details
 */
class CountStagingRepository(private val restaurantId: String) {

    /**
     * Pull all items + theoreticals for a room at claim time.
     * Called once when user claims a room; result is saved to local DB.
     */
    suspend fun pullRoomSnapshot(
        roomId: Int,
        countDate: LocalDate
    ): List<LocalCountEntry> = withContext(Dispatchers.IO) {
        DatabaseHelper.getConnection(restaurantId).use { conn ->
            val rs = conn.prepareStatement("""
                SELECT
                    pila.product_instance_location_id,
                    pila.product_instance_id,
                    pi.inventory_name,
                    pila.location_column,
                    pila.location_row,
                    COALESCE(t.theoretical_on_hand, 0) AS theoretical_on_hand,
                    COALESCE(t.bottle_sales,         0) AS bottle_sales,
                    COALESCE(t.glass_sales,          0) AS glass_sales,
                    COALESCE(t.purchases,            0) AS purchases,
                    COALESCE(pi.unit_price,          0) AS unit_price
                FROM product_instance_location_associations pila
                JOIN product_instances pi
                    ON pi.product_instance_id = pila.product_instance_id
                LEFT JOIN get_theoreticals_active_product_instances_only(?) t
                    ON t.product_instance_location_id = pila.product_instance_location_id
                WHERE pila.location_room_id = ?
                  AND pila.active_location  = true
                  AND pi.active             = true
                ORDER BY pila.location_column, pila.location_row, pi.inventory_name
            """).apply {
                setDate(1, java.sql.Date.valueOf(countDate))
                setInt(2, roomId)
            }.executeQuery()

            val list = mutableListOf<LocalCountEntry>()
            while (rs.next()) {
                val theoretical = rs.getDouble("theoretical_on_hand")
                list.add(LocalCountEntry(
                    assignmentId              = 0, // filled in by caller after claim
                    productInstanceLocationId = rs.getInt("product_instance_location_id"),
                    productInstanceId         = rs.getInt("product_instance_id"),
                    inventoryName             = rs.getString("inventory_name"),
                    locationColumn            = rs.getInt("location_column"),
                    locationRow               = rs.getInt("location_row"),
                    theoreticalOnHand         = theoretical,
                    unitPrice                 = rs.getDouble("unit_price"),
                    bottleSales               = rs.getDouble("bottle_sales"),
                    glassSales                = rs.getDouble("glass_sales"),
                    purchases                 = rs.getDouble("purchases"),
                    quantityCounted           = theoretical  // pre-fill with theoretical
                ))
            }
            list
        }
    }

    /**
     * Atomic submit: verify lock still held → insert all entries to inventory_details
     * → mark assignment complete. Reads data from [entries] (sourced from local DB).
     */
    suspend fun submitRoomCount(
        assignmentId: Int,
        inventoryId: Int,
        entries: List<CountEntry>
    ) = withContext(Dispatchers.IO) {
        DatabaseHelper.getConnection(restaurantId).use { conn ->
            conn.autoCommit = false
            try {
                // Guard: verify the room lock is still ours
                val check = conn.prepareStatement("""
                    SELECT status FROM count_room_assignments
                    WHERE count_room_assignment_id = ? FOR UPDATE
                """).apply { setInt(1, assignmentId) }.executeQuery()

                check(check.next() && check.getString("status") == "locked") {
                    "Room was released by admin — count cannot be submitted"
                }

                // Insert / upsert all entries to inventory_details
                val upsert = conn.prepareStatement("""
                    INSERT INTO inventory_details
                        (inventory_id, product_instance_id, product_instance_location_id,
                         quantity_counted, theoretical_quantity, product_cost, is_keyed)
                    VALUES (?, ?, ?, ?, ?, ?, true)
                    ON CONFLICT (inventory_id, product_instance_location_id)
                    DO UPDATE SET quantity_counted     = EXCLUDED.quantity_counted,
                                  theoretical_quantity = EXCLUDED.theoretical_quantity,
                                  product_cost         = EXCLUDED.product_cost
                """)
                for (e in entries) {
                    upsert.setInt(1, inventoryId)
                    upsert.setInt(2, e.productInstanceId)
                    upsert.setInt(3, e.productInstanceLocationId)
                    upsert.setDouble(4, e.quantityCounted)
                    upsert.setDouble(5, e.theoreticalOnHand)
                    upsert.setDouble(6, e.unitPrice)
                    upsert.addBatch()
                }
                upsert.executeBatch()

                // Mark room assignment complete
                conn.prepareStatement("""
                    UPDATE count_room_assignments
                    SET status = 'completed', completed_at = now()
                    WHERE count_room_assignment_id = ?
                """).apply { setInt(1, assignmentId) }.executeUpdate()

                conn.commit()
            } catch (e: Exception) {
                conn.rollback()
                throw e
            } finally {
                conn.autoCommit = true
            }
        }
    }
}
