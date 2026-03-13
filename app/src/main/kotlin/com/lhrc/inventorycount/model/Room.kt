package com.lhrc.inventorycount.model

data class Room(
    val roomId: Int,
    val roomName: String,
    val isStorage: Boolean,
    val isBar: Boolean
)
