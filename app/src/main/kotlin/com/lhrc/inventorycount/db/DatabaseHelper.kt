package com.lhrc.inventorycount.db

import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties

object DatabaseHelper {

    fun getConnection(restaurantId: String): Connection {
        val restaurant = DbConfig.databases[restaurantId]
            ?: error("Unknown restaurant: $restaurantId")

        val props = Properties().apply {
            setProperty("user", DbConfig.user)
            setProperty("password", DbConfig.password)
            setProperty("ssl", "true")
            setProperty("sslfactory", "org.postgresql.ssl.NonValidatingFactory")
        }

        Class.forName("org.postgresql.Driver")
        return DriverManager.getConnection(DbConfig.jdbcUrl(restaurant.dbName), props)
    }
}
