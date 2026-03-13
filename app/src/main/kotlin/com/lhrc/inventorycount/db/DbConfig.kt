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
    val port: Int    get() = props!!.getProperty("DB_PORT").toInt()
    val user: String get() = props!!.getProperty("DB_USER")
    val password: String get() = props!!.getProperty("DB_PASSWORD")

    fun jdbcUrl(dbName: String) = "jdbc:postgresql://$host:$port/$dbName"
}
