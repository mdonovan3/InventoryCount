package com.lhrc.inventorycount.model

import java.time.LocalDate
import java.time.LocalTime

// Level 2: one row per date+check for a product instance
data class CheckSummary(
    val dateOfSale: LocalDate,
    val checkNum: Int,
    val servers: String,
    val bottles: Int,
    val glasses: Int,
    val revenue: Double
)

// Level 3: individual line items within a check
data class CheckItem(
    val timeOfSale: LocalTime?,
    val serverName: String,
    val menuPrice: Double,
    val bottles: Int,
    val glasses: Int,
    val numSold: Int,
    val revenue: Double,
    val deletion: Int,
    val overring: Int,
    val delUserFirst: String?,
    val delUserLast: String?
) {
    val isVoided: Boolean get() = deletion != 0 || overring != 0
}
