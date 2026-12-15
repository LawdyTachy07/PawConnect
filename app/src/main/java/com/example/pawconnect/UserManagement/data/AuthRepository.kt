package com.example.pawconnect.UserManagement.data

import android.util.Log
import com.example.pawconnect.UserManagement.logic.AccountValidator
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AccountDto
import com.example.pawconnect.data.remote.dto.BusinessDto
import com.example.pawconnect.data.remote.dto.UserDto
import com.example.pawconnect.data.repository.friendlyError
import com.example.pawconnect.data.repository.isMissingFunction
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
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
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    val user: AuthUser? = null,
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

data class RegistrationDetails(
    val email: String,
    val password: String,
    val role: String,
    val phoneNo: String,
    val fullName: String? = null,
    val dateOfBirth: String? = null,
    val address: String? = null,
    val businessName: String? = null,
    val businessType: String? = null,
    val businessAddress: String? = null,
    val businessDescription: String? = null
)

class AuthRepository {
    private val client = SupabaseClient.httpClient
    private val baseUrl = SupabaseClient.SUPABASE_URL

    companion object {
        private const val TAG = "AuthRepository"
        private const val PHONE_TAKEN_MESSAGE =
            "This phone number is already registered with an existing User or Business account."

        private val knownRegisteredPhones = mutableSetOf<String>()

        fun rememberPhone(phoneNo: String?) {
            if (!phoneNo.isNullOrBlank()) {
                knownRegisteredPhones.addAll(AccountValidator.phoneVariants(phoneNo))
            }
        }

        fun forgetPhone(phoneNo: String?) {
            if (!phoneNo.isNullOrBlank()) {
                knownRegisteredPhones.removeAll(AccountValidator.phoneVariants(phoneNo).toSet())
            }
        }
    }

