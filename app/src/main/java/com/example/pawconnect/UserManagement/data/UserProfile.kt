package com.example.pawconnect.UserManagement.data

import com.example.pawconnect.data.remote.dto.AccountDto
import com.example.pawconnect.data.remote.dto.BusinessDto
import com.example.pawconnect.data.remote.dto.UserDto

data class UserProfile(
    val id: String = "",
    val email: String = "",
    val fullName: String = "",
    val role: String = "user",
    val phoneNumber: String? = null,
    val address: String? = null,
    val organizationName: String? = null,
    val avatarUrl: String? = null,
    val userId: String? = null,
    val businessId: String? = null,
    val dateOfBirth: String? = null,
    val businessType: String? = null,
    val businessDescription: String? = null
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