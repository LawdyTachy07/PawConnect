package com.example.pawconnect.UserManagement.data

import com.example.pawconnect.data.remote.dto.AccountDto
import com.example.pawconnect.data.remote.dto.BusinessDto
import com.example.pawconnect.data.remote.dto.UserDto

/**
 * The logged-in person, as the app screens use it.
 * Built from the ACCOUNT row plus its USER row (role "user") or BUSINESS row (role "business").
 */
data class UserProfile(
    val id: String = "",                       // ACCOUNT.account_id (UUID)
    val email: String = "",
    val fullName: String = "",                 // User: full name   | Business: business name
    val role: String = "user",                 // "user" or "business"
    val phoneNumber: String? = null,           // ACCOUNT.phone_no
    val address: String? = null,               // User: home address | Business: business address
    val organizationName: String? = null,      // Business name (null for users)
    val avatarUrl: String? = null,             // ACCOUNT.profile_image_url
    val userId: String? = null,                // USER.user_id (U####), users only
    val businessId: String? = null,            // BUSINESS.business_id (B####), businesses only
    val dateOfBirth: String? = null,           // USER.date_of_birth (YYYY-MM-DD)
    val businessType: String? = null,          // BUSINESS.business_type
    val businessDescription: String? = null    // BUSINESS.business_description
) {
    val isBusiness: Boolean get() = role == "business"

    companion object {
        fun fromUser(account: AccountDto, user: UserDto) = UserProfile(
            id = account.accountId,
            email = account.email,
            fullName = user.fullName,
            role = "user",
            phoneNumber = account.phoneNo,
            address = user.address,
            avatarUrl = account.profileImageUrl,
            userId = user.userId,
            dateOfBirth = user.dateOfBirth
        )

        fun fromBusiness(account: AccountDto, business: BusinessDto) = UserProfile(
            id = account.accountId,
            email = account.email,
            fullName = business.businessName,
            role = "business",
            phoneNumber = account.phoneNo,
            address = business.businessAddress,
            organizationName = business.businessName,
            avatarUrl = account.profileImageUrl,
            businessId = business.businessId,
            businessType = business.businessType,
            businessDescription = business.businessDescription
        )
    }
}
