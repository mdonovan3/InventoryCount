package com.lhrc.inventorycount.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "local_count_entries",
    primaryKeys = ["assignmentId", "productInstanceLocationId"],
    foreignKeys = [ForeignKey(
        entity        = LocalCountSession::class,
        parentColumns = ["assignmentId"],
        childColumns  = ["assignmentId"],
        onDelete      = ForeignKey.CASCADE
    )],
    indices = [Index("assignmentId")]
)
data class LocalCountEntry(
    val assignmentId: Int,
    val productInstanceLocationId: Int,
    val productInstanceId: Int,
    val inventoryName: String,
    val locationColumn: Int,
    val locationRow: Int,
    val theoreticalOnHand: Double,
    val unitPrice: Double,
    val bottleSales: Double,
    val glassSales: Double,
    val purchases: Double,
    val quantityCounted: Double
)
