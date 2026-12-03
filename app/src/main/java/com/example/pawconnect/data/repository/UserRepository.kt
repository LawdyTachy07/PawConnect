package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AccountDto
import com.example.pawconnect.data.remote.dto.UserDto
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads USER / ACCOUNT rows (same idea as BiteSavers' UserRepository). */
class UserRepository {
    private val client = SupabaseClient.client

    // The logged-in customer's USER row (full name, address)
    suspend fun fetchCurrentUser(): UserDto? = withContext(Dispatchers.IO) {
        val uid = UserSession.userId ?: return@withContext null
        try {
            client.from("users")
                .select { filter { eq("user_id", uid) } }
                .decodeSingle<UserDto>()
        } catch (e: Exception) {
            Log.e("UserRepository", "fetchCurrentUser error: ${e.message}", e)
            null
        }
    }

    // The logged-in person's ACCOUNT row (email, phone number)
    suspend fun fetchCurrentAccount(): AccountDto? = withContext(Dispatchers.IO) {
        val accountId = UserSession.accountId ?: return@withContext null
        try {
            client.from("accounts")
                .select { filter { eq("account_id", accountId) } }
                .decodeSingle<AccountDto>()
        } catch (e: Exception) {
            Log.e("UserRepository", "fetchCurrentAccount error: ${e.message}", e)
            null
        }
    }

    // Several customers at once, e.g. the names on a business's orders
    suspend fun fetchUsersByIds(userIds: List<String>): List<UserDto> = withContext(Dispatchers.IO) {
        if (userIds.isEmpty()) return@withContext emptyList()
        try {
            client.from("users")
                .select { filter { isIn("user_id", userIds.distinct()) } }
                .decodeList<UserDto>()
        } catch (e: Exception) {
            Log.e("UserRepository", "fetchUsersByIds error: ${e.message}", e)
            emptyList()
        }
    }
}
