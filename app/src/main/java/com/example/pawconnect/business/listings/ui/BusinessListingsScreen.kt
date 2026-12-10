package com.example.pawconnect.business.listings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.pawconnect.business.listings.logic.BusinessListingsViewModel
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.user.adopt.data.AdopterProfile
import com.example.pawconnect.user.adopt.data.AdoptionApplication
import com.example.pawconnect.user.adopt.data.AdoptionNoteHelper
import com.example.pawconnect.user.adopt.data.NotificationPrefs
import com.example.pawconnect.user.adopt.data.Pet
import com.example.pawconnect.user.adopt.data.getEffectivePickupAddress
import com.example.pawconnect.user.adopt.logic.LifestyleCompatibilityMatcher

/**
 * Business Pet Listing & Adoption Requests Management Screen with rotation state persistence.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BusinessListingsScreen(
    modifier: Modifier = Modifier,
    viewModel: BusinessListingsViewModel = viewModel(),
    initialSubTab: Int = 0,
    onEditorOpenChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current

    val petListings by viewModel.petListings.collectAsState()
    val applications by viewModel.incomingApplications.collectAsState()
    val shelterState by viewModel.shelterState.collectAsState()
    val shelterCity by viewModel.shelterCity.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.manualRefresh(context)
    }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(initialSubTab) }
    LaunchedEffect(initialSubTab) {
        selectedTabIndex = initialSubTab
    }

    var showAddEditScreen by rememberSaveable { mutableStateOf(false) }
    var editingPetId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPetFilterId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingApplicationId by rememberSaveable { mutableStateOf<String?>(null) }

    val petToEdit = remember(editingPetId, petListings) {
        petListings.find { it.id == editingPetId }
    }

    val viewingApplication = remember(viewingApplicationId, applications) {
        applications.find { it.id == viewingApplicationId }
    }

    LaunchedEffect(showAddEditScreen) {
        onEditorOpenChange(showAddEditScreen)
    }

    BackHandler(enabled = showAddEditScreen) {
        showAddEditScreen = false
        editingPetId = null
    }

    // Application Action Confirmation states
    var applicationToApprove by remember { mutableStateOf<AdoptionApplication?>(null) }
    var applicationToReject by remember { mutableStateOf<AdoptionApplication?>(null) }
    var applicationToDelete by remember { mutableStateOf<AdoptionApplication?>(null) }
    var applicationToCancelNoShow by remember { mutableStateOf<AdoptionApplication?>(null) }
    var petToDelete by remember { mutableStateOf<Pet?>(null) }

    val businessKey = UserSession.businessId?.takeIf { it.isNotBlank() } ?: "default_business"
    var hiddenAppIds by remember(businessKey) {
        mutableStateOf(NotificationPrefs.getHiddenBusinessAppIds(context, businessKey))
    }

    val visibleApplications = remember(applications, hiddenAppIds) {
        applications.filterNot { hiddenAppIds.contains(it.id) }
    }

    val pendingAppsCount = visibleApplications.count { it.status == "Pending" }

    // Grouping Applications by Pet for Filter Chips
    val petApplicationCounts = remember(visibleApplications, petListings) {
        val countMap = visibleApplications.groupingBy { it.petId }.eachCount()
        petListings.filter { countMap.containsKey(it.id) }.map { pet ->
            pet to (countMap[pet.id] ?: 0)
        }
    }

    // Filter & Sort Applications (Highest Match Score First)
    val filteredApplications = remember(visibleApplications, selectedPetFilterId) {
        val list = if (selectedPetFilterId == null) {
            visibleApplications
        } else {
            visibleApplications.filter { it.petId == selectedPetFilterId }
        }
        list.sortedByDescending { it.matchScore }
    }

    val noteCharRegex = remember { Regex("^[a-zA-Z0-9\\s.,!?'\"()\\-/:]+$") }
    val noteWordsRegex = remember { Regex(".*[a-zA-Z]{2,}.*") }

    // Full screen Add / Edit Pet Listing mode
    if (showAddEditScreen) {
        AddEditPetScreen(
            initialPet = petToEdit,
            shelterState = shelterState,
            shelterCity = shelterCity,
            onDismiss = {
                showAddEditScreen = false
                editingPetId = null
            },
            onSave = { updatedPet, onResult ->
                viewModel.savePetFromUI(updatedPet, context) { result ->
                    onResult(result)
                    if (result.isSuccess) {
                        showAddEditScreen = false
                        editingPetId = null
                    }
                }
            }
        )
        return
    }

    val tabsHeaderComposable: @Composable () -> Unit = {
        SecondaryTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = selectedTabIndex == 0,
                onClick = { selectedTabIndex = 0 },
                text = {
                    Text(
                        text = "Pet Listings (${petListings.size})",
                        fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium
                    )
                }
            )
            Tab(
                selected = selectedTabIndex == 1,
                onClick = { selectedTabIndex = 1 },
                text = {
                    Text(
                        text = "Adoption Requests (${visibleApplications.size})",
                        fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium
                    )
                }
            )
        }
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        if (selectedTabIndex == 0) {
            // Tab 1: Pet Listings Catalogue
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    tabsHeaderComposable()
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "YOUR CATALOGUE",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )

                        Button(
                            onClick = {
                                editingPetId = null
                                showAddEditScreen = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add New", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }

                if (petListings.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No pet listings added yet. Tap '+ Add New' to create one.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    items(petListings, key = { it.id }) { pet ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            PetListingCard(
                                pet = pet,
                                onEdit = {
                                    editingPetId = pet.id
                                    showAddEditScreen = true
                                },
                                onDelete = {
                                    petToDelete = pet
                                }
                            )
                        }
                    }
                }
            }
        } else {
            // Tab 2: Adoption Requests
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    tabsHeaderComposable()
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "INCOMING APPLICATIONS",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        if (pendingAppsCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "$pendingAppsCount Pending",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                // Pet Filter Chips for Applications
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedPetFilterId == null,
                                onClick = { selectedPetFilterId = null },
                                label = { Text("All (${visibleApplications.size})") },
                                shape = RoundedCornerShape(20.dp)
                            )
                        }
                        items(petApplicationCounts, key = { it.first.id }) { (pet, count) ->
                            FilterChip(
                                selected = selectedPetFilterId == pet.id,
                                onClick = {
                                    selectedPetFilterId = if (selectedPetFilterId == pet.id) null else pet.id
                                },
                                label = { Text("${pet.name} ($count)") },
                                shape = RoundedCornerShape(20.dp)
                            )
                        }
                    }
                }

                if (filteredApplications.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No incoming adoption requests found.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    items(filteredApplications, key = { it.id }) { app ->
                        val pet = petListings.find { it.id == app.petId }

                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            AdoptionRequestCard(
                                application = app,
                                pet = pet,
                                onClick = { viewingApplicationId = app.id },
                                onApproveClick = { applicationToApprove = app },
                                onRejectClick = { applicationToReject = app },
                                onDeleteRejectedClick = { applicationToDelete = app }
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal 1: Applicant Detail Modal Sheet
    if (viewingApplication != null) {
        val app = viewingApplication
        val pet = petListings.find { it.id == app.petId }

        ApplicantDetailModalSheet(
            application = app,
            pet = pet,
            onDismiss = { viewingApplicationId = null },
            onApproveClick = {
                applicationToApprove = app
                viewingApplicationId = null
            },
            onRejectClick = {
                applicationToReject = app
                viewingApplicationId = null
            },
            onConfirmHandover = {
                viewModel.confirmHandover(app.id)
                viewingApplicationId = null
            },
            onCancelNoShowClick = {
                applicationToCancelNoShow = app
                viewingApplicationId = null
            }
        )
    }

    // Modal 2: Delete Pet Confirmation Dialog
    if (petToDelete != null) {
        AlertDialog(
            onDismissRequest = { petToDelete = null },
            title = { Text("Delete Pet Listing?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to remove ${petToDelete!!.name} from your catalogue? Active applications for this pet will be cleaned up.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deletePet(petToDelete!!.id)
                        petToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { petToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal 3: Delete Rejected Application Confirmation Dialog
    if (applicationToDelete != null) {
        val app = applicationToDelete!!
        AlertDialog(
            onDismissRequest = { applicationToDelete = null },
            title = { Text("Delete Rejected Record?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete ${app.applicantName}'s rejected application record? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        NotificationPrefs.hideBusinessAppId(context, businessKey, app.id)
                        hiddenAppIds = NotificationPrefs.getHiddenBusinessAppIds(context, businessKey)
                        viewModel.deleteApplication(app.id)
                        applicationToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete Record")
                }
            },
            dismissButton = {
                TextButton(onClick = { applicationToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal 4: Cancel Approved Application No-Show Confirmation Dialog
    if (applicationToCancelNoShow != null) {
        val app = applicationToCancelNoShow!!
        AlertDialog(
            onDismissRequest = { applicationToCancelNoShow = null },
            title = { Text("Cancel Approved Adoption?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to cancel ${app.applicantName}'s approved application? The application will be marked as Rejected and the pet will automatically be relisted as Available.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.cancelApprovedNoShow(app.id)
                        applicationToCancelNoShow = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Cancel Adoption")
                }
            },
            dismissButton = {
                TextButton(onClick = { applicationToCancelNoShow = null }) {
                    Text("Close")
                }
            }
        )
    }

    // Modal 5: Approve Application Confirmation Dialog with Pickup Deadline Presets
    if (applicationToApprove != null) {
        val app = applicationToApprove!!
        val pet = petListings.find { it.id == app.petId }
        val petName = pet?.name ?: "Rescued Pet"

        var selectedPresetHours by remember { mutableIntStateOf(48) }
        var approvalNote by remember { mutableStateOf("") }

        val presetOptions = listOf(
            "24 Hours" to 24,
            "48 Hours" to 48,
            "3 Days" to 72,
            "7 Days" to 168
        )

        val previewDeadlineMillis = remember(selectedPresetHours) {
            System.currentTimeMillis() + (selectedPresetHours * 3600_000L)
        }
        val formattedPreview = remember(previewDeadlineMillis) {
            AdoptionNoteHelper.formatDeadline(previewDeadlineMillis) ?: ""
        }

        val noteCharRegex = remember { Regex("^[a-zA-Z0-9\\s.,!?'\"()\\-/:]+$") }
        val noteWordsRegex = remember { Regex(".*[a-zA-Z]{2,}.*") }

        val isApprovalNoteValid = approvalNote.isBlank() || (
            approvalNote.trim().matches(noteCharRegex) && approvalNote.trim().matches(noteWordsRegex)
        )

        AlertDialog(
            onDismissRequest = { applicationToApprove = null },
            title = { Text("Approve Adoption & Set Pickup Deadline", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Approving ${app.applicantName}'s request for $petName. Please select a self-pickup deadline:",
                        style = MaterialTheme.typography.bodySmall
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        presetOptions.forEach { (label, hours) ->
                            FilterChip(
                                selected = selectedPresetHours == hours,
                                onClick = { selectedPresetHours = hours },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Pickup Deadline Preview:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = formattedPreview,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    OutlinedTextField(
                        value = approvalNote,
                        onValueChange = { approvalNote = it },
                        label = { Text("Optional Pickup Note / Instructions") },
                        placeholder = { Text("e.g. Please collect between 10am-5pm.") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 3,
                        isError = !isApprovalNoteValid,
                        shape = RoundedCornerShape(12.dp),
                        supportingText = {
                            if (!isApprovalNoteValid) {
                                Text("Please enter valid text (at least 2 letters, no unsupported symbols).", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.approveApplication(
                            applicationId = app.id,
                            pickupDeadlineHours = selectedPresetHours,
                            note = approvalNote
                        )
                        applicationToApprove = null
                    },
                    enabled = isApprovalNoteValid,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Approve & Set Deadline")
                }
            },
            dismissButton = {
                TextButton(onClick = { applicationToApprove = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal 6: Reject Application Confirmation Dialog with Quick-Select Reason Chips & Custom Notes Input
    if (applicationToReject != null) {
        val app = applicationToReject!!
        var selectedReasonChip by remember { mutableStateOf("Location too far for self-pickup") }
        var customReasonText by remember { mutableStateOf("") }
        val chipOptions = listOf("Location too far for self-pickup", "Insufficient daily free hours", "Living space unsuitable", "Pet already reserved")

        val combinedReason = remember(selectedReasonChip, customReasonText) {
            if (customReasonText.isNotBlank()) "$selectedReasonChip - $customReasonText" else selectedReasonChip
        }
        val noteCharRegex = remember { Regex("^[a-zA-Z0-9\\s.,!?'\"()\\-/:]+$") }
        val noteWordsRegex = remember { Regex(".*[a-zA-Z]{2,}.*") }
        val isCustomReasonValid = customReasonText.isBlank() || (
            customReasonText.trim().matches(noteCharRegex) && customReasonText.trim().matches(noteWordsRegex)
        )
        val isReasonValid = combinedReason.length >= 5 && isCustomReasonValid

        AlertDialog(
            onDismissRequest = { applicationToReject = null },
            title = { Text("Confirm Rejection & Reason", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Select a quick rejection reason and add optional details for ${app.applicantName}:",
                        style = MaterialTheme.typography.bodySmall
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chipOptions.forEach { reasonChip ->
                            FilterChip(
                                selected = selectedReasonChip == reasonChip,
                                onClick = { selectedReasonChip = reasonChip },
                                label = { Text(reasonChip, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customReasonText,
                        onValueChange = { customReasonText = it },
                        label = { Text("Additional Rejection Notes") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        isError = !isCustomReasonValid,
                        shape = RoundedCornerShape(12.dp),
                        supportingText = {
                            if (!isCustomReasonValid) {
                                Text("Please enter valid text (at least 2 letters, no unsupported symbols).", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rejectApplication(app.id, combinedReason)
                        applicationToReject = null
                    },
                    enabled = isReasonValid,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reject Application")
                }
            },
            dismissButton = {
                TextButton(onClick = { applicationToReject = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Pet Listing Catalogue Card displaying Area and Pickup Address cleanly
 */
