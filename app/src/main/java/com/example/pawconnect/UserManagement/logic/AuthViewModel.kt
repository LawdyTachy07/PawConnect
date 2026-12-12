package com.example.pawconnect.UserManagement.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.UserManagement.data.AuthRepository
import com.example.pawconnect.UserManagement.data.RegistrationDetails
import com.example.pawconnect.UserManagement.data.UserProfile
import com.example.pawconnect.UserManagement.ui.WalletManager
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
        expectedRole: String,
        onSuccess: (UserProfile) -> Unit
    ) {
        AccountValidator.email(email)?.let { showError(it); return }
        if (password.isBlank()) {
            showError("Password is required.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.login(email.trim(), password).fold(
                onSuccess = { profile ->
                    if (profile.role != expectedRole) {
                        repository.logout()
                        WalletManager.reset()
                        val actualLabel = if (profile.role == "business") "Business" else "User"
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                currentUser = null,
                                errorMessage = "This email is registered as a $actualLabel account. Please switch to the $actualLabel tab to sign in."
                            )
                        }
                    } else {
                        WalletManager.syncWithSupabase(force = true)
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
                    WalletManager.syncWithSupabase(force = true)
                    _uiState.update { it.copy(isLoading = false, currentUser = profile, errorMessage = null) }
                    onSuccess(profile)
                },
                onFailure = { e ->
                    val raw = e.message ?: "Registration failed."
                    val friendlyMsg = when {
                        raw.startsWith("PHONE_TAKEN:") -> raw.removePrefix("PHONE_TAKEN:").trim()
                        raw.startsWith("EMAIL_TAKEN:") -> raw.removePrefix("EMAIL_TAKEN:").trim()
                        raw.contains("already registered", ignoreCase = true) ->
                            "This email is already registered. Each email can only be used for one role (User or Business)."
                        else -> raw
                    }
                    _uiState.update { it.copy(isLoading = false, errorMessage = friendlyMsg) }
                }
            )
        }
    }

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

    fun deleteAccount(onDeleted: () -> Unit) {
        val current = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            repository.deleteAccount(current).fold(
                onSuccess = {
                    WalletManager.reset()
                    _uiState.update { AuthUiState() }
                    onDeleted()
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = e.message ?: "Failed to delete account.")
                    }
                }
            )
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            WalletManager.reset()
            _uiState.update { AuthUiState() }
            onLoggedOut()
        }
    }
}