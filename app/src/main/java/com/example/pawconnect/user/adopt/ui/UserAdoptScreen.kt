package com.example.pawconnect.user.adopt.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import com.example.pawconnect.user.adopt.data.Pet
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
    // Collect ViewModel StateFlows
    val adopterProfile by viewModel.adopterProfile.collectAsState()
    val applications by viewModel.applications.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val favoritePetIds by viewModel.favoritePetIds.collectAsState()
    val readNotificationAppIds by viewModel.readNotificationAppIds.collectAsState()
    val pets by viewModel.pets.collectAsState()

    // Silent background polling every 5 seconds without showing loading spinners
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(5000L)
            viewModel.silentRefresh()
        }
    }

    // Unread status notifications (Approved / Rejected applications not yet marked as read)
    val unreadNotifications = remember(applications, readNotificationAppIds) {
        applications.filter { (it.status == "Approved" || it.status == "Rejected") && !readNotificationAppIds.contains(it.id) }
    }

    // Floating heads-up banner decision tracking
    var dismissedPopupAppIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    var activeBannerApp by remember { mutableStateOf<AdoptionApplication?>(null) }

    LaunchedEffect(applications) {
        val newlyDecided = applications.firstOrNull {
            (it.status == "Approved" || it.status == "Rejected") && !dismissedPopupAppIds.contains(it.id)
        }
        if (newlyDecided != null) {
            activeBannerApp = newlyDecided
        }
    }

    // Auto-dismiss floating banner after 4500ms
    LaunchedEffect(activeBannerApp) {
        if (activeBannerApp != null) {
            delay(4500L)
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
                    val pet = pets.find { it.id == app.petId }
                    val petName = pet?.name ?: "Rescued Pet"
                    val isApproved = app.status == "Approved"

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                            .clickable {
                                dismissedPopupAppIds = dismissedPopupAppIds + app.id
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
                                    dismissedPopupAppIds = dismissedPopupAppIds + app.id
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
                        // Top Header Section with Refresh Button & Badged Notification Bell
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

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { viewModel.refresh() }) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Refresh Data",
                                        tint = MaterialTheme.colorScheme.primary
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
                                        placeholder = { Text("Search by breed or name...") },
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
                                                    onFavoriteToggle = { viewModel.toggleFavorite(pet.id) },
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
                            pets = viewModel.pets.collectAsState().value,
                            onRefresh = { viewModel.refresh() },
                            onEdit = { app ->
                                editingApplicationId = app.id
                                petIdForApplication = app.petId
                            },
                            onWithdraw = { app ->
                                applicationToWithdrawId = app.id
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

    // Modal 2: Pet Detail Sheet
    if (selectedPetForDetail != null) {
        val (pet, score) = selectedPetForDetail
        val hasPending = viewModel.hasPendingApplication(pet.id)

        PetDetailModalSheet(
            pet = pet,
            matchScore = score,
            adopterProfile = adopterProfile,
            hasPendingApplication = hasPending,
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

    // Modal 4: Withdraw Application Confirmation Dialog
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

    // Modal 5: Application Submission Confirmation Dialog (Stays on Adoptable Pets tab)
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

    // Modal 6: Error Dialog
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

    // Modal 7: Adoption Application Status Notifications Dialog
    if (showNotificationDialog) {
        val statusUpdatedApps = applications.filter { it.status == "Approved" || it.status == "Rejected" }
        AlertDialog(
            onDismissRequest = { showNotificationDialog = false },
            title = { Text("Adoption Application Updates", fontWeight = FontWeight.Bold) },
            text = {
                if (statusUpdatedApps.isEmpty()) {
                    Text("No application status updates at this time.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        statusUpdatedApps.forEach { app ->
                            val pet = pets.find { it.id == app.petId }
                            val petName = pet?.name ?: "Rescued Pet"
                            val (iconText, colorText) = if (app.status == "Approved") {
                                "✓ Approved: Your adoption request for $petName has been approved!" to Color(0xFF155724)
                            } else {
                                "✗ Rejected: Your adoption request for $petName was declined." to Color(0xFF721C24)
                            }
                            Text(
                                text = iconText,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colorText
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.markNotificationsAsRead()
                        showNotificationDialog = false
                    }
                ) {
                    Text("Mark all as read")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationDialog = false }) {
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
 * Pet Detail Modal Sheet Composable rendering Coil AsyncImage when pet.imageUrl is non-empty
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PetDetailModalSheet(
    pet: Pet,
    matchScore: Int,
    adopterProfile: AdopterProfile,
    hasPendingApplication: Boolean,
    onDismiss: () -> Unit,
    onInquireAdopt: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(16.dp))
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
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // Name, Breed & Fixed Single-Line Match Score Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pet.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pet.breed} • ${pet.age} yrs • ${pet.gender}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Rescued • ${pet.location}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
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
            Text(
                text = pet.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Medical Checkmarks
            Text(
                text = "Medical Status",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Vaccinated", "Neutered", "Microchipped").forEach { medical ->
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

            // Primary Button or Pending Application Warning
            if (hasPendingApplication) {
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
                    Icon(imageVector = Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Application Already Submitted",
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
 * Adoption Application Form Dialog (Create / Update) with Strict Input Validation & Vertical Scroll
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
    val applicantName = existingApplication?.applicantName ?: currentUserName
    var contactNo by remember { mutableStateOf(existingApplication?.contactNo ?: "012-3456789") }
    var notes by remember { mutableStateOf(existingApplication?.notes ?: "") }

    val phoneRegex = remember { Regex("^01[0-9]-?[0-9]{7,8}$") }
    val charRegex = remember { Regex("^[a-zA-Z0-9\\s.,!?'\"()\\-/]+$") }
    val wordsRegex = remember { Regex(".*[a-zA-Z]{2,}.*") }

    val contactErrorText = when {
        contactNo.isBlank() -> "Contact number is required."
        !contactNo.trim().matches(phoneRegex) -> "Enter a valid Malaysian phone number (e.g. 012-3456789)."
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

                // Contact Number Field
                OutlinedTextField(
                    value = contactNo,
                    onValueChange = { contactNo = it },
                    label = { Text("Contact Number (Malaysian) *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = contactErrorText != null,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = {
                        if (contactErrorText != null) {
                            Text(text = contactErrorText, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text("Format: 012-3456789 or 0123456789", style = MaterialTheme.typography.labelSmall)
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
            }
        },
        confirmButton = {
            Button(
                onClick = { if (isFormValid) onSubmit(applicantName, contactNo.trim(), notes.trim()) },
                enabled = isFormValid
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
 * My Applications Tab View
 */
@Composable
private fun MyApplicationsTab(
    applications: List<AdoptionApplication>,
    pets: List<Pet>,
    onRefresh: () -> Unit,
    onEdit: (AdoptionApplication) -> Unit,
    onWithdraw: (AdoptionApplication) -> Unit
) {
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
        // Filter Chips Row & Sync Refresh Button
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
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

                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Sync Applications",
                        tint = MaterialTheme.colorScheme.primary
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

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Application for $petName",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Applicant: ${app.applicantName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Status Badge
                            val (badgeBg, badgeFg) = when (app.status) {
                                "Approved" -> Color(0xFFD4EDDA) to Color(0xFF155724)
                                "Rejected" -> Color(0xFFF8D7DA) to Color(0xFF721C24)
                                else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = badgeBg
                            ) {
                                Text(
                                    text = app.status,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = badgeFg
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Match Score: ${app.matchScore}% • Housing: ${app.housingType} • Free Hours: ${app.dailyFreeHours}h",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (app.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Notes: \"${app.notes}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (app.status == "Approved") {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFD4EDDA),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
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
                                        text = "Congratulations! Your adoption application has been approved by the shelter.",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF155724)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Actions for Pending applications
                        if (app.status == "Pending") {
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
