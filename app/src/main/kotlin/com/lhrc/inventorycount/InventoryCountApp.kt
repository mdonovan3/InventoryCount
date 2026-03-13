package com.lhrc.inventorycount

import android.app.Application
import com.lhrc.inventorycount.db.DbConfig
import com.lhrc.inventorycount.local.LocalDatabase
import com.lhrc.inventorycount.repository.LocalCountRepository

class InventoryCountApp : Application() {

    val localDb by lazy { LocalDatabase.get(this) }
    val localCountRepo by lazy { LocalCountRepository(localDb.countDao()) }

    override fun onCreate() {
        super.onCreate()
        DbConfig.load(this)
    }
}
