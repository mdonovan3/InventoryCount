package com.lhrc.inventorycount.model

import java.time.LocalDateTime

enum class RoomAssignmentStatus { AVAILABLE, LOCKED, COMPLETED, ADMIN_RELEASED }

data class RoomAssignment(
    val countRoomAssignmentId: Int,
    val countSessionId: Int,
    val roomId: Int,
    val roomName: String,
    val lockedByUserId: Int?,
    val lockedByUsername: String?,
    val status: RoomAssignmentStatus,
    val lockedAt: LocalDateTime?,
    val completedAt: LocalDateTime?
)
