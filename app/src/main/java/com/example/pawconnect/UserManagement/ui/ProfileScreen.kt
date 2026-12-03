package com.example.pawconnect.UserManagement.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.UserManagement.logic.AccountValidator
import com.example.pawconnect.UserManagement.logic.AuthViewModel
import com.example.pawconnect.UserManagement.logic.ComplaintValidator
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.BusinessDto
import com.example.pawconnect.data.remote.dto.ComplaintDto
import com.example.pawconnect.data.repository.BusinessRepository
import com.example.pawconnect.data.repository.ComplaintRepository
import com.example.pawconnect.ui.theme.PawConnectColors
import kotlinx.coroutines.launch

private enum class ProfileSubPage {
    HUB,
    EDIT_PROFILE,
    WALLET,
    COMPLAINTS
}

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

    var currentSubPage by remember { mutableStateOf(ProfileSubPage.HUB) }

    // Wallet state (for User role)
    var walletBalance by remember { mutableDoubleStateOf(250.00) }

    // Module 2: Complaints & Business lookup state
    val complaintRepo = remember { ComplaintRepository() }
    val businessRepo = remember { BusinessRepository() }
    val scope = rememberCoroutineScope()

    var complaints by remember { mutableStateOf<List<ComplaintDto>>(emptyList()) }
    var businesses by remember { mutableStateOf<List<BusinessDto>>(emptyList()) }
    var isLoadingComplaints by remember { mutableStateOf(false) }

    fun refreshComplaints() {
        scope.launch {
            isLoadingComplaints = true
            if (user.isBusiness) {
                complaints = complaintRepo.fetchBusinessComplaints()
            } else {
                businesses = businessRepo.fetchBusinesses()
                complaints = complaintRepo.fetchMyComplaints()
            }
            isLoadingComplaints = false
        }
    }

    LaunchedEffect(user.id, user.isBusiness) {
        refreshComplaints()
    }

    BackHandler(enabled = currentSubPage != ProfileSubPage.HUB) {
        authViewModel.clearMessages()
        currentSubPage = ProfileSubPage.HUB
    }

    when (currentSubPage) {
        ProfileSubPage.HUB -> {
            val pendingCount = complaints.count { (it.complaintStatus ?: "Pending") == "Pending" }
            val inReviewCount = complaints.count { it.complaintStatus == "In Review" }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PawConnectColors.Background)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Account Header Card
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
                                text = if (user.isBusiness && !user.organizationName.isNullOrBlank()) {
                                    user.organizationName
                                } else {
                                    user.fullName
                                },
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
                                    text = if (user.isBusiness) "Partner Account" else "Pet Owner Account",
                                    color = PawConnectColors.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Menu Grid / Cards
                Text(
                    text = "Account & Services",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PawConnectColors.TextPrimary
                )

                // Card 1: Edit Profile / Account Details
                ProfileMenuTile(
                    icon = Icons.Default.Person,
                    title = if (user.isBusiness) "Edit Business Details" else "Edit Profile",
                    subtitle = "Update name, phone number & address",
                    onClick = {
                        authViewModel.clearMessages()
                        currentSubPage = ProfileSubPage.EDIT_PROFILE
                    }
                )

                // Card 2: My Wallet (User role)
                if (!user.isBusiness) {
                    ProfileMenuTile(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "My Wallet & Payment",
                        subtitle = "Top up balance & manage order payments",
                        badgeText = "RM %.2f".format(walletBalance),
                        badgeBg = PawConnectColors.SuccessBackground,
                        badgeColor = PawConnectColors.Success,
                        onClick = { currentSubPage = ProfileSubPage.WALLET }
                    )
                }

                // Card 3: Reports & Complaints (Module 2)
                val complaintBadgeText = when {
                    pendingCount > 0 -> "$pendingCount Pending"
                    inReviewCount > 0 -> "$inReviewCount In Review"
                    complaints.isNotEmpty() -> "${complaints.size} Tickets"
                    else -> "0 Pending"
                }
                val complaintBadgeBg = if (pendingCount > 0) Color(0xFFFFF4E5) else PawConnectColors.SoftBlue
                val complaintBadgeColor = if (pendingCount > 0) Color(0xFFB25E09) else PawConnectColors.PrimaryBlue

                ProfileMenuTile(
                    icon = Icons.Default.ReportProblem,
                    title = if (user.isBusiness) "Customer Complaints" else "Reports & Complaints",
                    subtitle = if (user.isBusiness) {
                        "Review customer reports & update ticket status"
                    } else {
                        "Submit a complaint & track ticket status"
                    },
                    badgeText = complaintBadgeText,
                    badgeBg = complaintBadgeBg,
                    badgeColor = complaintBadgeColor,
                    onClick = {
                        refreshComplaints()
                        currentSubPage = ProfileSubPage.COMPLAINTS
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Log Out Button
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

        ProfileSubPage.EDIT_PROFILE -> {
            EditProfileSubScreen(
                authViewModel = authViewModel,
                onBack = {
                    authViewModel.clearMessages()
                    currentSubPage = ProfileSubPage.HUB
                }
            )
        }

        ProfileSubPage.WALLET -> {
            WalletSubScreen(
                balance = walletBalance,
                onTopUp = { amount -> walletBalance += amount },
                onBack = { currentSubPage = ProfileSubPage.HUB }
            )
        }

        ProfileSubPage.COMPLAINTS -> {
            ComplaintManagementSubScreen(
                isBusiness = user.isBusiness,
                complaints = complaints,
                businesses = businesses,
                isLoading = isLoadingComplaints,
                complaintRepo = complaintRepo,
                onRefresh = { refreshComplaints() },
                onBack = { currentSubPage = ProfileSubPage.HUB }
            )
        }
    }
}

@Composable
private fun ProfileMenuTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgeBg: Color = PawConnectColors.SoftBlue,
    badgeColor: Color = PawConnectColors.PrimaryBlue,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
        border = BorderStroke(1.dp, PawConnectColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PawConnectColors.SoftBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = PawConnectColors.PrimaryBlue,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PawConnectColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = PawConnectColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = PawConnectColors.TextSecondary
            )
        }
    }
}

