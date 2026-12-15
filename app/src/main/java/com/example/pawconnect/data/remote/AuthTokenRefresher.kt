package com.example.pawconnect.data.remote

import android.util.Log
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object AuthTokenRefresher {
    private const val REFRESH_MARGIN_MS = 60_000L
    private val mutex = Mutex()

    @Serializable
    private data class TokenResponse(
        @SerialName("access_token") val accessToken: String? = null,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("expires_in") val expiresIn: Long? = null
    )

    suspend fun validAccessToken(): String? {
        val token = UserSession.accessToken ?: return null
        if (!UserSession.isExpiringSoon(REFRESH_MARGIN_MS)) return token
        return mutex.withLock {

            if (UserSession.isExpiringSoon(REFRESH_MARGIN_MS)) refresh()
            UserSession.accessToken
        }
    }

    private suspend fun refresh() {
        val usedRefreshToken = UserSession.refreshToken ?: return
        try {
            val response = SupabaseClient.httpClient.post(
                "${SupabaseClient.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token"
            ) {
                setBody(buildJsonObject { put("refresh_token", usedRefreshToken) })
            }
            if (!response.status.isSuccess()) {
                Log.w("AuthTokenRefresher", "Refresh refused: ${response.status}")
                return
            }
            val body = SupabaseClient.jsonConfig.decodeFromString<TokenResponse>(response.bodyAsText())
            val newToken = body.accessToken ?: return

            synchronized(UserSession) {
                if (UserSession.refreshToken == usedRefreshToken) {
                    UserSession.updateTokens(newToken, body.refreshToken ?: usedRefreshToken, body.expiresIn)
                }
            }
        } catch (e: Exception) {

            Log.w("AuthTokenRefresher", "Refresh failed: ${e.message}")
        }
    }
}
