package com.example.pawconnect.UserManagement.data

import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AccountDto
import com.example.pawconnect.data.remote.dto.BusinessDto
import com.example.pawconnect.data.remote.dto.UserDto
import com.example.pawconnect.data.repository.friendlyError
import io.github.jan.supabase.postgrest.from
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class AuthResponse(
    @SerialName("access_token") val accessToken: String? = null,
    val user: AuthUser? = null,
    // When email confirmation is ON, sign-up returns the user itself (no "user" wrapper, no token)
    val id: String? = null,
    val msg: String? = null,
    val message: String? = null,
    @SerialName("error_description") val errorDescription: String? = null
)

@Serializable
private data class AuthUser(
    val id: String = "",
    val email: String = ""
)

/** Everything the register screen collects. Users fill the user fields, businesses the business fields. */
data class RegistrationDetails(
    val email: String,
    val password: String,
    val role: String,                          // "user" or "business"
    val phoneNo: String,
    val fullName: String? = null,              // user
    val dateOfBirth: String? = null,           // user, YYYY-MM-DD
    val address: String? = null,               // user
    val businessName: String? = null,          // business
    val businessType: String? = null,          // business
    val businessAddress: String? = null,       // business
    val businessDescription: String? = null    // business, optional
)

/**
 * Login, registration and profile data for Module 1.
 * Tables used: accounts (login details), users (role User), businesses (role Business).
 */
class AuthRepository {
    private val client = SupabaseClient.httpClient
    private val baseUrl = SupabaseClient.SUPABASE_URL

    companion object {
        var currentAccessToken: String? = null
        var currentUserId: String? = null      // ACCOUNT.account_id of the logged-in person
    }

    /**
     * Creates the Supabase Auth login. The database trigger (handle_new_auth_user) then creates the
     * ACCOUNT row and the USER or BUSINESS row from the "data" sent here, so the key names must match.
     */
    suspend fun register(details: RegistrationDetails): Result<UserProfile> {
        return try {
            val isBusiness = details.role == "business"
            val payload = buildJsonObject {
                put("email", details.email)
                put("password", details.password)
                put("data", buildJsonObject {
                    put("role", if (isBusiness) "Business" else "User")
                    put("phone_no", details.phoneNo)
                    if (isBusiness) {
                        put("business_name", details.businessName)
                        put("business_type", details.businessType)
                        put("business_address", details.businessAddress)
                        if (!details.businessDescription.isNullOrBlank()) {
                            put("business_description", details.businessDescription)
                        }
                    } else {
                        put("full_name", details.fullName)
                        put("date_of_birth", details.dateOfBirth)
                        put("address", details.address)
                    }
                })
            }

            val response = client.post("$baseUrl/auth/v1/signup") {
                setBody(payload)
            }
            val authRes = SupabaseClient.jsonConfig.decodeFromString<AuthResponse>(response.bodyAsText())
            val newAccountId = authRes.user?.id ?: authRes.id

            if (!response.status.isSuccess() || newAccountId.isNullOrBlank()) {
                return Result.failure(Exception(friendlyAuthError(authRes, "Registration failed. Please try again.")))
            }

            // Email confirmation is ON: no token yet, the person must confirm and then log in
            if (authRes.accessToken.isNullOrBlank()) {
                return Result.failure(Exception("Registration succeeded! Please confirm your email, then log in."))
            }

            currentAccessToken = authRes.accessToken
            currentUserId = newAccountId
            UserSession.start(authRes.accessToken, newAccountId)
            fetchProfile(newAccountId)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Registration failed. Please try again."))
        }
    }

    suspend fun login(email: String, password: String): Result<UserProfile> {
        return try {
            val payload = buildJsonObject {
                put("email", email)
                put("password", password)
            }

            val response = client.post("$baseUrl/auth/v1/token?grant_type=password") {
                setBody(payload)
            }
            val authRes = SupabaseClient.jsonConfig.decodeFromString<AuthResponse>(response.bodyAsText())

            if (!response.status.isSuccess() || authRes.user == null || authRes.accessToken.isNullOrBlank()) {
                return Result.failure(Exception(friendlyAuthError(authRes, "Invalid email or password.")))
            }

            currentAccessToken = authRes.accessToken
            currentUserId = authRes.user.id
            UserSession.start(authRes.accessToken, authRes.user.id)

            val profile = fetchProfile(authRes.user.id)
            if (profile.isFailure) {
                logout()
            }
            profile
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Login failed. Please try again."))
        }
    }

