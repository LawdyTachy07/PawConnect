package com.example.pawconnect.business.listings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.business.PetProduct.logic.PetProductBusinessViewModel
import com.example.pawconnect.business.PetProduct.ui.PetProductBusinessRoute
import com.example.pawconnect.business.listings.logic.BusinessListingsViewModel
import com.example.pawconnect.ui.components.CollapsingHeaderLayout
import com.example.pawconnect.ui.theme.PawConnectColors
import com.example.pawconnect.user.adopt.data.AdoptionApplication
import com.example.pawconnect.user.adopt.data.Pet

/**
 * The three listing types a Business can manage.
 * PETS     -> Module 3 (Member 2) Pet Listing Management
 * PRODUCTS -> Module 5 (Member 3) Product Listing Management
 * SERVICES -> Module 7 (Member 4) Service Listing Management
 */
enum class ListingSection(val label: String) {
    PETS("Pets"),
    PRODUCTS("Products"),
    SERVICES("Services")
}

/**
 * Business "Listings" tab.
 * Shows a header, a section-aware notification bell and a segmented selector
 * (Pets / Products / Services). Each option opens that member's own screen.
 */
@Composable
fun BusinessListingsHubScreen(
    modifier: Modifier = Modifier,
    businessListingsViewModel: BusinessListingsViewModel = viewModel(),
    productViewModel: PetProductBusinessViewModel = viewModel(),
    onViewOrderClick: () -> Unit = {},
    /** Called with true when an Add / Edit form opens, false when it closes. */
    onEditorOpenChange: (Boolean) -> Unit = {}
) {
    var selectedSection by rememberSaveable { mutableStateOf(ListingSection.PETS) }
    var showLowStockAlerts by remember { mutableStateOf(false) }
    var showAdoptionAlerts by remember { mutableStateOf(false) }
    var petsSubTab by rememberSaveable { mutableIntStateOf(0) }

    // Is an Add / Edit form open in the Pets or Products section?
    var editorOpen by remember { mutableStateOf(false) }
    val reportEditorOpen = { isOpen: Boolean ->
        editorOpen = isOpen
        onEditorOpenChange(isOpen)
    }

    // Make sure the app bars come back if this screen is closed while a form is open
    DisposableEffect(Unit) {
        onDispose { onEditorOpenChange(false) }
    }

    // Low-Stock Notification state (Member 3)
    val productState by productViewModel.uiState.collectAsState()
    val lowStockProducts = productState.lowStockProducts

    // Adoption Applications state (Member 2)
    val petApplications by businessListingsViewModel.incomingApplications.collectAsState()
    val petListings by businessListingsViewModel.petListings.collectAsState()
    val pendingApplications = remember(petApplications) {
        petApplications.filter { it.status == "Pending" }
    }

    // Section-aware alert count for notification bell
    val alertCount = if (selectedSection == ListingSection.PETS) {
        pendingApplications.size
    } else {
        lowStockProducts.size
    }

    CollapsingHeaderLayout(
        modifier = modifier
            .fillMaxSize()
            .background(PawConnectColors.Background),
        header = {
            if (!editorOpen) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // ---------------- Header ----------------
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Listings",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PawConnectColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Manage everything in one simple place.",
                                fontSize = 12.sp,
                                color = PawConnectColors.TextSecondary
                            )
                        }

                        LowStockBell(
                            alertCount = alertCount,
                            onClick = {
                                if (selectedSection == ListingSection.PETS) {
                                    showAdoptionAlerts = true
                                } else {
                                    showLowStockAlerts = true
                                }
                            }
                        )
                    }

                    // ---------------- Pets / Products / Services ----------------
                    ListingSectionSelector(
                        selected = selectedSection,
                        onSelected = { selectedSection = it },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    ) {
        // ---------------- Selected module screen ----------------
        when (selectedSection) {
            ListingSection.PETS -> BusinessListingsScreen(
                viewModel = businessListingsViewModel,
                initialSubTab = petsSubTab,
                onEditorOpenChange = reportEditorOpen
            )

            ListingSection.PRODUCTS -> PetProductBusinessRoute(
                viewModel = productViewModel,
                onViewOrderClick = onViewOrderClick,
                onEditorOpenChange = reportEditorOpen
            )

            ListingSection.SERVICES -> com.example.pawconnect.business.service.ui.PetServiceBusinessRoute(
                onEditorOpenChange = reportEditorOpen
            )
        }
    }

    // Dialog for Teammate Product Low-Stock Alerts
    if (showLowStockAlerts) {
        LowStockAlertsDialog(
            lowStockProducts = lowStockProducts,
            onDismiss = { showLowStockAlerts = false },
            onViewProducts = {
                showLowStockAlerts = false
                selectedSection = ListingSection.PRODUCTS
            }
        )
    }

    // Dialog for Member 2 Adoption Requests Alerts
    if (showAdoptionAlerts) {
        AdoptionAlertsDialog(
            pendingApplications = pendingApplications,
            petListings = petListings,
            onDismiss = { showAdoptionAlerts = false },
            onReviewRequests = {
                showAdoptionAlerts = false
                petsSubTab = 1
            }
        )
    }
}

