package com.lhrc.inventorycount.config

object RestaurantRegistry {

    val all: Map<String, RestaurantConfig> = mapOf(
        "brg" to RestaurantConfig(
            id          = "brg",
            displayName = "Blue Ridge Grill",
            dbName      = "brg_wine",
            theme = RestaurantTheme(
                titleBar  = "#007aff",
                border    = "#007aff",
                accent    = "#298fff",
                statusBar = "#0066d6",
                tint      = "#e5f1ff"
            )
        ),
        "bones" to RestaurantConfig(
            id          = "bones",
            displayName = "Bones",
            dbName      = "bones_wine",
            theme = RestaurantTheme(
                titleBar  = "#ff3b30",
                border    = "#ff3b30",
                accent    = "#ff6259",
                statusBar = "#d63027",
                tint      = "#fff0ef"
            )
        ),
        "test" to RestaurantConfig(
            id          = "test",
            displayName = "Test",
            dbName      = "test_wine",
            theme = RestaurantTheme(
                titleBar  = "#8e8e93",
                border    = "#8e8e93",
                accent    = "#9d9da1",
                statusBar = "#6d6d72",
                tint      = "#f2f2f7"
            )
        )
    )

    fun get(id: String): RestaurantConfig =
        all[id] ?: error("Unknown restaurant: $id")
}
