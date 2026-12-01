package com.example.pawconnect.data.repository

import android.util.Log
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.UserPreferenceDto
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** USER_PREFERENCE table - one row per user (animal type, breed, age range, size). */
class PreferenceRepository {
    private val client = SupabaseClient.client

    // The logged-in user's preference, or null if not saved yet
    suspend fun fetchMyPreference(): UserPreferenceDto? = withContext(Dispatchers.IO) {
        val uid = UserSession.userId ?: return@withContext null
        fetchPreferenceByUserId(uid)
    }

    suspend fun fetchPreferenceByUserId(userId: String): UserPreferenceDto? = withContext(Dispatchers.IO) {
        try {
            client.from("user_preferences")
                .select { filter { eq("user_id", userId) } }
                .decodeList<UserPreferenceDto>()
                .firstOrNull()
        } catch (e: Exception) {
            Log.e("PreferenceRepository", "fetchPreferenceByUserId error for $userId: ${e.message}", e)
            null
        }
    }

    // Creates the row the first time, updates it after that
    suspend fun savePreference(preference: UserPreferenceDto): Result<UserPreferenceDto> =
        withContext(Dispatchers.IO) {
            try {
                val existing = client.from("user_preferences")
                    .select { filter { eq("user_id", preference.userId) } }
                    .decodeList<UserPreferenceDto>()
                    .firstOrNull()

                val saved = if (existing == null) {
                    client.from("user_preferences")
                        .insert(preference.copy(preferenceId = null, updatedAt = null)) { select() }
                        .decodeSingle<UserPreferenceDto>()
                } else {
                    client.from("user_preferences")
                        .update(preference.copy(preferenceId = existing.preferenceId, updatedAt = null)) {
                            select()
                            filter { eq("user_id", preference.userId) }
                        }
                        .decodeSingle<UserPreferenceDto>()
                }
                Result.success(saved)
            } catch (e: Exception) {
                Log.e("PreferenceRepository", "savePreference error: ${e.message}", e)
                Result.failure(Exception(friendlyError(e, "Failed to save preferences.")))
            }
        }
}
