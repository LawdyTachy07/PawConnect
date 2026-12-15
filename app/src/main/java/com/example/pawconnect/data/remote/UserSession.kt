package com.example.pawconnect.data.remote

object UserSession {
    @Volatile var accessToken: String? = null
        private set
    @Volatile var refreshToken: String? = null
        private set
    @Volatile var expiresAtMillis: Long = 0L
        private set
    var accountId: String? = null
        private set
    var userId: String? = null
        private set
    var businessId: String? = null
        private set

    fun start(token: String, accountId: String, refreshToken: String?, expiresInSeconds: Long?) {
        this.accountId = accountId
        userId = null
        businessId = null
        updateTokens(token, refreshToken, expiresInSeconds)
    }

    @Synchronized
    fun updateTokens(token: String, refreshToken: String?, expiresInSeconds: Long?) {
        accessToken = token
        this.refreshToken = refreshToken

        expiresAtMillis = System.currentTimeMillis() + (expiresInSeconds ?: 3600L) * 1000L
    }

    fun isExpiringSoon(marginMillis: Long): Boolean =
        accessToken != null && System.currentTimeMillis() + marginMillis >= expiresAtMillis

    fun setProfileIds(userId: String?, businessId: String?) {
        this.userId = userId
        this.businessId = businessId
    }

    @Synchronized
    fun clear() {
        accessToken = null
        refreshToken = null
        expiresAtMillis = 0L
        accountId = null
        userId = null
        businessId = null
    }

    fun requireUserId(): String = userId ?: throw IllegalStateException("Please log in as a user first.")
    fun requireBusinessId(): String = businessId ?: throw IllegalStateException("Please log in as a business first.")
}
