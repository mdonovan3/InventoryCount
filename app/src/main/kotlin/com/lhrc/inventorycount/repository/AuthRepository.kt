package com.lhrc.inventorycount.repository

import at.favre.lib.crypto.bcrypt.BCrypt
import com.lhrc.inventorycount.db.DatabaseHelper
import com.lhrc.inventorycount.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AuthRepository(private val restaurantId: String) {

    suspend fun login(email: String, password: String): User? = withContext(Dispatchers.IO) {
        DatabaseHelper.getConnection(restaurantId).use { conn ->
            val rs = conn.prepareStatement("""
                SELECT id, username, password, is_admin, write_access,
                       COALESCE(inventory_count, false) AS inventory_count
                FROM users
                WHERE LOWER(email) = LOWER(?) AND approved = true
                LIMIT 1
            """).apply { setString(1, email.trim()) }.executeQuery()

            if (!rs.next()) return@withContext null

            val hash = rs.getString("password")
            // BCrypt lib handles both $2a$ and $2b$ prefixes (Node.js stores $2b$)
            val result = BCrypt.verifyer().verify(password.toCharArray(), hash)
            if (!result.verified) return@withContext null

            User(
                id             = rs.getInt("id"),
                username       = rs.getString("username"),
                email          = email.trim(),
                isAdmin        = rs.getBoolean("is_admin"),
                writeAccess    = rs.getBoolean("write_access"),
                inventoryCount = rs.getBoolean("inventory_count")
            )
        }
    }
}
