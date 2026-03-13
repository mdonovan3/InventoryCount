package com.lhrc.inventorycount.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [LocalCountSession::class, LocalCountEntry::class],
    version  = 1,
    exportSchema = false
)
abstract class LocalDatabase : RoomDatabase() {

    abstract fun countDao(): LocalCountDao

    companion object {
        @Volatile private var INSTANCE: LocalDatabase? = null

        fun get(context: Context): LocalDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalDatabase::class.java,
                    "inventory_count.db"
                ).build().also { INSTANCE = it }
            }
    }
}