    suspend fun isPhoneAlreadyRegistered(phoneNo: String, excludeAccountId: String? = null): Boolean {
        val variants = AccountValidator.phoneVariants(phoneNo)
        if (excludeAccountId == null && variants.any { it in knownRegisteredPhones }) return true

        val db = SupabaseClient.client
        return try {
            db.postgrest.rpc("is_phone_registered", buildJsonObject {
                put("p_phone", AccountValidator.cleanPhone(phoneNo))
                put("p_exclude_account_id", excludeAccountId)
            }).decodeAs<Boolean>()
        } catch (e: Exception) {
            if (!isMissingFunction(e)) {
                Log.e(TAG, "is_phone_registered error: ${e.message}", e)
                return false
            }

            try {
                db.from("accounts")
                    .select { filter { isIn("phone_no", variants) } }
                    .decodeList<AccountDto>()
                    .any { it.accountId != excludeAccountId }
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun register(details: RegistrationDetails): Result<UserProfile> {
        return try {

            if (isPhoneAlreadyRegistered(details.phoneNo)) {
                return Result.failure(Exception("PHONE_TAKEN: $PHONE_TAKEN_MESSAGE"))
            }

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

            rememberPhone(details.phoneNo)

            if (authRes.accessToken.isNullOrBlank()) {
                return Result.failure(Exception("Registration succeeded! Please confirm your email, then log in."))
            }

            UserSession.start(authRes.accessToken, newAccountId, authRes.refreshToken, authRes.expiresIn)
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

            UserSession.start(authRes.accessToken, authRes.user.id, authRes.refreshToken, authRes.expiresIn)

            val profile = fetchProfile(authRes.user.id)
            if (profile.isFailure) logout()
            profile
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Login failed. Please try again."))
        }
    }

    suspend fun fetchProfile(accountId: String): Result<UserProfile> {
        return try {
            val db = SupabaseClient.client
            val account = db.from("accounts")
                .select { filter { eq("account_id", accountId) } }
                .decodeList<AccountDto>()
                .firstOrNull()
                ?: return Result.failure(Exception("Account not found. Please register again."))

            rememberPhone(account.phoneNo)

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

    suspend fun updateProfile(
        current: UserProfile,
        phoneNo: String,
        fullName: String? = null,
        address: String? = null,
        businessName: String? = null,
        businessType: String? = null,
        businessDescription: String? = null
    ): Result<UserProfile> {
        if (UserSession.accessToken == null) return Result.failure(Exception("Not logged in. Please log in again."))
        return try {
            val phoneChanged = phoneNo !in AccountValidator.phoneVariants(current.phoneNumber.orEmpty())
            if (phoneChanged && isPhoneAlreadyRegistered(phoneNo, excludeAccountId = current.id)) {
                return Result.failure(Exception(PHONE_TAKEN_MESSAGE))
            }

            try {
                SupabaseClient.client.postgrest.rpc("update_my_profile", buildJsonObject {
                    put("p_phone_no", phoneNo)
                    put("p_full_name", fullName)
                    put("p_address", address)
                    put("p_business_name", businessName)
                    put("p_business_type", businessType)
                    put("p_business_description", businessDescription?.ifBlank { null })
                })
            } catch (e: Exception) {
                if (!isMissingFunction(e)) throw e
                updateProfileStepByStep(current, phoneNo, fullName, address, businessName, businessType, businessDescription)
            }

            forgetPhone(current.phoneNumber)
            rememberPhone(phoneNo)
            fetchProfile(current.id)
        } catch (e: Exception) {
            Result.failure(Exception(friendlyError(e, "Failed to update profile.")))
        }
    }

    private suspend fun updateProfileStepByStep(
        current: UserProfile,
        phoneNo: String,
        fullName: String?,
        address: String?,
        businessName: String?,
        businessType: String?,
        businessDescription: String?
    ) {
        val db = SupabaseClient.client
        db.from("accounts")
            .update({ set("phone_no", phoneNo) }) { filter { eq("account_id", current.id) } }

        if (current.isBusiness) {
            val businessId = current.businessId ?: throw IllegalStateException("Business profile not found.")
            db.from("businesses")
                .update({
                    set("business_name", businessName)
                    set("business_type", businessType)
                    set("business_address", address)
                    set("business_description", businessDescription?.ifBlank { null })
                }) { filter { eq("business_id", businessId) } }
        } else {
            val userId = current.userId ?: throw IllegalStateException("User profile not found.")
            db.from("users")
                .update({
                    set("full_name", fullName)
                    set("address", address)
                }) { filter { eq("user_id", userId) } }
        }
    }

    suspend fun deleteAccount(current: UserProfile): Result<Unit> {
        if (UserSession.accessToken == null) return Result.failure(Exception("Not logged in. Please log in again."))
        return try {
            try {
                SupabaseClient.client.postgrest.rpc("delete_my_account")
            } catch (e: Exception) {
                if (!isMissingFunction(e)) throw e
                Log.w(TAG, "delete_my_account() not installed: the Auth user is kept. Run supabase/account_order_safety.sql.")
                deleteProfileRowsOnly(current)
            }
            forgetPhone(current.phoneNumber)
            logout()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception(friendlyError(e, "Failed to delete account. Ensure no active dependencies remain.")))
        }
    }

    private suspend fun deleteProfileRowsOnly(current: UserProfile) {
        val db = SupabaseClient.client
        if (current.isBusiness) {
            current.businessId?.let { bizId ->
                db.from("businesses").delete { filter { eq("business_id", bizId) } }
            }
        } else {
            current.userId?.let { uId ->
                db.from("users").delete { filter { eq("user_id", uId) } }
            }
        }
        db.from("accounts").delete { filter { eq("account_id", current.id) } }
    }

    suspend fun logout() {
        try {
            val token = UserSession.accessToken
            if (!token.isNullOrBlank()) {
                client.post("$baseUrl/auth/v1/logout") {
                    header("Authorization", "Bearer $token")
                }
            }
        } catch (_: Exception) {
        } finally {
            UserSession.clear()
        }
    }

    fun getCurrentUserId(): String? = UserSession.accountId

    private fun friendlyAuthError(res: AuthResponse, fallback: String): String {
        val raw = res.errorDescription ?: res.msg ?: res.message ?: return fallback
        return when {
            raw.contains("already registered", ignoreCase = true) ->
                "EMAIL_TAKEN: This email is already registered. Please log in."
            raw.contains("Database error saving new user", ignoreCase = true) ->
                "Some registration details are not valid (for example, the phone number may already be registered). Please check them and try again."
            raw.contains("Invalid login credentials", ignoreCase = true) -> "Invalid email or password."
            raw.contains("Email not confirmed", ignoreCase = true) -> "Please confirm your email before logging in."
            raw.contains("Password should be", ignoreCase = true) -> "Password does not meet security requirements."
            else -> raw
        }
    }
}