package com.example.pawconnect.data.remote

/**
 * Who is logged in right now (same idea as BiteSavers' UserSession).
 * Filled in by AuthRepository after login / register, cleared on logout.
 */
object UserSession {
    var accessToken: String? = null   // Supabase Auth token, sent with every table query
        private set
    var accountId: String? = null     // ACCOUNT.account_id (UUID)
        private set
    var userId: String? = null        // USER.user_id (U####) - null for businesses
        private set
    var businessId: String? = null    // BUSINESS.business_id (B####) - null for users
        private set

    fun start(token: String, accountId: String) {
        accessToken = token
        this.accountId = accountId
        userId = null
        businessId = null
    }

    fun setProfileIds(userId: String?, businessId: String?) {
        this.userId = userId
        this.businessId = businessId
    }

    fun clear() {
        accessToken = null
        accountId = null
        userId = null
        businessId = null
    }

    fun requireUserId(): String = userId ?: throw IllegalStateException("Please log in as a user first.")
    fun requireBusinessId(): String = businessId ?: throw IllegalStateException("Please log in as a business first.")
}
