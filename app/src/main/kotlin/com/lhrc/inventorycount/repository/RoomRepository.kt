package com.lhrc.inventorycount.repository

import com.lhrc.inventorycount.db.DatabaseHelper
import com.lhrc.inventorycount.model.RoomAssignment
import com.lhrc.inventorycount.model.RoomAssignmentStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomRepository(private val restaurantId: String) {

    suspend fun getRoomsWithStatus(sessionId: Int): List<RoomAssignment> =
        withContext(Dispatchers.IO) {
            DatabaseHelper.getConnection(restaurantId).use { conn ->
                val rs = conn.prepareStatement("""
                    SELECT r.room_id, r.room_name,
                           COALESCE(cra.count_room_assignment_id, 0) AS count_room_assignment_id,
                           cra.locked_by_user_id,
                           COALESCE(cra.status, 'available') AS status,
                           cra.locked_at, cra.completed_at,
                           u.username AS locked_by_username
                    FROM rooms r
                    LEFT JOIN count_room_assignments cra
                        ON cra.room_id = r.room_id AND cra.count_session_id = ?
                    LEFT JOIN users u ON u.id = cra.locked_by_user_id
                    ORDER BY r.room_name
                """).apply { setInt(1, sessionId) }.executeQuery()

                val list = mutableListOf<RoomAssignment>()
                while (rs.next()) {
                    list.add(RoomAssignment(
                        countRoomAssignmentId = rs.getInt("count_room_assignment_id"),
                        countSessionId        = sessionId,
                        roomId                = rs.getInt("room_id"),
                        roomName              = rs.getString("room_name"),
                        lockedByUserId        = rs.getInt("locked_by_user_id").takeIf { !rs.wasNull() },
                        lockedByUsername      = rs.getString("locked_by_username"),
                        status                = when (rs.getString("status").uppercase()) {
                            "LOCKED"         -> RoomAssignmentStatus.LOCKED
                            "COMPLETED"      -> RoomAssignmentStatus.COMPLETED
                            "ADMIN_RELEASED" -> RoomAssignmentStatus.ADMIN_RELEASED
                            else             -> RoomAssignmentStatus.AVAILABLE
                        },
                        lockedAt     = rs.getTimestamp("locked_at")?.toLocalDateTime(),
                        completedAt  = rs.getTimestamp("completed_at")?.toLocalDateTime()
                    ))
                }
                list
            }
        }

    /** Returns the assignment id. Throws if room is already locked. */
    suspend fun claimRoom(sessionId: Int, roomId: Int, userId: Int): Int =
        withContext(Dispatchers.IO) {
            DatabaseHelper.getConnection(restaurantId).use { conn ->
                conn.autoCommit = false
                try {
                    val checkRs = conn.prepareStatement("""
                        SELECT count_room_assignment_id, status
                        FROM count_room_assignments
                        WHERE count_session_id = ? AND room_id = ?
                        FOR UPDATE
                    """).apply { setInt(1, sessionId); setInt(2, roomId) }.executeQuery()

                    val assignmentId: Int
                    if (checkRs.next()) {
                        if (checkRs.getString("status") == "locked")
                            error("Room is already locked by another user")
                        assignmentId = checkRs.getInt("count_room_assignment_id")
                        conn.prepareStatement("""
                            UPDATE count_room_assignments
                            SET locked_by_user_id = ?, status = 'locked', locked_at = now()
                            WHERE count_room_assignment_id = ?
                        """).apply { setInt(1, userId); setInt(2, assignmentId) }.executeUpdate()
                    } else {
                        val rs = conn.prepareStatement("""
                            INSERT INTO count_room_assignments
                                (count_session_id, room_id, locked_by_user_id, status, locked_at)
                            VALUES (?, ?, ?, 'locked', now())
                            RETURNING count_room_assignment_id
                        """).apply {
                            setInt(1, sessionId); setInt(2, roomId); setInt(3, userId)
                        }.executeQuery()
                        rs.next()
                        assignmentId = rs.getInt(1)
                    }
                    conn.commit()
                    assignmentId
                } catch (e: Exception) {
                    conn.rollback(); throw e
                } finally {
                    conn.autoCommit = true
                }
            }
        }

    suspend fun releaseRoom(assignmentId: Int, userId: Int) =
        withContext(Dispatchers.IO) {
            DatabaseHelper.getConnection(restaurantId).use { conn ->
                conn.prepareStatement("""
                    UPDATE count_room_assignments
                    SET status = 'available', locked_by_user_id = null, locked_at = null
                    WHERE count_room_assignment_id = ? AND locked_by_user_id = ?
                """).apply { setInt(1, assignmentId); setInt(2, userId) }.executeUpdate()
            }
        }

    suspend fun adminReleaseRoom(assignmentId: Int, adminUserId: Int, reason: String) =
        withContext(Dispatchers.IO) {
            DatabaseHelper.getConnection(restaurantId).use { conn ->
                conn.autoCommit = false
                try {
                    conn.prepareStatement("""
                        UPDATE count_room_assignments
                        SET status = 'admin_released', released_by_user_id = ?,
                            released_at = now(), release_reason = ?
                        WHERE count_room_assignment_id = ?
                    """).apply {
                        setInt(1, adminUserId); setString(2, reason); setInt(3, assignmentId)
                    }.executeUpdate()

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