@Composable
private fun ListingSectionSelector(
    selected: ListingSection,
    onSelected: (ListingSection) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFE6ECF0))
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ListingSection.values().forEach { section ->
            val isSelected = section == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .then(
                        if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(12.dp))
                        else Modifier
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) PawConnectColors.White else Color.Transparent)
                    .selectable(
                        selected = isSelected,
                        onClick = { onSelected(section) },
                        role = Role.Tab
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = section.label,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) PawConnectColors.TextPrimary else PawConnectColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun LowStockBell(
    alertCount: Int,
    onClick: () -> Unit
) {
    BadgedBox(
        badge = {
            if (alertCount > 0) {
                Badge(
                    containerColor = PawConnectColors.Coral,
                    contentColor = PawConnectColors.White
                ) {
                    Text(text = if (alertCount > 9) "9+" else alertCount.toString())
                }
            }
        }
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = PawConnectColors.White,
            shadowElevation = 2.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsNone,
                    contentDescription = if (alertCount > 0) "$alertCount alerts" else "No notifications",
                    tint = PawConnectColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun LowStockAlertsDialog(
    lowStockProducts: List<BusinessProduct>,
    onDismiss: () -> Unit,
    onViewProducts: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = PawConnectColors.Warning
            )
        },
        title = { Text("Low-Stock Alerts", fontWeight = FontWeight.Bold) },
        text = {
            if (lowStockProducts.isEmpty()) {
                Text("All products are above their minimum stock level. No action needed.")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(lowStockProducts, key = { it.id }) { product ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (product.stockQuantity <= 0) PawConnectColors.ErrorBackground
                            else PawConnectColors.WarningBackground
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Text(product.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (product.stockQuantity <= 0) {
                                        "Sold out · minimum level ${product.minStockLevel}"
                                    } else {
                                        "Only ${product.stockQuantity} left · minimum level ${product.minStockLevel}"
                                    },
                                    fontSize = 12.sp,
                                    color = if (product.stockQuantity <= 0) PawConnectColors.Error
                                    else PawConnectColors.Warning
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (lowStockProducts.isNotEmpty()) {
                TextButton(onClick = onViewProducts) { Text("Restock now") }
            } else {
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = {
            if (lowStockProducts.isNotEmpty()) {
                TextButton(onClick = onDismiss) { Text("Later") }
            }
        }
    )
}

@Composable
private fun AdoptionAlertsDialog(
    pendingApplications: List<AdoptionApplication>,
    petListings: List<Pet>,
    onDismiss: () -> Unit,
    onReviewRequests: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Pets,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Adoption Request Alerts", fontWeight = FontWeight.Bold) },
        text = {
            if (pendingApplications.isEmpty()) {
                Text("No pending adoption requests at this time.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(pendingApplications, key = { it.id }) { app ->
                        val petName = petListings.find { it.id == app.petId }?.name ?: "Rescued Pet"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "${app.applicantName} applied for $petName (${app.matchScore}% Match)",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Contact: ${app.contactNo} • Housing: ${app.housingType}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (pendingApplications.isNotEmpty()) {
                TextButton(onClick = onReviewRequests) {
                    Text("Review Requests", fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("OK")
                }
            }
        },
        dismissButton = {
            if (pendingApplications.isNotEmpty()) {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}
