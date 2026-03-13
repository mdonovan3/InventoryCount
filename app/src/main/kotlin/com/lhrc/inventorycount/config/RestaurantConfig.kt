package com.lhrc.inventorycount.config

data class RestaurantTheme(
    val titleBar: String,
    val border: String,
    val accent: String,
    val statusBar: String,
    val tint: String,
    val onPrimary: String = "#FFFFFF"
)

data class RestaurantConfig(
    val id: String,
    val displayName: String,
    val dbName: String,
    val theme: RestaurantTheme
)
