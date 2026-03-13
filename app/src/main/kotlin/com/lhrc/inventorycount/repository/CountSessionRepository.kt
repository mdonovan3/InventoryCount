package com.lhrc.inventorycount.repository

import com.lhrc.inventorycount.db.DatabaseHelper
import com.lhrc.inventorycount.model.CountSession
import com.lhrc.inventorycount.model.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Date
import java.time.LocalDate

// Feature flag: when true, admin can select major category at session start
const val FEATURE_MULTI_CATEGORY = false

class CountSessionRepository(private val restaurantId: String) {

    private suspend fun getWineMajorCategoryId(conn: java.sql.Connection): Int {
        val rs = conn.prepareStatement(
            "SELECT major_category_id FROM major_categories WHERE UPPER(major_category_name) = 'WINE' LIMIT 1"
        ).executeQuery()
        return if (rs.next()) rs.getInt(1) else error("Wine major category not found in $restaurantId")
    }

    suspend fun getActiveSession(): CountSession? = withContext(Dispatchers.IO) {
        DatabaseHelper.getConnection(restaurantId).use { conn ->
            val rs = conn.prepareStatement("""
                SELECT cs.count_session_id, cs.inventory_id, cs.initiated_by,
                       cs.major_category_id, cs.started_at, cs.status,
                       cs.finalized_at, cs.finalized_by, i.inventory_date
                FROM count_sessions cs
                JOIN inventories i ON cs.inventory_id = i.inventory_id
                WHERE cs.status = 'active'
                ORDER BY cs.started_at DESC LIMIT 1
            """).executeQuery()
            if (!rs.next()) return@withContext null
            rs.toCountSession()
        }
    }

    suspend fun initiateSession(adminUserId: Int, countDate: LocalDate): CountSession =
        withContext(Dispatchers.IO) {
            DatabaseHelper.getConnection(restaurantId).use { conn ->
                conn.autoCommit = false
                try {
                    val majorCategoryId = getWineMajorCategoryId(conn)

                    val invRs = conn.prepareStatement("""
                        INSERT INTO inventories
                            (inventory_date, counted_by_person_id, inventory_major_category_id,
                             for_cost_period, is_final)
                        VALUES (?, ?, ?, false, false)
                        RETURNING inventory_id
                    """).apply {
                        setDate(1, Date.valueOf(countDate))
                        setInt(2, adminUserId)
                        setInt(3, majorCategoryId)
                    }.executeQuery()
                    invRs.next()
                    val inventoryId = invRs.getInt(1)

                    val sessionRs = conn.prepareStatement("""
                        INSERT INTO count_sessions
                            (inventory_id, initiated_by, major_category_id, status)
                        VALUES (?, ?, ?, 'active')
                        RETURNING count_session_id, started_at
                    """).apply {
                        setInt(1, inventoryId)
                        setInt(2, adminUserId)
                        setInt(3, majorCategoryId)
                    }.executeQuery()
                    sessionRs.next()

                    conn.commit()
                    CountSession(
                        countSessionId  = sessionRs.getInt("count_session_id"),
                        inventoryId     = inventoryId,
                        initiatedBy     = adminUserId,
                        majorCategoryId = majorCategoryId,
                        startedAt       = sessionRs.getTimestamp("started_at").toLocalDateTime(),
                        status          = SessionStatus.ACTIVE,
                        countDate       = countDate
                    )
                } catch (e: Exception) {
                    conn.rollback(); throw e
                } finally {
                    conn.autoCommit = true
                }
            }
        }

    suspend fun finalizeSession(sessionId: Int, inventoryId: Int, adminUserId: Int) =
        withContext(Dispatchers.IO) {
            DatabaseHelper.getConnection(restaurantId).use { conn ->
                conn.autoCommit = false
                try {
                    conn.prepareStatement("""
                        UPDATE count_sessions
                        SET status = 'final', finalized_at = now(), finalized_by = ?
                        WHERE count_session_id = ?
                    """).apply { setInt(1, adminUserId); setInt(2, sessionId) }.executeUpdate()

                    conn.prepareStatement("""
                        UPDATE inventories SET is_final = true WHERE inventory_id = ?
                    """).apply { setInt(1, inventoryId) }.executeUpdate()

                    conn.commit()
                } catch (e: Exception) {
                    conn.rollback(); throw e
                } finally {
                    conn.autoCommit = true
                }
            }
        }

    suspend fun reopenSession(sessionId: Int, inventoryId: Int, newDate: LocalDate? = null) =
        withContext(Dispatchers.IO) {
            DatabaseHelper.getConnection(restaurantId).use { conn ->
                conn.autoCommit = false
                try {
                    conn.prepareStatement("""
                        UPDATE count_sessions
                        SET status = 'active', finalized_at = null, finalized_by = null
                        WHERE count_session_id = ?
                    """).apply { setInt(1, sessionId) }.executeUpdate()

                    if (newDate != null) {
                        conn.prepareStatement("""
                            UPDATE inventories SET is_final = false, inventory_date = ?
                            WHERE inventory_id = ?
                        """).apply {
                            setDate(1, Date.valueOf(newDate))
                            setInt(2, inventoryId)
                        }.executeUpdate()
                    } else {
                        conn.prepareStatement("""
                            UPDATE inventories SET is_final = false WHERE inventory_id = ?
                        """).apply { setInt(1, inventoryId) }.executeUpdate()
                    }
                    conn.commit()
                } catch (e: Exception) {
                    conn.rollback(); throw e
                } finally {
                    conn.autoCommit = true
                }
            }
        }

    private fun java.sql.ResultSet.toCountSession() = CountSession(
        countSessionId  = getInt("count_session_id"),
        inventoryId     = getInt("inventory_id"),
        initiatedBy     = getInt("initiated_by"),
        majorCategoryId = getInt("major_category_id"),
        startedAt       = getTimestamp("started_at").toLocalDateTime(),
        status          = if (getString("status") == "final") SessionStatus.FINAL else SessionStatus.ACTIVE,
        countDate       = getDate("inventory_date").toLocalDate(),
        finalizedAt     = getTimestamp("finalized_at")?.toLocalDateTime(),
        finalizedBy     = getInt("finalized_by").takeIf { !wasNull() }
    )
}
