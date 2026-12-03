package com.example.pawconnect.UserManagement.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.UserManagement.logic.AuthViewModel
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

@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    onLoggedOut: () -> Unit
) {
    val uiState by authViewModel.uiState.collectAsState()
    val user = uiState.currentUser ?: return

    var currentSubPage by remember { mutableStateOf(ProfileSubPage.HUB) }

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

                Text(
                    text = "Account & Services",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PawConnectColors.TextPrimary
                )

                // Tile 1: Edit Profile (Module 1)
                ProfileMenuTile(
                    icon = Icons.Default.Person,
                    title = if (user.isBusiness) "Edit Business Details" else "Edit Profile",
                    subtitle = "Update name, phone number & address",
                    onClick = {
                        authViewModel.clearMessages()
                        currentSubPage = ProfileSubPage.EDIT_PROFILE
                    }
                )

                // Tile 2: My Wallet & Payment (Shared via WalletManager)
                if (!user.isBusiness) {
                    ProfileMenuTile(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "My Wallet & Payment",
                        subtitle = "Top up balance & manage order payments",
                        badgeText = "RM %.2f".format(WalletManager.balance),
                        badgeBg = PawConnectColors.SuccessBackground,
                        badgeColor = PawConnectColors.Success,
                        onClick = { currentSubPage = ProfileSubPage.WALLET }
                    )
                }

                // Tile 3: Reports & Complaints (Module 2)
                val complaintBadgeText = when {
                    pendingCount > 0 -> "$pendingCount Pending"
                    inReviewCount > 0 -> "$inReviewCount In Review"
                    complaints.isNotEmpty() -> "${complaints.size} Records"
                    else -> "0 Pending"
                }
                val complaintBadgeBg = if (pendingCount > 0) Color(0xFFFFF4E5) else PawConnectColors.SoftBlue
                val complaintBadgeColor = if (pendingCount > 0) Color(0xFFB25E09) else PawConnectColors.PrimaryBlue

                ProfileMenuTile(
                    icon = Icons.Default.ReportProblem,
                    title = if (user.isBusiness) "Customer Complaints" else "Reports & Complaints",
                    subtitle = if (user.isBusiness) {
                        "Review customer reports & update status"
                    } else {
                        "Submit a complaint & track progress"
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

        ProfileSubPage.EDIT_PROFILE -> EditProfileScreen(
            authViewModel = authViewModel,
            onBack = {
                authViewModel.clearMessages()
                currentSubPage = ProfileSubPage.HUB
            },
            onAccountDeleted = onLoggedOut
        )

        ProfileSubPage.WALLET -> WalletScreen(
            onBack = { currentSubPage = ProfileSubPage.HUB }
        )

        ProfileSubPage.COMPLAINTS -> ComplaintScreen(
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