package com.example.pawconnect.UserManagement.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.UserManagement.logic.AccountValidator
import com.example.pawconnect.UserManagement.logic.AuthViewModel
import com.example.pawconnect.ui.theme.PawConnectColors

private data class ParsedAddress(
    val line1: String,
    val postCode: String,
    val city: String,
    val state: String,
    val country: String
)

private fun parseSavedAddress(raw: String?): ParsedAddress {
    val parts = raw?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    if (parts.size >= 4) {
        val line1 = parts.dropLast(3).joinToString(", ")
        val postAndCity = parts[parts.size - 3]
        val match = Regex("^([A-Za-z0-9-]{4,10})\\s+(.+)$").find(postAndCity)
        val postCode = match?.groupValues?.get(1) ?: ""
        val city = match?.groupValues?.get(2) ?: postAndCity
        val state = parts[parts.size - 2]
        val country = parts.last()
        return ParsedAddress(line1, postCode, city, state, country)
    }
    return ParsedAddress(
        line1 = raw.orEmpty(),
        postCode = "",
        city = "",
        state = "",
        country = "Malaysia"
    )
}

@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    onLoggedOut: () -> Unit
) {
    val uiState by authViewModel.uiState.collectAsState()
    val user = uiState.currentUser ?: return

    val initialParsedAddress = remember(user.address) { parseSavedAddress(user.address) }

    var fullName by remember(user) { mutableStateOf(user.fullName) }
    var phoneNumber by remember(user) { mutableStateOf(user.phoneNumber ?: "") }
    var addressLine1 by remember(user) { mutableStateOf(initialParsedAddress.line1) }
    var postCode by remember(user) { mutableStateOf(initialParsedAddress.postCode) }
    var city by remember(user) { mutableStateOf(initialParsedAddress.city) }
    var state by remember(user) { mutableStateOf(initialParsedAddress.state) }
    var country by remember(user) { mutableStateOf(initialParsedAddress.country) }
    var organizationName by remember(user) { mutableStateOf(user.organizationName ?: "") }
    var businessType by remember(user) { mutableStateOf(user.businessType ?: "") }
    var businessDescription by remember(user) { mutableStateOf(user.businessDescription ?: "") }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PawConnectColors.Background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PawConnectColors.SoftBlue),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = PawConnectColors.PrimaryBlue
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = user.fullName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = PawConnectColors.HeaderBlue
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = user.email,
                        fontSize = 13.sp,
                        color = PawConnectColors.TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PawConnectColors.PrimaryBlue
                    ) {
                        Text(
                            text = if (user.role == "business") "Partner Account" else "Pet Owner Account",
                            color = PawConnectColors.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
            border = BorderStroke(1.dp, PawConnectColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Account Details",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PawConnectColors.TextPrimary
                )

                if (!user.isBusiness) {
                    ProfileField(
                        value = fullName,
                        onValueChange = { fullName = it; localError = null; authViewModel.clearMessages() },
                        label = "Full Name"
                    )
                    user.dateOfBirth?.let { dob ->
                        Text(
                            text = "Date of birth: $dob",
                            fontSize = 13.sp,
                            color = PawConnectColors.TextSecondary
                        )
                    }
                } else {
                    ProfileField(
                        value = organizationName,
                        onValueChange = { organizationName = it; localError = null; authViewModel.clearMessages() },
                        label = "Business Name"
                    )
                    Box {
                        OutlinedButton(
                            onClick = { typeMenuExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Text(
                                text = if (businessType.isBlank()) "Business Type" else "Business Type: $businessType",
                                color = PawConnectColors.TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = PawConnectColors.PrimaryBlue)
                        }
                        DropdownMenu(
                            expanded = typeMenuExpanded,
                            onDismissRequest = { typeMenuExpanded = false }
                        ) {
                            AccountValidator.BUSINESS_TYPES.forEach { type ->
                                DropdownMenuItem(
                                    text = { Text(type) },
                                    onClick = {
                                        businessType = type
                                        typeMenuExpanded = false
                                        localError = null
                                        authViewModel.clearMessages()
                                    }
                                )
                            }
                        }
                    }
                }

                ProfileField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it; localError = null; authViewModel.clearMessages() },
                    label = "Phone Number",
                    keyboardType = KeyboardType.Phone
                )

                ProfileField(
                    value = addressLine1,
                    onValueChange = { addressLine1 = it; localError = null; authViewModel.clearMessages() },
                    label = if (user.isBusiness) "Business Address Line 1" else "Address Line 1"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileField(
                        value = postCode,
                        onValueChange = { postCode = it; localError = null; authViewModel.clearMessages() },
                        label = "Post Code",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.42f)
                    )
                    ProfileField(
                        value = city,
                        onValueChange = { city = it; localError = null; authViewModel.clearMessages() },
                        label = "City",
                        modifier = Modifier.weight(0.58f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProfileField(
                        value = state,
                        onValueChange = { state = it; localError = null; authViewModel.clearMessages() },
                        label = "State",
                        modifier = Modifier.weight(1f)
                    )
                    ProfileField(
                        value = country,
                        onValueChange = { country = it; localError = null; authViewModel.clearMessages() },
                        label = "Country",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (user.isBusiness) {
                    ProfileField(
                        value = businessDescription,
                        onValueChange = { businessDescription = it; localError = null; authViewModel.clearMessages() },
                        label = "Business Description (optional)",
                        singleLine = false
                    )
                }

                uiState.successMessage?.let { msg ->
                    Surface(
                        color = PawConnectColors.SuccessBackground,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            color = PawConnectColors.Success,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                val displayError = localError ?: uiState.errorMessage
                displayError?.let { err ->
                    Surface(
                        color = PawConnectColors.ErrorBackground,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = PawConnectColors.Error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val addrError = AccountValidator.structuredAddress(
                            line1 = addressLine1,
                            city = city,
                            state = state,
                            postCode = postCode,
                            country = country
                        )
                        if (addrError != null) {
                            localError = addrError
                        } else {
                            val combinedAddress = AccountValidator.formatFullAddress(
                                line1 = addressLine1,
                                city = city,
                                state = state,
                                postCode = postCode,
                                country = country
                            )
                            authViewModel.updateProfile(
                                phoneNumber = phoneNumber,
                                address = combinedAddress,
                                fullName = fullName,
                                businessName = organizationName,
                                businessType = businessType,
                                businessDescription = businessDescription
                            )
                        }
                    },
                    enabled = !uiState.isLoading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PawConnectColors.ButtonBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Save Changes", fontWeight = FontWeight.Bold, color = PawConnectColors.White)
                }
            }
        }

        OutlinedButton(
            onClick = { authViewModel.logout(onLoggedOut) },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, PawConnectColors.PrimaryBlue),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = PawConnectColors.White,
                contentColor = PawConnectColors.PrimaryBlue
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Log Out", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProfileField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = PawConnectColors.Border,
            focusedBorderColor = PawConnectColors.PrimaryBlue
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier
    )
}