// ============================================================================
// Sub-Page 1: Edit Profile / Account Details (Module 1)
// ============================================================================
@Composable
private fun EditProfileSubScreen(
    authViewModel: AuthViewModel,
    onBack: () -> Unit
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SubPageHeader(
            title = if (user.isBusiness) "Business Details" else "Edit Profile",
            onBack = onBack
        )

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
    }
}

// ============================================================================
// Sub-Page 2: My Wallet & Payment
// ============================================================================
@Composable
private fun WalletSubScreen(
    balance: Double,
    onTopUp: (Double) -> Unit,
    onBack: () -> Unit
) {
    var topUpSuccess by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PawConnectColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SubPageHeader(title = "My Wallet", onBack = onBack)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PawConnectColors.HeaderBlue)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Available PawConnect Balance",
                    color = PawConnectColors.White.copy(alpha = 0.8f),
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "RM %.2f".format(balance),
                    color = PawConnectColors.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Used for pet shop orders & service bookings",
                    color = PawConnectColors.White.copy(alpha = 0.75f),
                    fontSize = 12.sp
                )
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
                    text = "Quick Top Up",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PawConnectColors.TextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(50.0, 100.0, 200.0).forEach { amount ->
                        OutlinedButton(
                            onClick = {
                                onTopUp(amount)
                                topUpSuccess = "Successfully topped up RM %.2f!".format(amount)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.PrimaryBlue),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "+RM ${amount.toInt()}",
                                fontWeight = FontWeight.Bold,
                                color = PawConnectColors.PrimaryBlue
                            )
                        }
                    }
                }
                topUpSuccess?.let { msg ->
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
            }
        }
    }
}

