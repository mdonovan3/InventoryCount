package com.lhrc.inventorycount.db

import android.content.Context
import java.util.Properties

object DbConfig {
    private var props: Properties? = null

    fun load(context: Context) {
        if (props != null) return
        props = Properties().apply {
            context.assets.open("db_config.properties").use { load(it) }
        }
    }

    val host: String get() = props!!.getProperty("DB_HOST")
    val port: Int get() = props!!.getProperty("DB_PORT").toInt()
    val user: String get() = props!!.getProperty("DB_USER")
    val password: String get() = props!!.getProperty("DB_PASSWORD")

    val databases: Map<String, RestaurantDb> = mapOf(
        "brg"   to RestaurantDb("brg",   "Blue Ridge Grill", "brg_wine",   "#007aff"),
        "bones" to RestaurantDb("bones", "Bones",            "bones_wine", "#ff3b30"),
        "test"  to RestaurantDb("test",  "Test",             "test_wine",  "#8e8e93")
    )

    fun jdbcUrl(dbName: String) =
        "jdbc:postgresql://$host:$port/$dbName"
}

data class RestaurantDb(
    val id: String,
    val name: String,
    val dbName: String,
    val themeColor: String
)