@Composable
private fun PetListingCard(
    pet: Pet,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val effectivePickup = remember(pet) { pet.getEffectivePickupAddress(context) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (pet.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = pet.imageUrl,
                            contentDescription = pet.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Pets,
                            contentDescription = pet.name,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pet.name,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val isAvailable = pet.status.equals("Available", ignoreCase = true) || pet.status.contains("Ready", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isAvailable) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = pet.status,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isAvailable) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "${pet.breed} • ${pet.age} yrs • ${pet.gender}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Area: ${pet.location}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "Pickup: $effectivePickup",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = "Space: ${pet.idealSpace}",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(
                        text = "Activity: ${pet.activityLevel}",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            if (pet.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = pet.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }

                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete")
                }
            }
        }
    }
}

/**
 * Adoption Request Card (Clickable to open ApplicantDetailModalSheet) with 52.dp Pet Thumbnail
 */
@Composable
private fun AdoptionRequestCard(
    application: AdoptionApplication,
    pet: Pet?,
    onClick: () -> Unit,
    onApproveClick: () -> Unit,
    onRejectClick: () -> Unit,
    onDeleteRejectedClick: (() -> Unit)? = null
) {
    val petName = pet?.name ?: "Rescued Pet"
    val applicantMsg = AdoptionNoteHelper.extractApplicantMessage(application.notes)
    val deadlineMillis = AdoptionNoteHelper.extractPickupDeadlineMillis(application.notes)
    val isApproved = application.status == "Approved"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 52.dp rounded pet thumbnail
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (pet?.imageUrl?.isNotBlank() == true) {
                        AsyncImage(
                            model = pet.imageUrl,
                            contentDescription = petName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Pets,
                            contentDescription = petName,
                            modifier = Modifier.size(26.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Application for $petName",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Applicant: ${application.applicantName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${application.matchScore}% Match",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "• Contact: ${application.contactNo}\n• Housing: ${application.housingType}\n• Free Hours: ${application.dailyFreeHours} hrs/day\n• Experience: ${if (application.hasExperience) "Yes" else "First-time owner"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (applicantMsg.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Applicant Note: \"$applicantMsg\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isApproved && deadlineMillis != null) {
                Spacer(modifier = Modifier.height(6.dp))
                val formattedDL = AdoptionNoteHelper.formatDeadline(deadlineMillis)
                Text(
                    text = "Pickup Deadline: $formattedDL",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val (statusBg, statusFg) = when (application.status) {
                "Approved" -> Color(0xFFD4EDDA) to Color(0xFF155724)
                "Rejected" -> Color(0xFFF8D7DA) to Color(0xFF721C24)
                else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusBg
                ) {
                    Text(
                        text = "Status: ${application.status}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusFg
                    )
                }

                if (application.status == "Rejected" && onDeleteRejectedClick != null) {
                    IconButton(
                        onClick = onDeleteRejectedClick,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete Rejected Record",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (application.status == "Pending") {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRejectClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Reject", maxLines = 1)
                    }

                    Button(
                        onClick = onApproveClick,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Approve", maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Enriched Applicant Detail Modal Sheet displaying Pet Photo + Zoom, Handover/No-Show Controls & skipPartiallyExpanded = true
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApplicantDetailModalSheet(
    application: AdoptionApplication,
    pet: Pet?,
    onDismiss: () -> Unit,
    onApproveClick: () -> Unit,
    onRejectClick: () -> Unit,
    onConfirmHandover: () -> Unit,
    onCancelNoShowClick: () -> Unit
) {
    val context = LocalContext.current
    var showFullImagePreview by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val petName = pet?.name ?: "Rescued Pet"
    val effectivePickup = remember(pet) { pet?.getEffectivePickupAddress(context) ?: "the shelter" }

    val adopterProfile = remember(application) {
        AdopterProfile(
            housingType = application.housingType,
            dailyFreeHours = application.dailyFreeHours,
            hasExperience = application.hasExperience
        )
    }

    val applicantMsg = AdoptionNoteHelper.extractApplicantMessage(application.notes)
    val shelterNote = AdoptionNoteHelper.extractShelterNote(application.notes)
    val deadlineMillis = AdoptionNoteHelper.extractPickupDeadlineMillis(application.notes)
    val isHandoverCompleted = AdoptionNoteHelper.extractIsHandoverCompleted(application.notes)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Row with Title, Match Score & Top-Right Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = application.applicantName,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Applicant for $petName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${application.matchScore}% Match",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Sheet",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Full Uncropped Pet Photo Container
            if (pet != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
                        .clickable(enabled = pet.imageUrl.isNotBlank()) { showFullImagePreview = true },
                    contentAlignment = Alignment.Center
                ) {
                    if (pet.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = pet.imageUrl,
                            contentDescription = pet.name,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            contentScale = ContentScale.Fit
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomIn,
                                contentDescription = "Zoom image",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Default.Pets,
                            contentDescription = pet.name,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            if (pet != null) {
                Text(
                    text = "Lifestyle Compatibility Breakdown",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                val spaceFit = LifestyleCompatibilityMatcher.calculateSpaceFit(adopterProfile, pet)
                val timeFit = LifestyleCompatibilityMatcher.calculateTimeFit(adopterProfile, pet)
                val expFit = LifestyleCompatibilityMatcher.calculateExperienceFit(adopterProfile)

                FitBreakdownRow(label = "Space Fit (${pet.idealSpace} vs ${application.housingType})", score = spaceFit)
                FitBreakdownRow(label = "Time Fit (${pet.activityLevel} Activity vs ${application.dailyFreeHours}h free)", score = timeFit)
                FitBreakdownRow(label = "Experience Fit (${if (application.hasExperience) "Experienced" else "First-time owner"})", score = expFit)
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Applicant Cloud Profile Details:", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Text(text = "• Contact Number: ${application.contactNo}", style = MaterialTheme.typography.bodyMedium)
                    if (application.applicantEmail.isNotBlank()) {
                        Text(text = "• Email: ${application.applicantEmail}", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (application.applicantAddress.isNotBlank()) {
                        Text(text = "• Address: ${application.applicantAddress}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(text = "• Housing Type: ${application.housingType}", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Daily Free Hours: ${application.dailyFreeHours} hours/day", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Prior Experience: ${if (application.hasExperience) "Yes" else "First-time pet owner"}", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Designated Pickup: $effectivePickup", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.primary)

                    if (application.status == "Approved" && deadlineMillis != null) {
                        val formattedDL = AdoptionNoteHelper.formatDeadline(deadlineMillis)
                        Text(
                            text = "• Pickup Deadline: $formattedDL",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (applicantMsg.isNotBlank()) {
                Column {
                    Text(text = "Applicant Message / Adoption Reason:", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "\"$applicantMsg\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!shelterNote.isNullOrBlank()) {
                Column {
                    Text(text = "Shelter Decision Note:", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = shelterNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Handover & No-Show Controls for Approved applications
            if (application.status == "Approved") {
                if (isHandoverCompleted) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFD4EDDA),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF155724),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Handover Completed • Pet Picked Up",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF155724)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onCancelNoShowClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text(
                                text = "Cancel Adoption",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        Button(
                            onClick = onConfirmHandover,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text(
                                text = "Confirm Pickup",
                                maxLines = 1,
                                softWrap = false,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            } else if (application.status == "Pending") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onRejectClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Reject", maxLines = 1)
                    }

                    Button(
                        onClick = onApproveClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Approve", maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // Full-screen image preview dialog for Pet in Applicant Detail Sheet
    if (showFullImagePreview && pet?.imageUrl?.isNotBlank() == true) {
        Dialog(onDismissRequest = { showFullImagePreview = false }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    IconButton(onClick = { showFullImagePreview = false }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Preview"
                        )
                    }
                    AsyncImage(
                        model = pet.imageUrl,
                        contentDescription = pet.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 450.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}

@Composable
private fun FitBreakdownRow(label: String, score: Int) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = "$score%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { score / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}
