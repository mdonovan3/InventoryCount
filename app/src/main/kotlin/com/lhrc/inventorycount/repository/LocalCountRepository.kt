package com.lhrc.inventorycount.repository

import com.lhrc.inventorycount.local.LocalCountDao
import com.lhrc.inventorycount.local.LocalCountEntry
import com.lhrc.inventorycount.local.LocalCountSession
import com.lhrc.inventorycount.local.LocalSessionStatus
import com.lhrc.inventorycount.model.CountEntry

class LocalCountRepository(private val dao: LocalCountDao) {

    suspend fun saveRoomSnapshot(session: LocalCountSession, entries: List<LocalCountEntry>) {
        dao.insertSession(session)
        dao.insertEntries(entries)
    }

    suspend fun getSession(assignmentId: Int): LocalCountSession? =
        dao.getSession(assignmentId)

    suspend fun getActiveSession(restaurantId: String): LocalCountSession? =
        dao.getActiveSession(restaurantId)

    suspend fun getEntries(assignmentId: Int): List<CountEntry> =
        dao.getEntries(assignmentId).map { it.toCountEntry() }

    suspend fun updateCount(assignmentId: Int, entry: CountEntry) =
        dao.updateCount(assignmentId, entry.productInstanceLocationId, entry.quantityCounted)

    suspend fun markSubmitted(assignmentId: Int) =
        dao.updateSessionStatus(assignmentId, LocalSessionStatus.SUBMITTED.name)

    suspend fun markFailed(assignmentId: Int) =
        dao.updateSessionStatus(assignmentId, LocalSessionStatus.SUBMIT_FAILED.name)

    suspend fun deleteSession(assignmentId: Int) =
        dao.deleteSession(assignmentId)

    private fun LocalCountEntry.toCountEntry() = CountEntry(
        productInstanceLocationId = productInstanceLocationId,
        productInstanceId         = productInstanceId,
        inventoryName             = inventoryName,
        locationColumn            = locationColumn,
        locationRow               = locationRow,
        theoreticalOnHand         = theoreticalOnHand,
        unitPrice                 = unitPrice,
        bottleSales               = bottleSales,
        glassSales                = glassSales,
        purchases                 = purchases,
        quantityCounted           = quantityCounted
    )
}
