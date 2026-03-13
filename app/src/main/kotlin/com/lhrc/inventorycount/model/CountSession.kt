package com.lhrc.inventorycount.model

import java.time.LocalDate
import java.time.LocalDateTime

enum class SessionStatus { ACTIVE, FINAL }

data class CountSession(
    val countSessionId: Int,
    val inventoryId: Int,
    val initiatedBy: Int,
    val majorCategoryId: Int,
    val startedAt: LocalDateTime,
    val status: SessionStatus,
    val countDate: LocalDate,
    val finalizedAt: LocalDateTime? = null,
    val finalizedBy: Int? = null
)
