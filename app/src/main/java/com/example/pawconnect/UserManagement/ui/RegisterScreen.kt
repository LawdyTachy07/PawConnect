package com.example.pawconnect.UserManagement.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.pawconnect.UserManagement.data.UserProfile
import com.example.pawconnect.UserManagement.logic.AccountValidator
import com.example.pawconnect.UserManagement.logic.AuthViewModel
import com.example.pawconnect.ui.theme.PawConnectColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class AreaPreset(
    val label: String,
    val postCode: String,
    val city: String,
    val state: String
)

private val MALAYSIA_AREA_PRESETS = listOf(
    AreaPreset("Bayan Lepas, Penang (11900)", "11900", "Bayan Lepas", "Penang"),
    AreaPreset("George Town, Penang (10200)", "10200", "George Town", "Penang"),
    AreaPreset("Butterworth, Penang (12000)", "12000", "Butterworth", "Penang"),
    AreaPreset("Setapak, Kuala Lumpur (53300)", "53300", "Kuala Lumpur", "Wilayah Persekutuan"),
    AreaPreset("Cheras, Kuala Lumpur (56000)", "56000", "Kuala Lumpur", "Wilayah Persekutuan"),
    AreaPreset("Subang Jaya, Selangor (47500)", "47500", "Subang Jaya", "Selangor"),
    AreaPreset("Petaling Jaya, Selangor (46200)", "46200", "Petaling Jaya", "Selangor"),
    AreaPreset("Shah Alam, Selangor (40000)", "40000", "Shah Alam", "Selangor"),
    AreaPreset("Johor Bahru, Johor (80000)", "80000", "Johor Bahru", "Johor"),
    AreaPreset("Ipoh, Perak (30000)", "30000", "Ipoh", "Perak"),
    AreaPreset("Melaka City, Melaka (75000)", "75000", "Melaka", "Melaka"),
    AreaPreset("Kota Kinabalu, Sabah (88000)", "88000", "Kota Kinabalu", "Sabah"),
    AreaPreset("Kuching, Sarawak (93000)", "93000", "Kuching", "Sarawak")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    authViewModel: AuthViewModel,
    initialRole: String = "user",
    onNavigateBack: () -> Unit,
    onRegisterSuccess: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val uiState by authViewModel.uiState.collectAsState()
    val isPartner = initialRole == "business"

    var fullName by remember { mutableStateOf("") }
    var organizationName by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    var areaSearchQuery by remember { mutableStateOf("") }
    var isLocating by remember { mutableStateOf(false) }
    var locationHint by remember { mutableStateOf<String?>(null) }

    var addressLine1 by remember { mutableStateOf("") }
    var postCode by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var state by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Malaysia") }

    var businessType by remember { mutableStateOf("") }
    var businessDescription by remember { mutableStateOf("") }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var fieldErrors by remember { mutableStateOf(emptyMap<String, String>()) }

    fun clearFieldError(key: String) {
        if (fieldErrors.containsKey(key)) {
            fieldErrors = fieldErrors - key
        }
        authViewModel.clearMessages()
    }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage ?: return@LaunchedEffect
        when {
            msg.contains("phone number", ignoreCase = true) -> {
                fieldErrors = fieldErrors + ("phone" to msg)
            }
            msg.contains("email", ignoreCase = true) -> {
                fieldErrors = fieldErrors + ("email" to msg)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocationAddress() {
        scope.launch {
            isLocating = true
            locationHint = null
            val result = withContext(Dispatchers.IO) {
                try {
                    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                    val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                        ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                        ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)

                    if (loc == null) {
                        null
                    } else {
                        @Suppress("DEPRECATION")
                        val geocoder = Geocoder(context, Locale.getDefault())
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
                    }
                } catch (_: Exception) {
                    null
                }
            }
            isLocating = false
            if (result != null) {
                val street = listOfNotNull(result.subThoroughfare, result.thoroughfare)
                    .joinToString(" ")
                    .ifBlank { result.featureName ?: result.subLocality ?: "" }
                if (street.isNotBlank()) addressLine1 = street
                result.postalCode?.let { postCode = it }
                (result.locality ?: result.subAdminArea)?.let { city = it }
                result.adminArea?.let { state = it }
                result.countryName?.let { country = it }
                fieldErrors = fieldErrors - setOf("line1", "postCode", "city", "state", "country")
                locationHint = "Location detected! Please verify your unit/house number."
            } else {
                locationHint = "Unable to detect GPS location. Search your area below or enter manually."
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentLocationAddress()
        } else {
            locationHint = "Location permission denied. You can still search or type your address manually."
        }
    }

    val dateBounds = remember {
        val localToday = Calendar.getInstance()
        val year = localToday.get(Calendar.YEAR)
        val month = localToday.get(Calendar.MONTH)
        val day = localToday.get(Calendar.DAY_OF_MONTH)

        val minUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(year - 120, month, day)
        }
        val maxAdultUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(year - 18, month, day)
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
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis in minMillis..maxMillis
                override fun isSelectableYear(year: Int): Boolean = year in allowedYears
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
                            clearFieldError("dob")
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm", color = PawConnectColors.PrimaryBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = PawConnectColors.TextSecondary)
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
                        .verticalScroll(scrollState)
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPartner) "BUSINESS REGISTRATION" else "USER REGISTRATION",
                                color = PawConnectColors.PrimaryBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isPartner) "Create business account" else "Create your account",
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
                            onValueChange = { fullName = it; clearFieldError("name") },
                            placeholder = "e.g. Aina Nabila",
                            errorMessage = fieldErrors["name"],
                            leading = { Icon(Icons.Outlined.Person, contentDescription = null, tint = PawConnectColors.PrimaryBlue) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        RegLabel("Date of birth")
                        val dobErr = fieldErrors["dob"]
                        OutlinedButton(
                            onClick = {
                                clearFieldError("dob")
                                showDatePicker = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (dobErr != null) PawConnectColors.Error else PawConnectColors.Border),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Cake,
                                contentDescription = null,
                                tint = if (dobErr != null) PawConnectColors.Error else PawConnectColors.PrimaryBlue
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
                        FieldWarningRow(dobErr)
                    } else {
                        RegLabel("Business name")
                        RegTextField(
                            value = organizationName,
                            onValueChange = { organizationName = it; clearFieldError("name") },
                            placeholder = "e.g. Happy Tails Pet Centre",
                            errorMessage = fieldErrors["name"],
                            leading = { Icon(Icons.Outlined.Business, contentDescription = null, tint = PawConnectColors.PrimaryBlue) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        RegLabel("Business type")
                        val typeErr = fieldErrors["bizType"]
                        Box {
                            OutlinedButton(
                                onClick = { typeMenuExpanded = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (typeErr != null) PawConnectColors.Error else PawConnectColors.Border),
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
                                            clearFieldError("bizType")
                                        }
                                    )
                                }
                            }
                        }
                        FieldWarningRow(typeErr)

                        Spacer(modifier = Modifier.height(12.dp))
                        RegLabel("Business description (optional)")
                        RegTextField(
                            value = businessDescription,
                            onValueChange = { businessDescription = it; clearFieldError("bizDesc") },
                            placeholder = "What does your business offer?",
                            errorMessage = fieldErrors["bizDesc"],
                            leading = { Icon(Icons.Outlined.Description, contentDescription = null, tint = PawConnectColors.PrimaryBlue) },
                            singleLine = false
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPartner) "Business address" else "Home address",
                            color = PawConnectColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = {
                                val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                                val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                                if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
                                    fetchCurrentLocationAddress()
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = null,
                                tint = PawConnectColors.PrimaryBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isLocating) "Locating..." else "Use Current Location",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PawConnectColors.PrimaryBlue
                            )
                        }
                    }

                    OutlinedTextField(
                        value = areaSearchQuery,
                        onValueChange = { areaSearchQuery = it },
                        placeholder = {
                            Text(
                                "Search area or postcode to auto-fill (e.g. Bayan Lepas, 53300)",
                                fontSize = 12.sp,
                                color = PawConnectColors.TextSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = PawConnectColors.PrimaryBlue, modifier = Modifier.size(18.dp))
                        },
                        trailingIcon = {
                            if (areaSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { areaSearchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = PawConnectColors.SoftBlue.copy(alpha = 0.35f),
                            focusedContainerColor = PawConnectColors.SoftBlue.copy(alpha = 0.35f),
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    val matchedAreas = remember(areaSearchQuery) {
                        if (areaSearchQuery.trim().length < 2) emptyList()
                        else MALAYSIA_AREA_PRESETS.filter {
                            it.label.contains(areaSearchQuery.trim(), ignoreCase = true)
                        }.take(4)
                    }
                    if (matchedAreas.isNotEmpty()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            colors = CardDefaults.cardColors(containerColor = PawConnectColors.White)
                        ) {
                            Column {
                                matchedAreas.forEach { preset ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                postCode = preset.postCode
                                                city = preset.city
                                                state = preset.state
                                                country = "Malaysia"
                                                areaSearchQuery = ""
                                                fieldErrors = fieldErrors - setOf("postCode", "city", "state", "country")
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.LocationOn,
                                            contentDescription = null,
                                            tint = PawConnectColors.PrimaryBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(preset.label, fontSize = 13.sp, color = PawConnectColors.TextPrimary)
                                    }
                                }
                            }
                        }
                    }

                    locationHint?.let { hint ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = hint, fontSize = 11.sp, color = PawConnectColors.PrimaryBlue)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    RegTextField(
                        value = addressLine1,
                        onValueChange = { addressLine1 = it; clearFieldError("line1") },
                        placeholder = "Address line 1 (e.g. No. 12, Jalan Bunga)",
                        errorMessage = fieldErrors["line1"],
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
                                onValueChange = { postCode = it; clearFieldError("postCode") },
                                placeholder = "e.g. 53300",
                                errorMessage = fieldErrors["postCode"],
                                keyboardType = KeyboardType.Number
                            )
                        }
                        Column(modifier = Modifier.weight(0.58f)) {
                            RegLabel("City")
                            RegTextField(
                                value = city,
                                onValueChange = { city = it; clearFieldError("city") },
                                placeholder = "e.g. Kuala Lumpur",
                                errorMessage = fieldErrors["city"]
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
                                onValueChange = { state = it; clearFieldError("state") },
                                placeholder = "e.g. Selangor",
                                errorMessage = fieldErrors["state"]
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            RegLabel("Country")
                            RegTextField(
                                value = country,
                                onValueChange = { country = it; clearFieldError("country") },
                                placeholder = "e.g. Malaysia",
                                errorMessage = fieldErrors["country"]
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    RegLabel("Email address")
                    val emailErr = fieldErrors["email"]
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; clearFieldError("email") },
                        placeholder = { Text("e.g. name@email.com", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Text("@", color = PawConnectColors.PrimaryBlue, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        },
                        isError = emailErr != null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue,
                            errorBorderColor = PawConnectColors.Error
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FieldWarningRow(emailErr)

                    Spacer(modifier = Modifier.height(12.dp))
                    RegLabel("Phone number")
                    val phoneErr = fieldErrors["phone"]
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it; clearFieldError("phone") },
                        placeholder = { Text("e.g. 012 345 6789", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Phone, contentDescription = null, tint = PawConnectColors.PrimaryBlue, modifier = Modifier.size(18.dp))
                        },
                        isError = phoneErr != null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue,
                            errorBorderColor = PawConnectColors.Error
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FieldWarningRow(phoneErr)

                    Spacer(modifier = Modifier.height(12.dp))
                    RegLabel("Password")
                    val passErr = fieldErrors["password"]
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            if (it.length <= 15) {
                                password = it
                                clearFieldError("password")
                            }
                        },
                        placeholder = { Text("8–15 chars, Aa1@ (no spaces)", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = PawConnectColors.PrimaryBlue, modifier = Modifier.size(18.dp))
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
                        isError = passErr != null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue,
                            errorBorderColor = PawConnectColors.Error
                        ),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FieldWarningRow(passErr)

                    val pwStatus = remember(password) { AccountValidator.evaluatePassword(password) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, start = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        PasswordChecklistItem("8–15 characters & no spaces", pwStatus.lengthValid && pwStatus.noSpaces)
                        PasswordChecklistItem("Uppercase (A-Z) & lowercase (a-z)", pwStatus.hasUppercase && pwStatus.hasLowercase)
                        PasswordChecklistItem("At least 1 number (0-9) & 1 special symbol (@#!\$)", pwStatus.hasDigit && pwStatus.hasSpecial)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    RegLabel("Confirm password")
                    val confirmErr = fieldErrors["confirmPassword"]
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            if (it.length <= 15) {
                                confirmPassword = it
                                clearFieldError("confirmPassword")
                            }
                        },
                        placeholder = { Text("Repeat your password", fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = PawConnectColors.PrimaryBlue, modifier = Modifier.size(18.dp))
                        },
                        isError = confirmErr != null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = PawConnectColors.Border,
                            focusedBorderColor = PawConnectColors.PrimaryBlue,
                            errorBorderColor = PawConnectColors.Error
                        ),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FieldWarningRow(confirmErr)

                    val generalError = uiState.errorMessage?.takeIf {
                        !it.contains("phone number", ignoreCase = true) && !it.contains("email", ignoreCase = true)
                    }
                    generalError?.let { err ->
                        Spacer(modifier = Modifier.height(10.dp))
                        FieldWarningRow(err)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            val errors = linkedMapOf<String, String>()
                            if (!isPartner) {
                                AccountValidator.fullName(fullName)?.let { errors["name"] = it }
                                AccountValidator.dateOfBirth(dateOfBirth)?.let { errors["dob"] = it }
                            } else {
                                AccountValidator.businessName(organizationName)?.let { errors["name"] = it }
                                AccountValidator.businessType(businessType)?.let { errors["bizType"] = it }
                                AccountValidator.businessDescription(businessDescription)?.let { errors["bizDesc"] = it }
                            }
                            AccountValidator.addressLine1(addressLine1)?.let { errors["line1"] = it }
                            AccountValidator.postCode(postCode)?.let { errors["postCode"] = it }
                            AccountValidator.city(city)?.let { errors["city"] = it }
                            AccountValidator.state(state)?.let { errors["state"] = it }
                            AccountValidator.country(country)?.let { errors["country"] = it }
                            AccountValidator.email(email)?.let { errors["email"] = it }
                            AccountValidator.phone(phoneNumber)?.let { errors["phone"] = it }
                            AccountValidator.password(password)?.let { errors["password"] = it }
                            if (confirmPassword.isEmpty()) {
                                errors["confirmPassword"] = "Please confirm your password."
                            } else if (password != confirmPassword) {
                                errors["confirmPassword"] = "Passwords do not match."
                            }

                            fieldErrors = errors
                            if (errors.isNotEmpty()) {
                                scope.launch { scrollState.animateScrollTo(0) }
                                return@Button
                            }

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
                                text = if (isPartner) "Create Business account" else "Create User account",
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
private fun FieldWarningRow(errorMessage: String?) {
    if (errorMessage != null) {
        Row(
            modifier = Modifier.padding(top = 4.dp, start = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = "Warning",
                tint = PawConnectColors.Error,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = errorMessage,
                color = PawConnectColors.Error,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun PasswordChecklistItem(text: String, met: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (met) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (met) PawConnectColors.Success else PawConnectColors.TextSecondary,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            fontSize = 11.sp,
            color = if (met) PawConnectColors.Success else PawConnectColors.TextSecondary
        )
    }
}

@Composable
private fun RegTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    errorMessage: String? = null,
    leading: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, fontSize = 13.sp, color = PawConnectColors.TextSecondary) },
        leadingIcon = leading,
        isError = errorMessage != null,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = PawConnectColors.Border,
            focusedBorderColor = PawConnectColors.PrimaryBlue,
            errorBorderColor = PawConnectColors.Error
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth()
    )
    FieldWarningRow(errorMessage)
}