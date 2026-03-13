package com.lhrc.inventorycount.model

data class User(
    val id: Int,
    val username: String,
    val email: String,
    val isAdmin: Boolean,
    val writeAccess: Boolean,
    val inventoryCount: Boolean
) {
    val canCount: Boolean get() = writeAccess && inventoryCount
}