// ============================================================================
// Sub-Page 3: Reports & Complaints (Module 2 - FR 2.1 to FR 2.7)
// ============================================================================
@Composable
private fun ComplaintManagementSubScreen(
    isBusiness: Boolean,
    complaints: List<ComplaintDto>,
    businesses: List<BusinessDto>,
    isLoading: Boolean,
    complaintRepo: ComplaintRepository,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = My Tickets, 1 = Submit New

    // Create form states (User)
    var selectedBusiness by remember { mutableStateOf<BusinessDto?>(null) }
    var businessDropdownExpanded by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(ComplaintValidator.CATEGORIES.first()) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var imageUrlInput by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var receiptTicketId by remember { mutableStateOf<String?>(null) }

    // Edit & Delete dialog states (User - FR 2.4 & FR 2.6)
    var editingComplaint by remember { mutableStateOf<ComplaintDto?>(null) }
    var editDescription by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }
    var deletingComplaint by remember { mutableStateOf<ComplaintDto?>(null) }

    // Business filter state (FR 2.3 & FR 2.5)
    var statusFilter by remember { mutableStateOf("All") }

    val businessNameMap = remember(businesses) {
        businesses.associate { (it.businessId ?: "") to it.businessName }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PawConnectColors.Background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SubPageHeader(
            title = if (isBusiness) "Customer Complaints" else "Reports & Complaints",
            onBack = onBack
        )

        // Status summary strip
        val pendingCount = complaints.count { (it.complaintStatus ?: "Pending") == "Pending" }
        val inReviewCount = complaints.count { it.complaintStatus == "In Review" }
        val resolvedCount = complaints.count { it.complaintStatus == "Resolved" }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusStatChip("Pending", pendingCount, Color(0xFFFFF4E5), Color(0xFFB25E09), Modifier.weight(1f))
            StatusStatChip("In Review", inReviewCount, PawConnectColors.SoftBlue, PawConnectColors.PrimaryBlue, Modifier.weight(1f))
            StatusStatChip("Resolved", resolvedCount, PawConnectColors.SuccessBackground, PawConnectColors.Success, Modifier.weight(1f))
        }

        if (!isBusiness) {
            // User Tabs: My Tickets vs Submit Complaint
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("My Tickets (${complaints.size})") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; formError = null },
                    label = { Text("+ New Complaint") },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            // Business Status Filter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("All", "Pending", "In Review", "Resolved").forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st, fontSize = 11.sp) }
                    )
                }
            }
        }

        if (!isBusiness && selectedTab == 1) {
            // CREATE COMPLAINT FORM (FR 2.1, FR 2.2)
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
                        text = "Submit a Formal Complaint",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PawConnectColors.TextPrimary
                    )

                    // Target Business Dropdown
                    Box {
                        OutlinedButton(
                            onClick = { businessDropdownExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Text(
                                text = selectedBusiness?.let { "${it.businessName} (${it.businessId})" }
                                    ?: "Select Target Business / Shelter *",
                                color = if (selectedBusiness == null) PawConnectColors.TextSecondary else PawConnectColors.TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = businessDropdownExpanded,
                            onDismissRequest = { businessDropdownExpanded = false }
                        ) {
                            businesses.forEach { biz ->
                                DropdownMenuItem(
                                    text = { Text("${biz.businessName} (${biz.businessType})") },
                                    onClick = {
                                        selectedBusiness = biz
                                        businessDropdownExpanded = false
                                        formError = null
                                    }
                                )
                            }
                        }
                    }

                    // Category Dropdown
                    Box {
                        OutlinedButton(
                            onClick = { categoryDropdownExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PawConnectColors.Border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Text(
                                text = "Category: $selectedCategory",
                                color = PawConnectColors.TextPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = categoryDropdownExpanded,
                            onDismissRequest = { categoryDropdownExpanded = false }
                        ) {
                            ComplaintValidator.CATEGORIES.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        selectedCategory = cat
                                        categoryDropdownExpanded = false
                                        formError = null
                                    }
                                )
                            }
                        }
                    }

                    // Description (10 - 1000 chars)
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            if (it.length <= 1000) {
                                description = it
                                formError = null
                            }
                        },
                        label = { Text("Complaint Details (10–1000 characters) *") },
                        minLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${description.trim().length} / 1000 characters",
                        fontSize = 11.sp,
                        color = if (description.trim().length < 10) PawConnectColors.TextSecondary else PawConnectColors.Success,
                        modifier = Modifier.align(Alignment.End)
                    )

                    // Optional Evidence Image URL
                    OutlinedTextField(
                        value = imageUrlInput,
                        onValueChange = { imageUrlInput = it },
                        label = { Text("Evidence Image URL (Optional)") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    formError?.let { err ->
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
                            val uid = UserSession.userId
                            val bizId = selectedBusiness?.businessId.orEmpty()
                            val validationError = ComplaintValidator.validate(bizId, selectedCategory, description)
                            if (uid == null) {
                                formError = "User session not found. Please log in again."
                            } else if (validationError != null) {
                                formError = validationError
                            } else {
                                isSubmitting = true
                                scope.launch {
                                    val dto = ComplaintDto(
                                        userId = uid,
                                        businessId = bizId,
                                        category = selectedCategory,
                                        description = description.trim(),
                                        imageUrl = imageUrlInput.trim().ifBlank { null },
                                        complaintStatus = "Pending"
                                    )
                                    val result = complaintRepo.submitComplaint(dto)
                                    isSubmitting = false
                                    result.onSuccess { saved ->
                                        receiptTicketId = saved.complaintId ?: "Generated"
                                        description = ""
                                        imageUrlInput = ""
                                        selectedBusiness = null
                                        onRefresh()
                                    }.onFailure { e ->
                                        formError = e.message ?: "Submission failed."
                                    }
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PawConnectColors.ButtonBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = if (isSubmitting) "Submitting..." else "Submit Complaint",
                            fontWeight = FontWeight.Bold,
                            color = PawConnectColors.White
                        )
                    }
                }
            }
        } else {
            // READ COMPLAINTS LIST (User or Business)
            val displayedComplaints = if (isBusiness && statusFilter != "All") {
                complaints.filter { (it.complaintStatus ?: "Pending") == statusFilter }
            } else {
                complaints
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PawConnectColors.PrimaryBlue)
                }
            } else if (displayedComplaints.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
                    border = BorderStroke(1.dp, PawConnectColors.Border)
                ) {
                    Text(
                        text = "No complaint tickets found.",
                        color = PawConnectColors.TextSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                displayedComplaints.forEach { item ->
                    val status = item.complaintStatus ?: "Pending"
                    val ticketId = item.complaintId ?: "C----"
                    val targetName = businessNameMap[item.businessId] ?: item.businessId

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
                        border = BorderStroke(1.dp, PawConnectColors.Border)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$ticketId • ${item.category}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = PawConnectColors.HeaderBlue
                                )
                                ComplaintStatusBadge(status)
                            }

                            Text(
                                text = if (isBusiness) "From User: ${item.userId}" else "Target: $targetName",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PawConnectColors.TextSecondary
                            )

                            Text(
                                text = item.description,
                                fontSize = 13.sp,
                                color = PawConnectColors.TextPrimary
                            )

                            item.createdAt?.let {
                                Text(
                                    text = "Submitted: ${it.take(19).replace("T", " ")}",
                                    fontSize = 11.sp,
                                    color = PawConnectColors.TextSecondary
                                )
                            }

                            // User Actions when status is Pending (FR 2.4 Edit & FR 2.6 Withdraw)
                            if (!isBusiness && status == "Pending" && item.complaintId != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            editingComplaint = item
                                            editDescription = item.description
                                            editCategory = item.category
                                            editError = null
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Edit", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { deletingComplaint = item },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, PawConnectColors.Error),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PawConnectColors.Error),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Withdraw", fontSize = 12.sp)
                                    }
                                }
                            }

                            // Business Actions: Update Status (FR 2.5)
                            if (isBusiness && item.complaintId != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("In Review", "Resolved", "Dismissed").forEach { nextStatus ->
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    complaintRepo.updateStatus(item.complaintId, nextStatus)
                                                    onRefresh()
                                                }
                                            },
                                            enabled = status != nextStatus,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(nextStatus, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Acknowledgement Receipt Dialog (FR 2.2)
    receiptTicketId?.let { ticketId ->
        AlertDialog(
            onDismissRequest = {
                receiptTicketId = null
                selectedTab = 0
            },
            title = { Text("Complaint Submitted", fontWeight = FontWeight.Bold) },
            text = {
                Text("Your complaint has been recorded with Ticket ID: $ticketId.\nCurrent Status: Pending.")
            },
            confirmButton = {
                TextButton(onClick = {
                    receiptTicketId = null
                    selectedTab = 0
                }) {
                    Text("View My Tickets")
                }
            }
        )
    }

    // Edit Pending Complaint Dialog (FR 2.4)
    editingComplaint?.let { target ->
        AlertDialog(
            onDismissRequest = { editingComplaint = null },
            title = { Text("Edit Complaint (${target.complaintId})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editDescription,
                        onValueChange = { if (it.length <= 1000) editDescription = it; editError = null },
                        label = { Text("Updated Details (10–1000 chars)") },
                        minLines = 3
                    )
                    editError?.let {
                        Text(text = it, color = PawConnectColors.Error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val err = ComplaintValidator.validate(target.businessId, editCategory, editDescription)
                    if (err != null) {
                        editError = err
                    } else if (target.complaintId != null) {
                        scope.launch {
                            complaintRepo.updateComplaintDetails(
                                complaintId = target.complaintId,
                                businessId = target.businessId,
                                category = editCategory,
                                description = editDescription.trim(),
                                imageUrl = target.imageUrl
                            )
                            editingComplaint = null
                            onRefresh()
                        }
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingComplaint = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Withdraw Confirmation Dialog (FR 2.6)
    deletingComplaint?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingComplaint = null },
            title = { Text("Withdraw Complaint?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to withdraw ticket ${target.complaintId}? This action cannot be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.complaintId
                    deletingComplaint = null
                    if (id != null) {
                        scope.launch {
                            complaintRepo.deleteComplaint(id)
                            onRefresh()
                        }
                    }
                }) {
                    Text("Withdraw", color = PawConnectColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingComplaint = null }) {
                    Text("Keep")
                }
            }
        )
    }
}

@Composable
private fun SubPageHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = PawConnectColors.HeaderBlue
            )
        }
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = PawConnectColors.HeaderBlue
        )
    }
}

@Composable
private fun StatusStatChip(
    label: String,
    count: Int,
    bgColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = count.toString(), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = textColor)
            Text(text = label, fontSize = 11.sp, color = textColor)
        }
    }
}

@Composable
private fun ComplaintStatusBadge(status: String) {
    val (bg, fg) = when (status) {
        "Pending" -> Color(0xFFFFF4E5) to Color(0xFFB25E09)
        "In Review" -> PawConnectColors.SoftBlue to PawConnectColors.PrimaryBlue
        "Resolved" -> PawConnectColors.SuccessBackground to PawConnectColors.Success
        else -> Color(0xFFEEEEEE) to PawConnectColors.TextSecondary
    }
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = status,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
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