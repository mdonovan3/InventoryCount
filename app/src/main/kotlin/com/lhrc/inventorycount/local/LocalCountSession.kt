package com.lhrc.inventorycount.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LocalSessionStatus { COUNTING, SUBMITTED, SUBMIT_FAILED }

@Entity(tableName = "local_count_sessions")
data class LocalCountSession(
    @PrimaryKey
    val assignmentId: Int,
    val countSessionId: Int,
    val inventoryId: Int,
    val roomId: Int,
    val roomName: String,
    val countDate: String,        // ISO-8601 string (LocalDate.toString())
    val restaurantId: String,
    val status: String = LocalSessionStatus.COUNTING.name,
    val createdAt: Long = System.currentTimeMillis()
)
