package com.lhrc.inventorycount.local

import androidx.room.*

@Dao
interface LocalCountDao {

    // Sessions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: LocalCountSession)

    @Query("SELECT * FROM local_count_sessions WHERE assignmentId = :assignmentId")
    suspend fun getSession(assignmentId: Int): LocalCountSession?

    @Query("SELECT * FROM local_count_sessions WHERE restaurantId = :restaurantId AND status = 'COUNTING' ORDER BY createdAt DESC LIMIT 1")
    suspend fun getActiveSession(restaurantId: String): LocalCountSession?

    @Query("UPDATE local_count_sessions SET status = :status WHERE assignmentId = :assignmentId")
    suspend fun updateSessionStatus(assignmentId: Int, status: String)

    // Entries
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<LocalCountEntry>)

    @Query("SELECT * FROM local_count_entries WHERE assignmentId = :assignmentId ORDER BY locationColumn, locationRow, inventoryName")
    suspend fun getEntries(assignmentId: Int): List<LocalCountEntry>

    @Query("""
        UPDATE local_count_entries
        SET quantityCounted = :qty
        WHERE assignmentId = :assignmentId
          AND productInstanceLocationId = :pilId
    """)
    suspend fun updateCount(assignmentId: Int, pilId: Int, qty: Double)

    @Query("DELETE FROM local_count_sessions WHERE assignmentId = :assignmentId")
    suspend fun deleteSession(assignmentId: Int)
}
