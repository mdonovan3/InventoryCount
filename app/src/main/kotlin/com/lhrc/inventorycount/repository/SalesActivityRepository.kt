package com.lhrc.inventorycount.repository

import com.lhrc.inventorycount.db.DatabaseHelper
import com.lhrc.inventorycount.model.CheckItem
import com.lhrc.inventorycount.model.CheckSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

class SalesActivityRepository(private val restaurantId: String) {

    /** Level 2: check summaries for a product instance over the count period */
    suspend fun getCheckSummaries(
        productInstanceId: Int,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<CheckSummary> = withContext(Dispatchers.IO) {
        DatabaseHelper.getConnection(restaurantId).use { conn ->
            val rs = conn.prepareStatement("""
                SELECT
                    pc.date_of_sale,
                    pc.check_num,
                    string_agg(
                        DISTINCT COALESCE(NULLIF(TRIM(pc.user_name_first || ' ' || pc.user_name_last), ''), 'Unknown'),
                        ', '
                    ) AS servers,
                    SUM(CASE WHEN pc.is_inventory_unit = 'true'  THEN pc.num_sold ELSE 0 END)::integer AS bottles,
                    SUM(CASE WHEN pc.is_inventory_unit = 'false' THEN pc.num_sold ELSE 0 END)::integer AS glasses,
                    ROUND(SUM(pc.sales_amt), 2) AS revenue
                FROM pos_chkitems pc
                JOIN product_instance_location_associations pila
                    ON pila.product_instance_location_id = pc.product_instance_location_id
                WHERE pila.product_instance_id = ?
                  AND pc.date_of_sale BETWEEN ? AND ?
                  AND pc.deletion = 0
                GROUP BY pc.date_of_sale, pc.check_num
                ORDER BY pc.date_of_sale DESC, pc.check_num DESC
            """).apply {
                setInt(1, productInstanceId)
                setDate(2, java.sql.Date.valueOf(startDate))
                setDate(3, java.sql.Date.valueOf(endDate))
            }.executeQuery()

            val list = mutableListOf<CheckSummary>()
            while (rs.next()) {
                list.add(CheckSummary(
                    dateOfSale = rs.getDate("date_of_sale").toLocalDate(),
                    checkNum   = rs.getInt("check_num"),
                    servers    = rs.getString("servers") ?: "",
                    bottles    = rs.getInt("bottles"),
                    glasses    = rs.getInt("glasses"),
                    revenue    = rs.getDouble("revenue")
                ))
            }
            list
        }
    }

    /** Level 3: individual line items for a specific check */
    suspend fun getCheckItems(
        productInstanceId: Int,
        dateOfSale: LocalDate,
        checkNum: Int
    ): List<CheckItem> = withContext(Dispatchers.IO) {
        DatabaseHelper.getConnection(restaurantId).use { conn ->
            val rs = conn.prepareStatement("""
                SELECT
                    pc.time_of_sale,
                    COALESCE(NULLIF(TRIM(pc.user_name_first || ' ' || pc.user_name_last), ''), 'Unknown') AS server_name,
                    pc.menu_price,
                    pc.deletion,
                    pc.overring,
                    pc.del_user_first,
                    pc.del_user_last,
                    SUM(CASE WHEN pc.is_inventory_unit = 'true'  THEN pc.num_sold ELSE 0 END)::integer AS bottles,
                    SUM(CASE WHEN pc.is_inventory_unit = 'false' THEN pc.num_sold ELSE 0 END)::integer AS glasses,
                    SUM(pc.num_sold)::integer AS num_sold,
                    ROUND(SUM(pc.sales_amt), 2) AS revenue
                FROM pos_chkitems pc
                JOIN product_instance_location_associations pila
                    ON pila.product_instance_location_id = pc.product_instance_location_id
                WHERE pila.product_instance_id = ?
                  AND pc.date_of_sale = ?
                  AND pc.check_num    = ?
                GROUP BY pc.time_of_sale, server_name, pc.menu_price,
                         pc.deletion, pc.overring, pc.del_user_first, pc.del_user_last
                ORDER BY pc.time_of_sale
            """).apply {
                setInt(1, productInstanceId)
                setDate(2, java.sql.Date.valueOf(dateOfSale))
                setInt(3, checkNum)
            }.executeQuery()

            val list = mutableListOf<CheckItem>()
            while (rs.next()) {
                list.add(CheckItem(
                    timeOfSale    = rs.getTime("time_of_sale")?.toLocalTime(),
                    serverName    = rs.getString("server_name"),
                    menuPrice     = rs.getDouble("menu_price"),
                    bottles       = rs.getInt("bottles"),
                    glasses       = rs.getInt("glasses"),
                    numSold       = rs.getInt("num_sold"),
                    revenue       = rs.getDouble("revenue"),
                    deletion      = rs.getInt("deletion"),
                    overring      = rs.getInt("overring"),
                    delUserFirst  = rs.getString("del_user_first"),
                    delUserLast   = rs.getString("del_user_last")
                ))
            }
            list
        }
    }
}