    /** Loads ACCOUNT + USER (or BUSINESS) for one account_id. */
    suspend fun fetchProfile(accountId: String): Result<UserProfile> {
        return try {
            val db = SupabaseClient.client
            val account = db.from("accounts")
                .select { filter { eq("account_id", accountId) } }
                .decodeList<AccountDto>()
                .firstOrNull()
                ?: return Result.failure(Exception("Account not found. Please register again."))

            val profile = if (account.role == "Business") {
                val business = db.from("businesses")
                    .select { filter { eq("account_id", accountId) } }
                    .decodeList<BusinessDto>()
                    .firstOrNull()
                    ?: return Result.failure(Exception("Business profile not found. Please register again."))
                UserProfile.fromBusiness(account, business)
            } else {
                val user = db.from("users")
                    .select { filter { eq("account_id", accountId) } }
                    .decodeList<UserDto>()
                    .firstOrNull()
                    ?: return Result.failure(Exception("User profile not found. Please register again."))
                UserProfile.fromUser(account, user)
            }
            UserSession.setProfileIds(profile.userId, profile.businessId)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(Exception(friendlyError(e, "Failed to load your profile.")))
        }
    }

    /**
     * Saves the profile form: phone in ACCOUNT, and the name/address (users) or
     * business details (businesses) in USER / BUSINESS.
     */
    suspend fun updateProfile(
        current: UserProfile,
        phoneNo: String,
        fullName: String? = null,              // user
        address: String? = null,               // user: home address | business: business address
        businessName: String? = null,          // business
        businessType: String? = null,          // business
        businessDescription: String? = null    // business
    ): Result<UserProfile> {
        if (currentAccessToken == null) return Result.failure(Exception("Not logged in. Please log in again."))
        return try {
            val db = SupabaseClient.client
            db.from("accounts")
                .update({ set("phone_no", phoneNo) }) { filter { eq("account_id", current.id) } }

            if (current.isBusiness) {
                val businessId = current.businessId ?: return Result.failure(Exception("Business profile not found."))
                db.from("businesses")
                    .update({
                        set("business_name", businessName)
                        set("business_type", businessType)
                        set("business_address", address)
                        set("business_description", businessDescription?.ifBlank { null })
                    }) { filter { eq("business_id", businessId) } }
            } else {
                val userId = current.userId ?: return Result.failure(Exception("User profile not found."))
                db.from("users")
                    .update({
                        set("full_name", fullName)
                        set("address", address)
                    }) { filter { eq("user_id", userId) } }
            }
            fetchProfile(current.id)
        } catch (e: Exception) {
            Result.failure(Exception(friendlyError(e, "Failed to update profile.")))
        }
    }

    suspend fun logout() {
        try {
            val token = currentAccessToken
            if (!token.isNullOrBlank()) {
                client.post("$baseUrl/auth/v1/logout") {
                    header("Authorization", "Bearer $token")
                }
            }
        } catch (_: Exception) {
        } finally {
            currentAccessToken = null
            currentUserId = null
            UserSession.clear()
        }
    }

    fun getCurrentUserId(): String? = currentUserId

    /** Supabase Auth messages turned into something the user understands. */
    private fun friendlyAuthError(res: AuthResponse, fallback: String): String {
        val raw = res.errorDescription ?: res.msg ?: res.message ?: return fallback
        return when {
            raw.contains("already registered", ignoreCase = true) -> "This email is already registered. Please log in."
            raw.contains("Database error saving new user", ignoreCase = true) ->
                "Some registration details are not valid. Please check them and try again."
            raw.contains("Invalid login credentials", ignoreCase = true) -> "Invalid email or password."
            raw.contains("Email not confirmed", ignoreCase = true) -> "Please confirm your email before logging in."
            raw.contains("Password should be", ignoreCase = true) -> "Password must be at least 6 characters."
            else -> raw
        }
    }
}
