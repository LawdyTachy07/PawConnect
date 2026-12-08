package com.example.pawconnect.user.adopt.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.pawconnect.ui.components.CollapsingHeaderLayout
import com.example.pawconnect.user.adopt.data.AdopterProfile
import com.example.pawconnect.user.adopt.data.AdoptionApplication
import com.example.pawconnect.user.adopt.data.AdoptionNoteHelper
import com.example.pawconnect.user.adopt.data.NotificationPrefs
import com.example.pawconnect.user.adopt.data.Pet
import com.example.pawconnect.user.adopt.data.getEffectivePickupAddress
import com.example.pawconnect.user.adopt.logic.LifestyleCompatibilityMatcher
import com.example.pawconnect.user.adopt.logic.UserAdoptViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Modern Figma-inspired User Adoption Screen.
 * Connected to UserAdoptViewModel with Material Design 3 styling, silent background polling sync and rotation state persistence.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserAdoptScreen(
    modifier: Modifier = Modifier,
    currentUserName: String = "User",
    viewModel: UserAdoptViewModel = viewModel()
) {
    val context = LocalContext.current

    // Collect ViewModel StateFlows
    val adopterProfile by viewModel.adopterProfile.collectAsState()
    val applications by viewModel.applications.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val favoritePetIds by viewModel.favoritePetIds.collectAsState()
    val readNotificationAppIds by viewModel.readNotificationAppIds.collectAsState()
    val pets by viewModel.pets.collectAsState()
    val allReferencedPets by viewModel.allReferencedPets.collectAsState()

    // Silent background polling every 5 seconds without showing loading spinners
    LaunchedEffect(Unit) {
        viewModel.manualRefresh(context)
        while (isActive) {
            delay(5000L)
            viewModel.silentRefresh(context)
        }
    }

    // Filter cleared notifications for the bell sheet
    var clearedNotifIds by remember { mutableStateOf(NotificationPrefs.getClearedNotificationIds(context)) }

    // Unread status notifications (Approved / Rejected applications not yet marked as read & not cleared)
    val unreadNotifications = remember(applications, readNotificationAppIds, clearedNotifIds) {
        applications.filter {
            (it.status == "Approved" || it.status == "Rejected") &&
                    !readNotificationAppIds.contains(it.id) &&
                    !clearedNotifIds.contains(it.id)
        }
    }

    // Floating heads-up banner decision tracking using SharedPreferences persistent seen keys
    var activeBannerApp by remember { mutableStateOf<AdoptionApplication?>(null) }

    LaunchedEffect(applications) {
        val seenKeys = NotificationPrefs.getSeenBannerKeys(context)
        val newlyDecided = applications.firstOrNull { app ->
            (app.status == "Approved" || app.status == "Rejected") &&
                    !seenKeys.contains("${app.id}_${app.status}")
        }
        if (newlyDecided != null) {
            activeBannerApp = newlyDecided
        }
    }

    // Auto-dismiss floating banner after 4500ms
    LaunchedEffect(activeBannerApp) {
        if (activeBannerApp != null) {
            delay(4500L)
            val bannerKey = "${activeBannerApp!!.id}_${activeBannerApp!!.status}"
            NotificationPrefs.markBannerSeen(context, bannerKey)
            activeBannerApp = null
        }
    }

    // Get filtered and calculated match scores for pets dynamically
    val filteredPetsWithScores = remember(pets, searchQuery, selectedFilter, favoritePetIds, adopterProfile) {
        viewModel.getFilteredAndSortedPets()
    }

    // UI state with rotation persistence
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showQuizModal by rememberSaveable { mutableStateOf(false) }
    var showNotificationDialog by rememberSaveable { mutableStateOf(false) }
    var submitSuccessPetName by rememberSaveable { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var selectedPetIdForDetail by rememberSaveable { mutableStateOf<String?>(null) }
    var petIdForApplication by rememberSaveable { mutableStateOf<String?>(null) }
    var editingApplicationId by rememberSaveable { mutableStateOf<String?>(null) }
    var applicationToWithdrawId by rememberSaveable { mutableStateOf<String?>(null) }
    var applicationToDeleteHistory by remember { mutableStateOf<AdoptionApplication?>(null) }
    var viewingApplicationDetailId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedPetForDetail = remember(selectedPetIdForDetail, pets, adopterProfile) {
        val p = pets.find { it.id == selectedPetIdForDetail }
        if (p != null) {
            val score = LifestyleCompatibilityMatcher.calculateMatchScore(adopterProfile, p)
            p to score
        } else null
    }

    val petForApplication = remember(petIdForApplication, pets) {
        pets.find { it.id == petIdForApplication }
    }

    val editingApplication = remember(editingApplicationId, applications) {
        applications.find { it.id == editingApplicationId }
    }

    val applicationToWithdraw = remember(applicationToWithdrawId, applications) {
        applications.find { it.id == applicationToWithdrawId }
    }

    val viewingApplicationDetail = remember(viewingApplicationDetailId, applications) {
        applications.find { it.id == viewingApplicationDetailId }
    }

    val filterOptions = listOf("All pets", "Dogs", "Cats", "Others", "Saved ♥", "Best Match")

    Scaffold(
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Sleek Top-Down Floating Heads-Up Banner Notification Card
            AnimatedVisibility(
                visible = activeBannerApp != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(10f)
            ) {
                if (activeBannerApp != null) {
                    val app = activeBannerApp!!
                    val pet = allReferencedPets.find { it.id == app.petId }
                    val petName = pet?.name ?: "Rescued Pet"
                    val isApproved = app.status == "Approved"

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                            .clickable {
                                NotificationPrefs.markBannerSeen(context, "${app.id}_${app.status}")
                                activeBannerApp = null
                                selectedTabIndex = 1
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Pets,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "PawConnect",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = " • Just now",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isApproved) "Adoption Approved! 🎉" else "Application Status Update",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Your adoption request for $petName has been ${app.status.lowercase()}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    NotificationPrefs.markBannerSeen(context, "${app.id}_${app.status}")
                                    activeBannerApp = null
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            CollapsingHeaderLayout(
                modifier = Modifier.fillMaxSize(),
                header = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        // Top Header Section with Badged Notification Bell
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Find your forever friend",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Every paw deserves a loving home.",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }

                            IconButton(onClick = { showNotificationDialog = true }) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifications.isNotEmpty()) {
                                            Badge {
                                                Text("${unreadNotifications.size}")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = "Adoption Notifications",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Two clean tabs: Adoptable Pets & My Applications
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
                                        text = "Adoptable Pets",
                                        fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            )
                            Tab(
                                selected = selectedTabIndex == 1,
                                onClick = { selectedTabIndex = 1 },
                                text = {
                                    Text(
                                        text = "My Applications (${applications.size})",
                                        fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            )
                        }
                    }
                }
            ) {
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (selectedTabIndex == 0) {
                        // Tab 1: Adoptable Pets
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            // Search Bar & Filter Chips
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { viewModel.setSearchQuery(it) },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = { Text("Search by breed, name, shelter...") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = "Search",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(24.dp),
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        )
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Filter Chips Row
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(filterOptions) { filter ->
                                            FilterChip(
                                                selected = selectedFilter == filter,
                                                onClick = { viewModel.setSelectedFilter(filter) },
                                                label = { Text(filter) },
                                                leadingIcon = if (selectedFilter == filter) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                } else null,
                                                shape = RoundedCornerShape(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Compatibility Banner Card
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(14.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Find your perfect match",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "Answer 3 quick questions to discover pets that fit your lifestyle.",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                )
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Button(
                                                onClick = { showQuizModal = true },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary
                                                ),
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Tune,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (adopterProfile.hasCompletedQuiz) "Update quiz profile" else "Start matching",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Section Title: Best Matches / Waiting for you
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (selectedFilter == "Best Match") "BEST MATCHES FOR YOU" else "Waiting for a Home",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                    Text(
                                        text = "${filteredPetsWithScores.size} rescued pets",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // 2-Column Pet Grid
                            if (filteredPetsWithScores.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(40.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No adoptable pets found matching your criteria.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                val pairs = filteredPetsWithScores.chunked(2)
                                items(pairs) { pair ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        for ((pet, score) in pair) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                PetGridCard(
                                                    pet = pet,
                                                    matchScore = score,
                                                    isFavorite = favoritePetIds.contains(pet.id),
                                                    onFavoriteToggle = { viewModel.toggleFavorite(pet.id, context) },
                                                    onClick = { selectedPetIdForDetail = pet.id }
                                                )
                                            }
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Tab 2: My Applications
                        MyApplicationsTab(
                            applications = applications,
                            pets = allReferencedPets,
                            adopterProfile = adopterProfile,
                            onCardClick = { app ->
                                viewingApplicationDetailId = app.id
                            },
                            onEdit = { app ->
                                editingApplicationId = app.id
                                petIdForApplication = app.petId
                            },
                            onWithdraw = { app ->
                                applicationToWithdrawId = app.id
                            },
                            onDeleteHistory = { app ->
                                applicationToDeleteHistory = app
                            }
                        )
                    }
                }
            }
        }
    }

    // Modal 1: Lifestyle Quiz Dialog
    if (showQuizModal) {
        LifestyleQuizModal(
            currentProfile = adopterProfile,
            onDismiss = { showQuizModal = false },
            onSave = { housing, hours, exp ->
                viewModel.updateAdopterProfile(housing, hours, exp)
                showQuizModal = false
            }
        )
    }

    // Modal 2: Pet Detail Sheet with skipPartiallyExpanded = true to avoid scroll jitter
    if (selectedPetForDetail != null) {
        val (pet, score) = selectedPetForDetail
        val activeApp = applications.find { it.petId == pet.id && (it.status == "Pending" || it.status == "Approved") }

        PetDetailModalSheet(
            pet = pet,
            matchScore = score,
            adopterProfile = adopterProfile,
            activeApplicationStatus = activeApp?.status,
            onDismiss = { selectedPetIdForDetail = null },
            onInquireAdopt = {
                petIdForApplication = pet.id
                editingApplicationId = null
                selectedPetIdForDetail = null
            }
        )
    }

    // Modal 3: Adoption Application Form Dialog
    if (petForApplication != null) {
        val pet = petForApplication
        val score = LifestyleCompatibilityMatcher.calculateMatchScore(adopterProfile, pet)
        AdoptionApplicationFormDialog(
            currentUserName = currentUserName,
            pet = pet,
            matchScore = score,
            existingApplication = editingApplication,
            onDismiss = {
                petIdForApplication = null
                editingApplicationId = null
            },
            onSubmit = { appName, contactNo, notes ->
                if (editingApplication != null) {
                    viewModel.updateApplication(editingApplication.id, appName, contactNo, notes) { res ->
                        if (res.isSuccess) {
                            petIdForApplication = null
                            editingApplicationId = null
                        } else {
                            errorMessage = res.exceptionOrNull()?.message ?: "Failed to update application."
                        }
                    }
                } else {
                    viewModel.submitApplication(pet.id, appName, contactNo, notes) { res ->
                        if (res.isSuccess) {
                            petIdForApplication = null
                            editingApplicationId = null
                            submitSuccessPetName = pet.name
                        } else {
                            errorMessage = res.exceptionOrNull()?.message ?: "Failed to submit application."
                        }
                    }
                }
            }
        )
    }

    // Modal 4: Application Detail Modal Sheet with Pet Photo + Zoom & skipPartiallyExpanded = true
    if (viewingApplicationDetail != null) {
        val app = viewingApplicationDetail
        val pet = allReferencedPets.find { it.id == app.petId }

        ApplicationDetailModalSheet(
            application = app,
            pet = pet,
            onDismiss = { viewingApplicationDetailId = null }
        )
    }

    // Modal 5: Withdraw Application Confirmation Dialog (Pending)
    if (applicationToWithdraw != null) {
        val app = applicationToWithdraw
        AlertDialog(
            onDismissRequest = { applicationToWithdrawId = null },
            title = { Text("Withdraw Application?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to withdraw your adoption application for this pet? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.withdrawApplication(app.id) { res ->
                            applicationToWithdrawId = null
                            if (res.isFailure) {
                                errorMessage = res.exceptionOrNull()?.message ?: "Failed to withdraw application."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Withdraw")
                }
            },
            dismissButton = {
                TextButton(onClick = { applicationToWithdrawId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal 6: Remove Application History Confirmation Dialog (Closed/Approved/Rejected)
    if (applicationToDeleteHistory != null) {
        val app = applicationToDeleteHistory!!
        val pet = allReferencedPets.find { it.id == app.petId }
        val petName = pet?.name ?: "Rescued Pet"

        AlertDialog(
            onDismissRequest = { applicationToDeleteHistory = null },
            title = { Text("Remove Application History?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove this closed application record for $petName from your history?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.hideApplicationHistory(app.id, context)
                        viewModel.withdrawApplication(app.id) { res ->
                            applicationToDeleteHistory = null
                            if (res.isFailure) {
                                errorMessage = res.exceptionOrNull()?.message ?: "Failed to remove application history."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove History")
                }
            },
            dismissButton = {
                TextButton(onClick = { applicationToDeleteHistory = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal 7: Application Submission Confirmation Dialog (Stays on Adoptable Pets tab)
    if (submitSuccessPetName != null) {
        AlertDialog(
            onDismissRequest = { submitSuccessPetName = null },
            title = { Text("Application Submitted!", fontWeight = FontWeight.Bold) },
            text = {
                Text("Your adoption request for ${submitSuccessPetName!!} has been submitted to the shelter. You can track its status in My Applications.")
            },
            confirmButton = {
                Button(onClick = { submitSuccessPetName = null }) {
                    Text("OK")
                }
            }
        )
    }

    // Modal 8: Error Dialog
    if (errorMessage != null) {
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text("Operation Failed", fontWeight = FontWeight.Bold) },
            text = { Text(errorMessage!!) },
            confirmButton = {
                Button(onClick = { errorMessage = null }) {
                    Text("OK")
                }
            }
        )
    }

    // Modal 9: Adoption Application Status Notifications Dialog (FIFO 15 Cap & SharedPreferences Clearing)
    if (showNotificationDialog) {
        val activeNotifs = applications
            .filter { (it.status == "Approved" || it.status == "Rejected") && !clearedNotifIds.contains(it.id) }
            .take(15)

        AlertDialog(
            onDismissRequest = { showNotificationDialog = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Notification Center", fontWeight = FontWeight.Bold)
                    if (activeNotifs.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                NotificationPrefs.clearAllNotifications(context, activeNotifs.map { it.id })
                                clearedNotifIds = NotificationPrefs.getClearedNotificationIds(context)
                                viewModel.markNotificationsAsRead(context)
                            }
                        ) {
                            Icon(
                                Icons.Default.DeleteSweep,
                                contentDescription = "Clear all notifications",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            },
            text = {
                if (activeNotifs.isEmpty()) {
                    Text("No application status updates at this time.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        activeNotifs.forEach { app ->
                            val pet = allReferencedPets.find { it.id == app.petId }
                            val petName = pet?.name ?: "Rescued Pet"
                            val isApproved = app.status == "Approved"

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isApproved) Color(0xFFD4EDDA) else Color(0xFFF8D7DA),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.markNotificationsAsRead(context)
                                        showNotificationDialog = false
                                        selectedTabIndex = 1
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isApproved) "✓ Approved: $petName" else "✗ Declined: $petName",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isApproved) Color(0xFF155724) else Color(0xFF721C24)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Tap to view in My Applications",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isApproved) Color(0xFF155724).copy(alpha = 0.8f) else Color(0xFF721C24).copy(alpha = 0.8f)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            NotificationPrefs.markNotificationCleared(context, app.id)
                                            clearedNotifIds = NotificationPrefs.getClearedNotificationIds(context)
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear",
                                            tint = if (isApproved) Color(0xFF155724) else Color(0xFF721C24),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.markNotificationsAsRead(context)
                        showNotificationDialog = false
                    }
                ) {
                    Text("Close")
                }
            }
        )
    }
}

/**
 * Clean 2-Column Pet Grid Card Component rendering Coil AsyncImage when pet.imageUrl is non-empty
 */
@Composable
private fun PetGridCard(
    pet: Pet,
    matchScore: Int,
    isFavorite: Boolean,
    onFavoriteToggle: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(115.dp)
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
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (matchScore >= 80) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                ) {
                    Text(
                        text = "$matchScore% match",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }

                IconButton(
                    onClick = onFavoriteToggle,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = pet.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = pet.breed,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${pet.age} yrs • ${pet.gender}",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Pet Detail Modal Sheet Composable with Full Uncropped Pet Photo, Tap-to-Zoom & Full Shelter Address
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PetDetailModalSheet(
    pet: Pet,
    matchScore: Int,
    adopterProfile: AdopterProfile,
    activeApplicationStatus: String?,
    onDismiss: () -> Unit,
    onInquireAdopt: () -> Unit
) {
    val context = LocalContext.current
    var showFullImagePreview by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val effectivePickup = remember(pet) { pet.getEffectivePickupAddress(context) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row with Top-Right Close Icon to dismiss cleanly
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = pet.name,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Sheet",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Full Uncropped Pet Photo container with tap-to-zoom
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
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

            // Breed, Shelter Address & Match Score Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${pet.breed} • ${pet.age} yrs • ${pet.gender}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val areaStr = pet.petArea?.takeIf { it.isNotBlank() } ?: pet.location
                    val shelterStr = if (pet.shelterName.isNotBlank()) pet.shelterName else "PawConnect Shelter"
                    Text(
                        text = if (areaStr.isNotBlank()) "$shelterStr • Area: $areaStr" else shelterStr,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.DirectionsWalk,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Self-Pickup Location: $effectivePickup",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = "$matchScore% Match",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Bio / Description
            if (pet.description.isNotBlank()) {
                Text(
                    text = pet.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Dynamic Medical Checkmarks
            Text(
                text = "Medical Status",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            val medicalTags = remember(pet.healthStatus) {
                listOf("Vaccinated", "Neutered", "Microchipped").filter {
                    pet.healthStatus.contains(it, ignoreCase = true)
                }
            }

            if (medicalTags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    medicalTags.forEach { medical ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = medical,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "No medical records listed yet",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Detailed Lifestyle Compatibility Breakdown
            Text(
                text = "Lifestyle Compatibility Breakdown",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            val spaceFit = LifestyleCompatibilityMatcher.calculateSpaceFit(adopterProfile, pet)
            val timeFit = LifestyleCompatibilityMatcher.calculateTimeFit(adopterProfile, pet)
            val expFit = LifestyleCompatibilityMatcher.calculateExperienceFit(adopterProfile)

            FitBreakdownRow(label = "Space Fit (${pet.idealSpace})", score = spaceFit)
            FitBreakdownRow(label = "Time Fit (${pet.activityLevel} Activity)", score = timeFit)
            FitBreakdownRow(label = "Experience Fit", score = expFit)

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Button or Pending/Approved Application Warning to prevent duplicate applications
            if (activeApplicationStatus != null) {
                val buttonText = if (activeApplicationStatus == "Approved") "Already Approved" else "Application Pending"
                Button(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(
                        imageVector = if (activeApplicationStatus == "Approved") Icons.Default.CheckCircle else Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = buttonText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            } else {
                Button(
                    onClick = onInquireAdopt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(imageVector = Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Inquire to Adopt ${pet.name}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // Full-screen image preview dialog
    if (showFullImagePreview && pet.imageUrl.isNotBlank()) {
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

/**
 * Lifestyle Quiz Dialog with High-Contrast Filter Chips and Animated Calculation Loading State
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LifestyleQuizModal(
    currentProfile: AdopterProfile,
    onDismiss: () -> Unit,
    onSave: (housing: String, freeHours: Int, hasExp: Boolean) -> Unit
) {
    var housingType by remember { mutableStateOf(currentProfile.housingType) }
    var dailyFreeHours by remember { mutableIntStateOf(currentProfile.dailyFreeHours) }
    var hasExperience by remember { mutableStateOf(currentProfile.hasExperience) }
    var isCalculatingMatches by remember { mutableStateOf(false) }

    val highContrastChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    // Animated calculation delay (800ms) before saving
    if (isCalculatingMatches) {
        LaunchedEffect(Unit) {
            delay(800L)
            onSave(housingType, dailyFreeHours, hasExperience)
        }

        Dialog(onDismissRequest = {}) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Calculating lifestyle compatibility scores...",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lifestyle Matching Quiz", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Answer 3 quick questions to calculate live compatibility scores for all adoptable pets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Q1: Housing Type
                Column {
                    Text("1. What is your living space?", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Apartment", "House with Yard").forEach { option ->
                            FilterChip(
                                selected = housingType == option,
                                onClick = { housingType = option },
                                label = { Text(option) },
                                colors = highContrastChipColors,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                // Q2: Daily Free Hours
                Column {
                    Text("2. Daily free hours for pet care: $dailyFreeHours hrs", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Slider(
                        value = dailyFreeHours.toFloat(),
                        onValueChange = { dailyFreeHours = it.toInt() },
                        valueRange = 1f..10f,
                        steps = 8
                    )
                }

                // Q3: Experience
                Column {
                    Text("3. Prior pet ownership experience?", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !hasExperience,
                            onClick = { hasExperience = false },
                            label = { Text("First-time Owner") },
                            colors = highContrastChipColors,
                            shape = RoundedCornerShape(12.dp)
                        )
                        FilterChip(
                            selected = hasExperience,
                            onClick = { hasExperience = true },
                            label = { Text("Experienced") },
                            colors = highContrastChipColors,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { isCalculatingMatches = true }) {
                Text("Update Matches Live")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Adoption Application Form Dialog (Create / Update) with Strict Input Validation & Dash-Free Single Format
 */
@Composable
private fun AdoptionApplicationFormDialog(
    currentUserName: String,
    pet: Pet,
    matchScore: Int,
    existingApplication: AdoptionApplication?,
    onDismiss: () -> Unit,
    onSubmit: (applicantName: String, contactNo: String, notes: String) -> Unit
) {
    val context = LocalContext.current
    val applicantName = existingApplication?.applicantName ?: currentUserName

    val rawPhone = existingApplication?.contactNo ?: ""
    var contactNo by remember {
        mutableStateOf(
            if (rawPhone.isBlank() || rawPhone == "0123456789") "" else rawPhone
        )
    }
    var notes by remember {
        mutableStateOf(
            AdoptionNoteHelper.extractApplicantMessage(existingApplication?.notes ?: "")
        )
    }
    var selfPickupAgreed by remember { mutableStateOf(false) }

    // Strict Malaysian phone number regex (10-11 digits starting with 01, no dashes)
    val phoneRegex = remember { Regex("^01[0-9]{8,9}$") }
    val charRegex = remember { Regex("^[a-zA-Z0-9\\s.,!?'\"()\\-/]+$") }
    val wordsRegex = remember { Regex(".*[a-zA-Z]{2,}.*") }

    val contactErrorText = when {
        contactNo.isBlank() -> "Contact number is required."
        !contactNo.trim().matches(phoneRegex) -> "Format: 0123456789 (10-11 digits, no dashes)"
        else -> null
    }

    val notesErrorText = when {
        notes.isBlank() -> "Message / notes for shelter is required."
        notes.trim().length < 10 -> "Minimum 10 characters required."
        notes.length > 300 -> "Maximum 300 characters allowed."
        !notes.matches(charRegex) -> "Only standard letters, numbers, and basic punctuation allowed."
        !notes.matches(wordsRegex) -> "Please enter meaningful text with words."
        else -> null
    }

    val isFormValid = contactErrorText == null && notesErrorText == null

    val sName = pet.shelterName.ifBlank { "the shelter" }
    val effectivePickup = remember(pet) { pet.getEffectivePickupAddress(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingApplication != null) "Edit Adoption Application" else "Inquire to Adopt ${pet.name}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Calculated Match Score: $matchScore%",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // Applicant Name Field (Locked to logged-in user profile)
                OutlinedTextField(
                    value = applicantName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Applicant Name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    supportingText = {
                        Text("Linked to your logged-in profile", style = MaterialTheme.typography.labelSmall)
                    }
                )

                // Contact Number Field (Single clean format without dashes)
                OutlinedTextField(
                    value = contactNo,
                    onValueChange = { input ->
                        if (input.length <= 15) contactNo = input
                    },
                    label = { Text("Contact Number *") },
                    placeholder = { Text("e.g. 0123456789") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = contactErrorText != null && contactNo.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    supportingText = {
                        if (contactErrorText != null && contactNo.isNotBlank()) {
                            Text(text = contactErrorText, color = MaterialTheme.colorScheme.error)
                        } else if (contactNo.isBlank()) {
                            Text(text = "Contact number is required.", color = MaterialTheme.colorScheme.error)
                        } else {
                            Text("Format: 0123456789 (10-11 digits, no dashes)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                )

                // Notes Field
                OutlinedTextField(
                    value = notes,
                    onValueChange = {
                        if (it.length <= 300) notes = it
                    },
                    label = { Text("Message / Notes for shelter *") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 4,
                    isError = notesErrorText != null && notes.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    supportingText = {
                        if (notesErrorText != null && notes.isNotBlank()) {
                            Text(text = notesErrorText, color = MaterialTheme.colorScheme.error)
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Text(
                                    text = "${notes.length} / 300",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (notes.length == 300) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )

                // Mandatory Self-Pickup Consent Checkbox
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = selfPickupAgreed,
                        onCheckedChange = { selfPickupAgreed = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Self-Pickup Only: I understand no delivery is provided and I can collect this pet in person at $sName ($effectivePickup).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (isFormValid && selfPickupAgreed) onSubmit(applicantName, contactNo.trim(), notes.trim()) },
                enabled = isFormValid && selfPickupAgreed
            ) {
                Text(if (existingApplication != null) "Save Changes" else "Submit Application")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Full Application Detail Modal Sheet for User with Pet Photo + Zoom, Top Close Button & skipPartiallyExpanded = true
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApplicationDetailModalSheet(
    application: AdoptionApplication,
    pet: Pet?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showFullImagePreview by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val petName = pet?.name ?: "Rescued Pet"
            val shelterName = pet?.shelterName?.ifBlank { "Shelter" } ?: "Shelter"
            val effectivePickup = remember(pet) { pet?.getEffectivePickupAddress(context) ?: "the shelter" }

            val applicantMsg = AdoptionNoteHelper.extractApplicantMessage(application.notes)
            val shelterNote = AdoptionNoteHelper.extractShelterNote(application.notes)
            val deadlineMillis = AdoptionNoteHelper.extractPickupDeadlineMillis(application.notes)
            val isHandoverDone = AdoptionNoteHelper.extractIsHandoverCompleted(application.notes)
            val formattedDL = AdoptionNoteHelper.formatDeadline(deadlineMillis)

            // Header Row with Title & Top-Right Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Application for $petName",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Sheet",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Full Uncropped Pet Photo container with tap-to-zoom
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

            // Status Banner
            val isApproved = application.status == "Approved"
            val isRejected = application.status == "Rejected"
            val (statusBg, statusFg) = when (application.status) {
                "Approved" -> Color(0xFFD4EDDA) to Color(0xFF155724)
                "Rejected" -> Color(0xFFF8D7DA) to Color(0xFF721C24)
                else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = statusBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = if (isApproved && isHandoverDone) "Status: Approved (Adoption Completed • Pet Picked Up)" else "Status: ${application.status}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = statusFg
                    )
                    if (isApproved) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Self-Pickup Location: $shelterName ($effectivePickup)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = statusFg
                        )
                        if (!isHandoverDone && formattedDL != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Collect Before: $formattedDL",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = statusFg
                            )
                        }
                    }
                }
            }

            // Section 1: Your Application Message
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Your Application Message:",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (applicantMsg.isNotBlank()) "\"$applicantMsg\"" else "No initial message entered.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Section 2: Shelter Decision Note
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isApproved) Color(0xFFD4EDDA) else if (isRejected) Color(0xFFF8D7DA) else MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val labelColor = if (isApproved) Color(0xFF155724) else if (isRejected) Color(0xFF721C24) else MaterialTheme.colorScheme.onSecondaryContainer
                    Text(
                        text = "Shelter Decision Note:",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = labelColor
                    )
                    val noteText = when {
                        !shelterNote.isNullOrBlank() -> shelterNote
                        isApproved && !isHandoverDone && formattedDL != null -> "Please collect $petName before $formattedDL at $shelterName ($effectivePickup)."
                        isApproved -> "Congratulations! Your application has been approved. Please contact the shelter for self-pickup arrangements."
                        isRejected -> "No additional note provided by the shelter."
                        else -> "Pending shelter review."
                    }
                    Text(
                        text = noteText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = labelColor
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Submitted Application Details:", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    Text(text = "• Applicant Name: ${application.applicantName}", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Contact Number: ${application.contactNo}", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Housing Type: ${application.housingType}", style = MaterialTheme.typography.bodyMedium)
                    Text(text = "• Match Score: ${application.matchScore}%", style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (pet != null) {
                val medicalTags = listOf("Vaccinated", "Neutered", "Microchipped").filter {
                    pet.healthStatus.contains(it, ignoreCase = true)
                }
                val medicalSummary = if (medicalTags.isNotEmpty()) {
                    medicalTags.joinToString(", ")
                } else if (pet.healthStatus.isNotBlank() && !pet.healthStatus.equals("None", ignoreCase = true) && !pet.healthStatus.equals("Healthy", ignoreCase = true)) {
                    pet.healthStatus
                } else {
                    "No medical records listed yet"
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "Target Pet Details:", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        Text(text = "• Name: ${pet.name}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "• Breed / Species: ${pet.breed}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "• Age / Gender: ${pet.age} yrs • ${pet.gender}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "• Region / Area: ${pet.petArea ?: pet.location}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "• Ideal Housing Space: ${pet.idealSpace}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "• Activity Level: ${pet.activityLevel}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "• Health & Medical Status: $medicalSummary", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "• Shelter: ${pet.shelterName}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "• Designated Pickup: $effectivePickup", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Close")
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // Full-screen image preview dialog for Pet in Application Detail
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

/**
 * My Applications Tab View with 64.dp Pet Thumbnails and Horizontally Scrollable Filter Row
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MyApplicationsTab(
    applications: List<AdoptionApplication>,
    pets: List<Pet>,
    adopterProfile: AdopterProfile,
    onCardClick: (AdoptionApplication) -> Unit,
    onEdit: (AdoptionApplication) -> Unit,
    onWithdraw: (AdoptionApplication) -> Unit,
    onDeleteHistory: (AdoptionApplication) -> Unit
) {
    val context = LocalContext.current
    var selectedStatusFilter by rememberSaveable { mutableStateOf("All") }

    val filteredApplications = remember(applications, selectedStatusFilter) {
        when (selectedStatusFilter) {
            "Pending" -> applications.filter { it.status == "Pending" }
            "Approved" -> applications.filter { it.status == "Approved" }
            "Rejected" -> applications.filter { it.status == "Rejected" }
            else -> applications
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Horizontally Scrollable Filter Chips Row across full width
        item {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("All", "Pending", "Approved", "Rejected")) { statusFilter ->
                    val count = when (statusFilter) {
                        "Pending" -> applications.count { it.status == "Pending" }
                        "Approved" -> applications.count { it.status == "Approved" }
                        "Rejected" -> applications.count { it.status == "Rejected" }
                        else -> applications.size
                    }
                    FilterChip(
                        selected = selectedStatusFilter == statusFilter,
                        onClick = { selectedStatusFilter = statusFilter },
                        label = { Text("$statusFilter ($count)") },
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
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No applications found.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredApplications, key = { it.id }) { app ->
                val pet = pets.find { it.id == app.petId }
                val petName = pet?.name ?: "Rescued Pet"
                val isClosed = app.status == "Approved" || app.status == "Rejected"

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onCardClick(app) },
                            onLongClick = {
                                if (isClosed) {
                                    onDeleteHistory(app)
                                } else if (app.status == "Pending") {
                                    onWithdraw(app)
                                }
                            }
                        ),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 64.dp Pet Thumbnail
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp))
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
                                        text = petName,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 6.dp),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        // Fixed Single-Line Status Pill
                                        val (badgeBg, badgeFg) = when (app.status) {
                                            "Approved" -> Color(0xFFD4EDDA) to Color(0xFF155724)
                                            "Rejected" -> Color(0xFFF8D7DA) to Color(0xFF721C24)
                                            else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = badgeBg
                                        ) {
                                            Text(
                                                text = app.status,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = badgeFg,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }

                                        if (isClosed) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            IconButton(
                                                onClick = { onDeleteHistory(app) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Remove History",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = if (pet != null && pet.shelterName.isNotBlank()) pet.shelterName else "PawConnect Shelter",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                Text(
                                    text = "Applicant: ${app.applicantName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Dynamic Free Hours from User Preferences
                        Text(
                            text = "Match Score: ${app.matchScore}% • Housing: ${app.housingType} • Free Hours: ${adopterProfile.dailyFreeHours}h",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // Highlighted Callout Boxes for Approved & Rejected Application Statuses
                        if (app.status == "Approved") {
                            Spacer(modifier = Modifier.height(10.dp))
                            val isHandoverDone = AdoptionNoteHelper.extractIsHandoverCompleted(app.notes)
                            val deadlineMillis = AdoptionNoteHelper.extractPickupDeadlineMillis(app.notes)
                            val formattedDL = AdoptionNoteHelper.formatDeadline(deadlineMillis)

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFD4EDDA),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF155724),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (isHandoverDone) "Adoption Completed • Pet Picked Up 🎉" else "Congratulations! Your adoption application has been approved by the shelter.",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFF155724)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val sName = pet?.shelterName?.ifBlank { "Shelter" } ?: "Shelter"
                                    val effectivePickup = pet?.getEffectivePickupAddress(context) ?: "the shelter"
                                    Text(
                                        text = "Self-Pickup Location: $sName ($effectivePickup)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF155724)
                                    )

                                    if (!isHandoverDone && formattedDL != null) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Collect Before: $formattedDL",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFF155724)
                                        )
                                    }
                                }
                            }
                        } else if (app.status == "Rejected") {
                            Spacer(modifier = Modifier.height(10.dp))
                            val shelterNote = AdoptionNoteHelper.extractShelterNote(app.notes)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8D7DA),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = Color(0xFF721C24),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (!shelterNote.isNullOrBlank()) "Shelter Note: $shelterNote" else "Application was declined by shelter.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = Color(0xFF721C24)
                                    )
                                }
                            }
                        }

                        // Actions for Pending applications
                        if (app.status == "Pending") {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { onEdit(app) },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.padding(end = 8.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit Details")
                                }

                                TextButton(
                                    onClick = { onWithdraw(app) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Withdraw", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Withdraw")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
