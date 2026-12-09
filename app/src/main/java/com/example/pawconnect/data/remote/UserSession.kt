package com.example.pawconnect.data.remote

/**
 * Who is logged in right now (same idea as BiteSavers' UserSession).
 * Filled in by AuthRepository after login / register, cleared on logout.
 * The access token lasts about 1 hour; AuthTokenRefresher swaps it for a new one
 * (using the refresh token) shortly before it runs out, so the user stays logged in.
 */
object UserSession {
    @Volatile var accessToken: String? = null   // Supabase Auth token, sent with every table query
        private set
    @Volatile var refreshToken: String? = null  // used once to get the next access token
        private set
    @Volatile var expiresAtMillis: Long = 0L    // when accessToken stops working (phone clock)
        private set
    var accountId: String? = null     // ACCOUNT.account_id (UUID)
        private set
    var userId: String? = null        // USER.user_id (U####) - null for businesses
        private set
    var businessId: String? = null    // BUSINESS.business_id (B####) - null for users
        private set

    fun start(token: String, accountId: String, refreshToken: String?, expiresInSeconds: Long?) {
        this.accountId = accountId
        userId = null
        businessId = null
        updateTokens(token, refreshToken, expiresInSeconds)
    }

    /** Saves a new token pair (after login or after a refresh). */
    @Synchronized
    fun updateTokens(token: String, refreshToken: String?, expiresInSeconds: Long?) {
        accessToken = token
        this.refreshToken = refreshToken
        // Supabase's default is 3600 s; if the server does not say, assume that
        expiresAtMillis = System.currentTimeMillis() + (expiresInSeconds ?: 3600L) * 1000L
    }

    /** True when the token has run out or will within [marginMillis]. */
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
