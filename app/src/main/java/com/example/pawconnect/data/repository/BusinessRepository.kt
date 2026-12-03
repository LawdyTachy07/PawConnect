package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.dto.BusinessDto
import com.example.pawconnect.data.remote.dto.UserDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Read-only look-ups of BUSINESS and USER rows, e.g. to show a shop name or an applicant name. */
class BusinessRepository {
    private val client = SupabaseClient.client

    // All businesses, optional type: 'Shelter', 'Pet Shop', 'Veterinary Clinic', 'Grooming Centre'
    suspend fun fetchBusinesses(businessType: String? = null): List<BusinessDto> = withContext(Dispatchers.IO) {
        try {
            client.from("businesses")
                .select {
                    filter { if (businessType != null) eq("business_type", businessType) }
                    order("business_name", Order.ASCENDING)
                }
                .decodeList<BusinessDto>()
        } catch (e: Exception) {
            Log.e("BusinessRepository", "fetchBusinesses error: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun fetchBusinessById(businessId: String): BusinessDto? = withContext(Dispatchers.IO) {
        try {
            client.from("businesses")
                .select { filter { eq("business_id", businessId) } }
                .decodeSingle<BusinessDto>()
        } catch (e: Exception) {
            Log.e("BusinessRepository", "fetchBusinessById error for $businessId: ${e.message}", e)
            null
        }
    }

    suspend fun fetchBusinessByAccountId(accountId: String): BusinessDto? = withContext(Dispatchers.IO) {
        try {
            client.from("businesses")
                .select { filter { eq("account_id", accountId) } }
                .decodeList<BusinessDto>()
                .firstOrNull()
        } catch (e: Exception) {
            Log.e("BusinessRepository", "fetchBusinessByAccountId error for $accountId: ${e.message}", e)
            null
        }
    }

    // A user's name and details (only works while logged in)
    suspend fun fetchUserById(userId: String): UserDto? = withContext(Dispatchers.IO) {
        try {
            client.from("users")
                .select { filter { eq("user_id", userId) } }
                .decodeSingle<UserDto>()
        } catch (e: Exception) {
            Log.e("BusinessRepository", "fetchUserById error for $userId: ${e.message}", e)
            null
        }
    }

    suspend fun fetchUserByAccountId(accountId: String): UserDto? = withContext(Dispatchers.IO) {
        try {
            client.from("users")
                .select { filter { eq("account_id", accountId) } }
                .decodeList<UserDto>()
                .firstOrNull()
        } catch (e: Exception) {
            Log.e("BusinessRepository", "fetchUserByAccountId error for $accountId: ${e.message}", e)
            null
        }
    }

    suspend fun fetchAccountById(accountId: String): com.example.pawconnect.data.remote.dto.AccountDto? = withContext(Dispatchers.IO) {
        try {
            client.from("accounts")
                .select { filter { eq("account_id", accountId) } }
                .decodeSingle<com.example.pawconnect.data.remote.dto.AccountDto>()
        } catch (e: Exception) {
            Log.e("BusinessRepository", "fetchAccountById error for $accountId: ${e.message}", e)
            null
        }
    }
}
