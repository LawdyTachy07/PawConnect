package com.example.pawconnect.UserManagement.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.UserManagement.data.UserProfile
import com.example.pawconnect.UserManagement.logic.AccountValidator
import com.example.pawconnect.UserManagement.logic.AuthViewModel
import com.example.pawconnect.ui.theme.PawConnectColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    authViewModel: AuthViewModel,
    initialRole: String = "user",
    onNavigateBack: () -> Unit,
    onRegisterSuccess: (UserProfile) -> Unit
) {
    val uiState by authViewModel.uiState.collectAsState()
    val isPartner = initialRole == "business"

    var fullName by remember { mutableStateOf("") }
    var organizationName by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    var addressLine1 by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var postCode by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Malaysia") }

    var businessType by remember { mutableStateOf("") }
    var businessDescription by remember { mutableStateOf("") }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    // Pre-calculate valid UTC boundaries matching AccountValidator (120 years ago to 18 years ago)
    val dateBounds = remember {
        val localToday = Calendar.getInstance()
        val year = localToday.get(Calendar.YEAR)
        val month = localToday.get(Calendar.MONTH)
        val day = localToday.get(Calendar.DAY_OF_MONTH)

        val minUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year - 120, month, day)
        }
        val maxAdultUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year - 18, month, day)
        }
        Triple(minUtc.timeInMillis, maxAdultUtc.timeInMillis, (year - 120)..(year - 18))
    }

    if (showDatePicker) {
        val (minMillis, maxMillis, allowedYears) = dateBounds
        val initialSelectedMillis = remember(dateOfBirth) {
            if (dateOfBirth.isNotBlank()) {
                try {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }.parse(dateOfBirth)?.time
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }
        }

        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialSelectedMillis,
            initialDisplayedMonthMillis = initialSelectedMillis ?: maxMillis,
            yearRange = allowedYears,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis in minMillis..maxMillis
                }

                override fun isSelectableYear(year: Int): Boolean {
                    return year in allowedYears
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            dateOfBirth = formatter.format(Date(millis))
                            localError = null
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(
                        text = "Confirm",
                        color = PawConnectColors.PrimaryBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(text = "Cancel", color = PawConnectColors.TextSecondary)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = PawConnectColors.White)
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = PawConnectColors.White,
                    selectedDayContainerColor = PawConnectColors.PrimaryBlue,
                    selectedDayContentColor = PawConnectColors.White,
                    todayDateBorderColor = PawConnectColors.PrimaryBlue,
                    todayContentColor = PawConnectColors.PrimaryBlue
                )
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PawConnectColors.HeaderBlue)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = PawConnectColors.PrimaryBlue
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Pets,
                            contentDescription = null,
                            tint = PawConnectColors.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = PawConnectColors.White, fontWeight = FontWeight.ExtraBold)) {
                            append("Paw")
                        }
                        withStyle(SpanStyle(color = PawConnectColors.SoftBlue, fontWeight = FontWeight.ExtraBold)) {
                            append("Connect")
                        }
                    },
                    fontSize = 20.sp
                )
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = PawConnectColors.White,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPartner) "PARTNER REGISTRATION" else "USER REGISTRATION",
                                color = PawConnectColors.PrimaryBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isPartner) "Create partner account" else "Create your account",
                                color = PawConnectColors.TextPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isPartner) {
                                    "Manage pet adoptions, products and bookings."
                                } else {
                                    "Find pets, shop essentials and book trusted pet care."
                                },
                                color = PawConnectColors.TextSecondary,
                                fontSize = 13.sp
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable {
                                    authViewModel.clearMessages()
                                    onNavigateBack()
                                },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            color = PawConnectColors.White
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = PawConnectColors.PrimaryBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (!isPartner) {
                        RegLabel("Full name")
                        RegTextField(
                            value = fullName,
                            onValueChange = { fullName = it; localError = null },
                            placeholder = "e.g. Aina Nabila",
                            leading = { Icon(Icons.Outlined.Person, contentDescription = null, tint = PawConnectColors.PrimaryBlue) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        RegLabel("Date of birth")
                        OutlinedButton(
                            onClick = {
                                localError = null
                                showDatePicker = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Cake,
                                contentDescription = null,
                                tint = PawConnectColors.PrimaryBlue
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = dateOfBirth.ifBlank { "Select date of birth" },
                                color = if (dateOfBirth.isBlank()) PawConnectColors.TextSecondary else PawConnectColors.TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = "Pick date",
                                tint = PawConnectColors.PrimaryBlue
                            )
                        }
                    } else {
                        RegLabel("Business name")
                        RegTextField(
                            value = organizationName,
                            onValueChange = { organizationName = it; localError = null },
                            placeholder = "e.g. Happy Tails Pet Centre",
                            leading = { Icon(Icons.Outlined.Business, contentDescription = null, tint = PawConnectColors.PrimaryBlue) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        RegLabel("Business type")
                        Box {
                            OutlinedButton(
                                onClick = { typeMenuExpanded = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PawConnectColors.Border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                            ) {
                                Icon(Icons.Outlined.Storefront, contentDescription = null, tint = PawConnectColors.PrimaryBlue)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = businessType.ifBlank { "Choose business type" },
                                    color = if (businessType.isBlank()) PawConnectColors.TextSecondary else PawConnectColors.TextPrimary,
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
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        RegLabel("Business description (optional)")
                        RegTextField(
                            value = businessDescription,
                            onValueChange = { businessDescription = it; localError = null },
                            placeholder = "What does your business offer?",
                            leading = { Icon(Icons.Outlined.Description, contentDescription = null, tint = PawConnectColors.PrimaryBlue) },
                            singleLine = false
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    RegLabel(if (isPartner) "Business address" else "Home address")
                    RegTextField(
                        value = addressLine1,
                        onValueChange = { addressLine1 = it; localError = null },
                        placeholder = "Address line 1 (e.g. No. 12, Jalan Bunga)",
                        leading = {
                            Icon(
                                imageVector = if (isPartner) Icons.Outlined.LocationOn else Icons.Outlined.Home,
                                contentDescription = null,
                                tint = PawConnectColors.PrimaryBlue
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(0.42f)) {
                            RegLabel("Post code")
                            RegTextField(
                                value = postCode,
                                onValueChange = { postCode = it; localError = null },
                                placeholder = "e.g. 53300",
                                keyboardType = KeyboardType.Number
                            )
                        }
                        Column(modifier = Modifier.weight(0.58f)) {
                            RegLabel("City")
                            RegTextField(
                                value = city,
                                onValueChange = { city = it; localError = null },
                                placeholder = "e.g. Kuala Lumpur"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            RegLabel("State")
                            RegTextField(
                                value = state,
                                onValueChange = { state = it; localError = null },
                                placeholder = "e.g. Selangor"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            RegLabel("Country")
                            RegTextField(
                                value = country,
                                onValueChange = { country = it; localError = null },
                                placeholder = "e.g. Malaysia"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    RegLabel("Email address")
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; localError = null },
                        placeholder = { Text("e.g. name@email.com", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Text("@", color = PawConnectColors.PrimaryBlue, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    RegLabel("Phone number")
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it; localError = null },
                        placeholder = { Text("e.g. 60 12 345 6789", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Text("+", color = PawConnectColors.PrimaryBlue, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    RegLabel("Password")
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; localError = null },
                        placeholder = { Text("Minimum 6 characters", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(PawConnectColors.PrimaryBlue, CircleShape)
                            )
                        },
                        trailingIcon = {
                            TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                Text(
                                    text = if (passwordVisible) "Hide" else "Show",
                                    color = PawConnectColors.PrimaryBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue
                        ),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    RegLabel("Confirm password")
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; localError = null },
                        placeholder = { Text("Repeat your password", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(PawConnectColors.PrimaryBlue, CircleShape)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue
                        ),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val displayError = localError ?: uiState.errorMessage
                    displayError?.let { err ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = err, color = PawConnectColors.Error, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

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
                            } else if (password != confirmPassword) {
                                localError = "Passwords do not match."
                            } else {
                                val combinedAddress = AccountValidator.formatFullAddress(
                                    line1 = addressLine1,
                                    city = city,
                                    state = state,
                                    postCode = postCode,
                                    country = country
                                )
                                authViewModel.register(
                                    email = email,
                                    password = password,
                                    role = initialRole,
                                    phoneNumber = phoneNumber,
                                    fullName = fullName,
                                    dateOfBirth = dateOfBirth,
                                    address = if (!isPartner) combinedAddress else "",
                                    businessName = organizationName,
                                    businessType = businessType,
                                    businessAddress = if (isPartner) combinedAddress else "",
                                    businessDescription = businessDescription,
                                    onSuccess = onRegisterSuccess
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
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = PawConnectColors.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (isPartner) "Create Partner account" else "Create User account",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = PawConnectColors.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = PawConnectColors.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                authViewModel.clearMessages()
                                onNavigateBack()
                            },
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(text = "Already have an account? ", color = PawConnectColors.TextSecondary, fontSize = 12.sp)
                        Text(
                            text = "Login",
                            color = PawConnectColors.PrimaryBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun RegLabel(text: String) {
    Text(text = text, color = PawConnectColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun RegTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leading: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
        leadingIcon = leading,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = PawConnectColors.Border,
            focusedBorderColor = PawConnectColors.PrimaryBlue
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth()
    )
}