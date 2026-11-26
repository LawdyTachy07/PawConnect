package com.example.pawconnect.UserManagement.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.UserManagement.logic.AccountValidator
import com.example.pawconnect.UserManagement.logic.AuthViewModel
import com.example.pawconnect.ui.theme.PawConnectColors

@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    onLoggedOut: () -> Unit
) {
    val uiState by authViewModel.uiState.collectAsState()
    val user = uiState.currentUser

    var fullName by remember(user) { mutableStateOf(user?.fullName ?: "") }                 // user
    var phoneNumber by remember(user) { mutableStateOf(user?.phoneNumber ?: "") }
    var address by remember(user) { mutableStateOf(user?.address ?: "") }                   // home / business address
    var organizationName by remember(user) { mutableStateOf(user?.organizationName ?: "") } // business name
    var businessType by remember(user) { mutableStateOf(user?.businessType ?: "") }
    var businessDescription by remember(user) { mutableStateOf(user?.businessDescription ?: "") }
    var typeMenuExpanded by remember { mutableStateOf(false) }

    if (user == null) return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PawConnectColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Soft Blue Hero Card matching Adopt Screen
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

        // White Form Card matching UserCheckoutScreen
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
                    ProfileField(value = fullName, onValueChange = { fullName = it }, label = "Full Name")
                    user.dateOfBirth?.let { dob ->
                        Text(
                            text = "Date of birth: $dob",
                            fontSize = 13.sp,
                            color = PawConnectColors.TextSecondary
                        )
                    }
                } else {
                    ProfileField(value = organizationName, onValueChange = { organizationName = it }, label = "Business Name")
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
                                    }
                                )
                            }
                        }
                    }
                }

                ProfileField(value = phoneNumber, onValueChange = { phoneNumber = it }, label = "Phone Number")

                ProfileField(
                    value = address,
                    onValueChange = { address = it },
                    label = if (user.isBusiness) "Business Address" else "Home Address",
                    singleLine = false
                )

                if (user.isBusiness) {
                    ProfileField(
                        value = businessDescription,
                        onValueChange = { businessDescription = it },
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

                uiState.errorMessage?.let { err ->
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
                        authViewModel.updateProfile(
                            phoneNumber = phoneNumber,
                            address = address,
                            fullName = fullName,
                            businessName = organizationName,
                            businessType = businessType,
                            businessDescription = businessDescription
                        )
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
    singleLine: Boolean = true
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
        modifier = Modifier.fillMaxWidth()
    )
}
