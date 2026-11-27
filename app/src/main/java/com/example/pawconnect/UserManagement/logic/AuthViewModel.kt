package com.example.pawconnect.UserManagement.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.UserManagement.data.AuthRepository
import com.example.pawconnect.UserManagement.data.RegistrationDetails
import com.example.pawconnect.UserManagement.data.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val currentUser: UserProfile? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AuthViewModel : ViewModel() {
    private val repository = AuthRepository()

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    private fun showError(message: String) {
        _uiState.update { it.copy(errorMessage = message, successMessage = null) }
    }

    fun login(
        email: String,
        password: String,
        expectedRole: String, // "user" or "business"
        onSuccess: (UserProfile) -> Unit
    ) {
        if (email.isBlank() || password.isBlank()) {
            showError("Please enter both email and password.")
            return
        }
        AccountValidator.email(email)?.let { showError(it); return }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.login(email.trim(), password).fold(
                onSuccess = { profile ->
                    if (profile.role != expectedRole) {
                        // Role mismatch: sign out immediately and show clear error
                        repository.logout()
                        val actualLabel = if (profile.role == "business") "Partner" else "User"
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                currentUser = null,
                                errorMessage = "This email is registered as a $actualLabel account. Please switch to the $actualLabel tab to sign in."
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(isLoading = false, currentUser = profile, errorMessage = null)
                        }
                        onSuccess(profile)
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Login failed.") }
                }
            )
        }
    }

    /**
     * - role = "user": fullName, dateOfBirth (YYYY-MM-DD) and address are required.
     * - role = "business": businessName, businessType and businessAddress are required.
     */
    fun register(
        email: String,
        password: String,
        role: String,
        phoneNumber: String,
        fullName: String = "",
        dateOfBirth: String = "",
        address: String = "",
        businessName: String = "",
        businessType: String = "",
        businessAddress: String = "",
        businessDescription: String = "",
        onSuccess: (UserProfile) -> Unit
    ) {
        val isBusiness = role == "business"
        val firstError = listOfNotNull(
            if (isBusiness) AccountValidator.businessName(businessName) else AccountValidator.fullName(fullName),
            if (isBusiness) AccountValidator.businessType(businessType) else AccountValidator.dateOfBirth(dateOfBirth),
            if (isBusiness) AccountValidator.address(businessAddress, "Business address")
            else AccountValidator.address(address, "Address"),
            if (isBusiness) AccountValidator.businessDescription(businessDescription) else null,
            AccountValidator.email(email),
            AccountValidator.phone(phoneNumber),
            AccountValidator.password(password)
        ).firstOrNull()
        if (firstError != null) {
            showError(firstError)
            return
        }

        val details = RegistrationDetails(
            email = email.trim(),
            password = password,
            role = if (isBusiness) "business" else "user",
            phoneNo = AccountValidator.cleanPhone(phoneNumber),
            fullName = fullName.trim().takeIf { !isBusiness },
            dateOfBirth = dateOfBirth.trim().takeIf { !isBusiness },
            address = address.trim().takeIf { !isBusiness },
            businessName = businessName.trim().takeIf { isBusiness },
            businessType = businessType.takeIf { isBusiness },
            businessAddress = businessAddress.trim().takeIf { isBusiness },
            businessDescription = businessDescription.trim().ifBlank { null }?.takeIf { isBusiness }
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.register(details).fold(
                onSuccess = { profile ->
                    _uiState.update { it.copy(isLoading = false, currentUser = profile, errorMessage = null) }
                    onSuccess(profile)
                },
                onFailure = { e ->
                    val friendlyMsg = if (e.message?.contains("already registered", ignoreCase = true) == true) {
                        "This email is already registered. Each email can only be used for one role (User or Partner)."
                    } else {
                        e.message ?: "Registration failed."
                    }
                    _uiState.update { it.copy(isLoading = false, errorMessage = friendlyMsg) }
                }
            )
        }
    }

    /**
     * - Users: fullName, phoneNumber, address.
     * - Businesses: businessName, businessType, phoneNumber, address (business address), businessDescription.
     */
    fun updateProfile(
        phoneNumber: String,
        address: String,
        fullName: String = "",
        businessName: String = "",
        businessType: String = "",
        businessDescription: String = ""
    ) {
        val current = _uiState.value.currentUser ?: return
        val firstError = listOfNotNull(
            if (current.isBusiness) AccountValidator.businessName(businessName) else AccountValidator.fullName(fullName),
            if (current.isBusiness) AccountValidator.businessType(businessType) else null,
            AccountValidator.phone(phoneNumber),
            AccountValidator.address(address, if (current.isBusiness) "Business address" else "Address"),
            if (current.isBusiness) AccountValidator.businessDescription(businessDescription) else null
        ).firstOrNull()
        if (firstError != null) {
            showError(firstError)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.updateProfile(
                current = current,
                phoneNo = AccountValidator.cleanPhone(phoneNumber),
                fullName = fullName.trim(),
                address = address.trim(),
                businessName = businessName.trim(),
                businessType = businessType,
                businessDescription = businessDescription.trim()
            ).fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(isLoading = false, currentUser = updated, successMessage = "Profile updated successfully!")
                    }
                },
                onFailure = { e ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Failed to update profile.") }
                }
            )
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            _uiState.update { AuthUiState() }
            onLoggedOut()
        }
    }
}