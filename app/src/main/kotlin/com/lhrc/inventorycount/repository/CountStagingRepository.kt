package com.lhrc.inventorycount.repository

import com.lhrc.inventorycount.db.DatabaseHelper
import com.lhrc.inventorycount.model.CountEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

class CountStagingRepository(private val restaurantId: String) {

    suspend fun loadRoomEntries(
        assignmentId: Int,
        roomId: Int,
        countDate: LocalDate
    ): List<CountEntry> = withContext(Dispatchers.IO) {
        DatabaseHelper.getConnection(restaurantId).use { conn ->
            val rs = conn.prepareStatement("""
                SELECT
                    pila.product_instance_location_id,
                    pila.product_instance_id,
                    pi.inventory_name,
                    pila.location_column,
                    pila.location_row,
                    COALESCE(t.theoretical_on_hand, 0)  AS theoretical_on_hand,
                    COALESCE(t.bottle_sales, 0)          AS bottle_sales,
                    COALESCE(t.glass_sales, 0)           AS glass_sales,
                    COALESCE(t.purchases, 0)             AS purchases,
                    COALESCE(pi.unit_price, 0)           AS unit_price,
                    COALESCE(cs.quantity_counted,
                             t.theoretical_on_hand, 0)   AS quantity_counted,
                    cs.count_staging_id
                FROM product_instance_location_associations pila
                JOIN product_instances pi
                    ON pi.product_instance_id = pila.product_instance_id
                LEFT JOIN get_theoreticals_active_product_instances_only(?) t
                    ON t.product_instance_location_id = pila.product_instance_location_id
                LEFT JOIN count_staging cs
                    ON cs.product_instance_location_id = pila.product_instance_location_id
                    AND cs.count_room_assignment_id = ?
                WHERE pila.location_room_id = ?
                  AND pila.active_location = true
                  AND pi.active = true
                ORDER BY pila.location_column, pila.location_row, pi.inventory_name
            """).apply {
                setDate(1, java.sql.Date.valueOf(countDate))
                setInt(2, assignmentId)
                setInt(3, roomId)
            }.executeQuery()

            val list = mutableListOf<CountEntry>()
            while (rs.next()) {
                list.add(CountEntry(
                    productInstanceLocationId = rs.getInt("product_instance_location_id"),
                    productInstanceId         = rs.getInt("product_instance_id"),
                    inventoryName             = rs.getString("inventory_name"),
                    locationColumn            = rs.getInt("location_column"),
                    locationRow               = rs.getInt("location_row"),
                    theoreticalOnHand         = rs.getDouble("theoretical_on_hand"),
                    bottleSales               = rs.getDouble("bottle_sales"),
                    glassSales                = rs.getDouble("glass_sales"),
                    purchases                 = rs.getDouble("purchases"),
                    unitPrice                 = rs.getDouble("unit_price"),
                    quantityCounted           = rs.getDouble("quantity_counted"),
                    stagingId                 = rs.getInt("count_staging_id").takeIf { !rs.wasNull() }
                ))
            }
            list
        }
    }

    suspend fun upsertEntry(assignmentId: Int, entry: CountEntry) =
        withContext(Dispatchers.IO) {
            DatabaseHelper.getConnection(restaurantId).use { conn ->
                conn.prepareStatement("""
                    INSERT INTO count_staging
                        (count_room_assignment_id, product_instance_location_id, quantity_counted)
                    VALUES (?, ?, ?)
                    ON CONFLICT (count_room_assignment_id, product_instance_location_id)
                    DO UPDATE SET quantity_counted = EXCLUDED.quantity_counted,
                                  updated_at = now()
                """).apply {
                    setInt(1, assignmentId)
                    setInt(2, entry.productInstanceLocationId)
                    setDouble(3, entry.quantityCounted)
                }.executeUpdate()
            }
        }

    /** Atomic: validate lock still held → insert to inventory_details → clear staging → mark complete */
    suspend fun completeRoomCount(
        assignmentId: Int,
        inventoryId: Int,
        entries: List<CountEntry>
    ) = withContext(Dispatchers.IO) {
        DatabaseHelper.getConnection(restaurantId).use { conn ->
            conn.autoCommit = false
            try {
                // Guard: verify lock is still ours (not admin_released)
                val checkRs = conn.prepareStatement("""
                    SELECT status FROM count_room_assignments
                    WHERE count_room_assignment_id = ? FOR UPDATE
                """).apply { setInt(1, assignmentId) }.executeQuery()

                check(checkRs.next() && checkRs.getString("status") == "locked") {
                    "Room was released by admin — count cannot be submitted"
                }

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

                conn.prepareStatement("""
                    UPDATE count_room_assignments
                    SET status = 'completed', completed_at = now()
                    WHERE count_room_assignment_id = ?
                """).apply { setInt(1, assignmentId) }.executeUpdate()

                conn.prepareStatement("""
                    DELETE FROM count_staging WHERE count_room_assignment_id = ?
                """).apply { setInt(1, assignmentId) }.executeUpdate()

                conn.commit()
            } catch (e: Exception) {
                conn.rollback(); throw e
            } finally {
                conn.autoCommit = true
            }
        }
    }
}
