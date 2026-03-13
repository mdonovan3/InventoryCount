package com.lhrc.inventorycount.model

data class CountEntry(
    val productInstanceLocationId: Int,
    val productInstanceId: Int,
    val inventoryName: String,
    val locationColumn: Int,
    val locationRow: Int,
    val theoreticalOnHand: Double,
    val unitPrice: Double,
    // Activity since last count (from get_theoreticals)
    val bottleSales: Double,
    val glassSales: Double,
    val purchases: Double,
    var quantityCounted: Double,
    val stagingId: Int? = null
) {
    val variance: Double get() = quantityCounted - theoreticalOnHand
    val varianceDollars: Double get() = variance * unitPrice
    val hasActivity: Boolean get() = bottleSales > 0 || glassSales > 0 || purchases > 0

    fun locationLabel(isBinRoom: Boolean): String =
        if (isBinRoom) "Bin $locationRow" else "$locationColumn / $locationRow"
}
