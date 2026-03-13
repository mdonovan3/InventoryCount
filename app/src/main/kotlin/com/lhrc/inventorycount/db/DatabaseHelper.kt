package com.lhrc.inventorycount.db

import com.lhrc.inventorycount.config.RestaurantRegistry
import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties

object DatabaseHelper {

    fun getConnection(restaurantId: String): Connection {
        val config = RestaurantRegistry.get(restaurantId)
        val props = Properties().apply {
            setProperty("user", DbConfig.user)
            setProperty("password", DbConfig.password)
            setProperty("ssl", "true")
            setProperty("sslfactory", "org.postgresql.ssl.NonValidatingFactory")
        }
        Class.forName("org.postgresql.Driver")
        return DriverManager.getConnection(DbConfig.jdbcUrl(config.dbName), props)
    }
}
