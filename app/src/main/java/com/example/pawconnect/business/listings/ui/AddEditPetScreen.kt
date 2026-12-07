package com.example.pawconnect.business.listings.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.pawconnect.business.listings.data.PetLocationData.breedPresets
import com.example.pawconnect.business.listings.data.PetLocationData.malaysiaCitiesMap
import com.example.pawconnect.business.listings.data.PetLocationData.malaysiaStates
import com.example.pawconnect.business.listings.data.PetPrefs
import com.example.pawconnect.business.listings.data.PickupAddressHelper
import com.example.pawconnect.user.adopt.data.Pet
import java.io.File

/**
 * Full-screen page to Create or Edit a Pet Listing with rotation state persistence, strict validations and high-contrast styling.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditPetScreen(
    initialPet: Pet? = null,
    shelterState: String = "Selangor",
    shelterCity: String = "Petaling Jaya",
    onDismiss: () -> Unit,
    onSave: (Pet, (Result<Unit>) -> Unit) -> Unit
) {
    val context = LocalContext.current

    val initialPetKey = initialPet?.id?.takeIf { it.isNotBlank() } ?: ""
    val initialActivity = if (initialPetKey.isNotBlank()) PetPrefs.getActivityLevel(context, initialPetKey, initialPet?.activityLevel ?: "Medium") else (initialPet?.activityLevel ?: "Medium")
    val initialSpace = if (initialPetKey.isNotBlank()) PetPrefs.getIdealSpace(context, initialPetKey, initialPet?.idealSpace ?: "Apartment") else (initialPet?.idealSpace ?: "Apartment")
    val initialHealth = if (initialPetKey.isNotBlank()) PetPrefs.getHealthStatus(context, initialPetKey, initialPet?.healthStatus ?: "Vaccinated • Neutered • Microchipped") else (initialPet?.healthStatus ?: "Vaccinated • Neutered • Microchipped")

    // Parse and extract clean bio description and custom pickup address from cloud tag
    val rawDesc = if (initialPetKey.isNotBlank()) PetPrefs.getDescription(context, initialPetKey, initialPet?.description ?: "") else (initialPet?.description ?: "")
    val initialDesc = PickupAddressHelper.extractCleanDescription(rawDesc)

    // Parse initial location (state & city) loaded directly from petArea, PetPrefs, or pet.location
    val initialPetArea = initialPet?.petArea?.takeIf { it.isNotBlank() }
        ?: initialPet?.location?.takeIf { it.isNotBlank() && !it.contains("No.") && it.contains(",") }
        ?: if (initialPetKey.isNotBlank()) PetPrefs.getLocation(context, initialPetKey, "") else ""

    val (parsedCity, parsedState) = if (!initialPetArea.isNullOrBlank() && initialPetArea.contains(",")) {
        val parts = initialPetArea.split(",").map { it.trim() }
        val cityPart = parts.getOrNull(0) ?: ""
        val statePart = parts.getOrNull(1) ?: ""
        cityPart to statePart
    } else {
        "" to ""
    }

    val savedState = if (initialPetKey.isNotBlank()) PetPrefs.getState(context, initialPetKey, "") else ""
    val savedCity = if (initialPetKey.isNotBlank()) PetPrefs.getCity(context, initialPetKey, "") else ""

    val initialSelectedState = when {
        savedState.isNotBlank() && malaysiaStates.contains(savedState) -> savedState
        parsedState.isNotBlank() && malaysiaStates.contains(parsedState) -> parsedState
        else -> shelterState
    }

    val availableCitiesForState = malaysiaCitiesMap[initialSelectedState] ?: emptyList()

    val (initialSelectedCity, initialCustomCity) = when {
        savedCity.isNotBlank() && availableCitiesForState.contains(savedCity) && savedCity != "Other" -> savedCity to ""
        savedCity.isNotBlank() && savedCity != "Other" -> "Other" to savedCity
        parsedCity.isNotBlank() && availableCitiesForState.contains(parsedCity) && parsedCity != "Other" -> parsedCity to ""
        parsedCity.isNotBlank() -> "Other" to parsedCity
        else -> (availableCitiesForState.firstOrNull { it != "Other" } ?: shelterCity) to ""
    }

    val cloudPickupAddr = initialPet?.pickupAddress?.takeIf { it.isNotBlank() }
    val initialUseCustomPickup = if (!cloudPickupAddr.isNullOrBlank()) {
        true
    } else if (initialPetKey.isNotBlank()) {
        PetPrefs.getUseCustomPickup(context, initialPetKey, initialPet?.useCustomPickup ?: false)
    } else {
        initialPet?.useCustomPickup ?: false
    }

    val initialCustomPickupAddress = if (!cloudPickupAddr.isNullOrBlank()) {
        cloudPickupAddr
    } else if (initialPetKey.isNotBlank()) {
        PetPrefs.getCustomPickupAddress(context, initialPetKey, initialPet?.customPickupAddress ?: "")
    } else {
        initialPet?.customPickupAddress ?: ""
    }

    // Form fields state preserved across orientation changes
    var name by rememberSaveable { mutableStateOf(initialPet?.name ?: "") }
    var breed by rememberSaveable { mutableStateOf(initialPet?.breed.takeIf { !it.isNullOrBlank() } ?: "Dog") }
    var age by rememberSaveable { mutableIntStateOf(initialPet?.age ?: 1) }
    var gender by rememberSaveable { mutableStateOf(initialPet?.gender.takeIf { !it.isNullOrBlank() } ?: "Male") }
    var idealSpace by rememberSaveable { mutableStateOf(initialSpace) }
    var activityLevel by rememberSaveable { mutableStateOf(initialActivity) }
    var selectedState by rememberSaveable { mutableStateOf(initialSelectedState) }
    var selectedCity by rememberSaveable { mutableStateOf(initialSelectedCity) }
    var customCity by rememberSaveable { mutableStateOf(initialCustomCity) }
    var useCustomPickup by rememberSaveable { mutableStateOf(initialUseCustomPickup) }
    var customPickupAddress by rememberSaveable { mutableStateOf(initialCustomPickupAddress) }
    var description by rememberSaveable { mutableStateOf(initialDesc) }
    var status by rememberSaveable { mutableStateOf(initialPet?.status.takeIf { !it.isNullOrBlank() } ?: "Available") }
    var imageUrl by rememberSaveable { mutableStateOf(initialPet?.imageUrl ?: "") }

    // Health tags state
    var isVaccinated by rememberSaveable { mutableStateOf(initialHealth.contains("Vaccinated")) }
    var isNeutered by rememberSaveable { mutableStateOf(initialHealth.contains("Neutered")) }
    var isMicrochipped by rememberSaveable { mutableStateOf(initialHealth.contains("Microchipped")) }

    // Auto-Enforce Designated Pickup Point on Cross-Location Pets
    val currentPetCity = if (selectedCity == "Other") customCity.trim() else selectedCity
    val isCrossLocation = remember(selectedState, currentPetCity, shelterState, shelterCity) {
        selectedState != shelterState || (currentPetCity.isNotBlank() && currentPetCity != shelterCity)
    }

    LaunchedEffect(isCrossLocation) {
        if (isCrossLocation) {
            useCustomPickup = true
        }
    }

    // Status options based on new vs edit listing
    val statusOptions = remember(initialPet) {
        if (initialPet == null) listOf("Available", "Pending") else listOf("Available", "Pending", "Adopted")
    }

    // UI Dialog States & Saving Feedback
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showFullScreenPhotoViewer by remember { mutableStateOf(false) }

    // Dropdown expanded states
    var breedDropdownExpanded by remember { mutableStateOf(false) }
    var stateDropdownExpanded by remember { mutableStateOf(false) }
    var cityDropdownExpanded by remember { mutableStateOf(false) }

    // Validations Regex & Conditions
    val nameRegex = remember { Regex("^[a-zA-Z\\s\\-']+$") }
    val customCityRegex = remember { Regex("^[a-zA-Z0-9\\s.\\-]+$") }
    val addressCharRegex = remember { Regex("^[a-zA-Z0-9\\s.,#/( )\\-]+$") }
    val addressLettersRegex = remember { Regex(".*[a-zA-Z]{3,}.*") }

    val nameErrorText = when {
        name.isBlank() -> "Pet name is required."
        name.length > 25 -> "Max 25 characters allowed."
        !name.matches(nameRegex) -> "Only letters, spaces, hyphens, and apostrophes allowed."
        else -> null
    }

    val breedErrorText = when {
        breed.isBlank() -> "Breed / species selection is required."
        else -> null
    }

    val customCityErrorText = if (selectedCity == "Other") {
        when {
            customCity.isBlank() -> "City / Area name is required when 'Other' is selected."
            customCity.trim().length < 2 -> "Minimum 2 characters required."
            customCity.length > 30 -> "Maximum 30 characters allowed."
            !customCity.trim().matches(customCityRegex) -> "Only letters, numbers, spaces, dots, and hyphens allowed."
            else -> null
        }
    } else null

    val pickupAddressErrorText = if (useCustomPickup) {
        val trimmed = customPickupAddress.trim()
        when {
            customPickupAddress.isBlank() -> "Enter a valid address (min 10 chars, letters/numbers/basic punctuation only)"
            trimmed.length < 10 -> "Enter a valid address (min 10 chars, letters/numbers/basic punctuation only)"
            !trimmed.matches(addressLettersRegex) -> "Enter a valid address (min 10 chars, letters/numbers/basic punctuation only)"
            !trimmed.matches(addressCharRegex) -> "Enter a valid address (min 10 chars, letters/numbers/basic punctuation only)"
            customPickupAddress.length > 150 -> "Maximum 150 characters allowed."
            else -> null
        }
    } else null

    // Mandatory Pet Photo when adding a new pet
    val photoErrorText = if (initialPet == null && imageUrl.isBlank()) "Pet photo is required." else null

    val isFormValid = nameErrorText == null && breedErrorText == null && photoErrorText == null && customCityErrorText == null && pickupAddressErrorText == null && description.length <= 1000

    // Gallery Picker Launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { imageUrl = it.toString() }
    }

    // Camera Capture Launcher
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success && tempCameraUri != null) {
            imageUrl = tempCameraUri.toString()
        }
    }

    fun launchCamera() {
        try {
            val photoUri = createTempPhotoUri(context)
            tempCameraUri = photoUri
            cameraLauncher.launch(photoUri)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun executeSave() {
        isSaving = true
        errorMessage = null

        val healthTags = mutableListOf<String>()
        if (isVaccinated) healthTags.add("Vaccinated")
        if (isNeutered) healthTags.add("Neutered")
        if (isMicrochipped) healthTags.add("Microchipped")

        val healthString = healthTags.joinToString(" • ")
        val resolvedCity = if (selectedCity == "Other") customCity.trim() else selectedCity
        val resolvedAreaString = "$resolvedCity, $selectedState"
        val cleanBio = description.trim()

        val rawPickupAddress = customPickupAddress.trim()
        val finalPickupAddress = if (useCustomPickup && rawPickupAddress.isNotBlank()) {
            if (!rawPickupAddress.contains(selectedState, ignoreCase = true)) {
                "$rawPickupAddress, $resolvedAreaString"
            } else {
                rawPickupAddress
            }
        } else {
            null
        }

        val petIdKey = initialPet?.id?.takeIf { it.isNotBlank() } ?: name.trim().lowercase()
        PetPrefs.savePetMetadata(
            context = context,
            petKey = petIdKey,
            activityLevel = activityLevel,
            idealSpace = idealSpace,
            healthStatus = healthString,
            description = cleanBio,
            location = resolvedAreaString,
            state = selectedState,
            city = resolvedCity,
            useCustomPickup = useCustomPickup,
            customPickupAddress = finalPickupAddress ?: ""
        )

        val updatedPet = Pet(
            id = initialPet?.id ?: "",
            businessId = initialPet?.businessId ?: "shelter_01",
            name = name.trim(),
            breed = breed.trim(),
            age = age,
            gender = gender,
            healthStatus = healthString,
            status = status,
            imageUrl = imageUrl,
            idealSpace = idealSpace,
            activityLevel = activityLevel,
            location = resolvedAreaString,
            description = cleanBio,
            shelterName = initialPet?.shelterName ?: "PawConnect Shelter",
            shelterAddress = initialPet?.shelterAddress ?: "",
            petArea = resolvedAreaString,
            pickupAddress = finalPickupAddress,
            useCustomPickup = useCustomPickup,
            customPickupAddress = finalPickupAddress ?: ""
        )

        onSave(updatedPet) { result ->
            isSaving = false
            if (result.isSuccess) {
                onDismiss()
            } else {
                errorMessage = result.exceptionOrNull()?.message ?: "Failed to save pet listing to database."
            }
        }
    }

    // High-Contrast Filter Chip Styling
    val highContrastChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (initialPet != null) "Edit Pet Listing" else "Add New Rescued Pet",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss, enabled = !isSaving) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pet Photo Upload Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .border(
                        width = 1.dp,
                        color = if (photoErrorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable {
                        if (imageUrl.isNotBlank()) {
                            showFullScreenPhotoViewer = true
                        } else {
                            galleryLauncher.launch("image/*")
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = "Pet Photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    // Small top-right circular delete button
                    IconButton(
                        onClick = { imageUrl = "" },
                        enabled = !isSaving,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(32.dp)
                            .background(MaterialTheme.colorScheme.errorContainer, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove Photo",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Upload Photo",
                            modifier = Modifier.size(44.dp),
                            tint = if (photoErrorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tap to view photo or select option below",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (photoErrorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Photo Source Action Buttons & Photo Validation Error
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { launchCamera() },
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Take Photo")
                    }

                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }

                if (photoErrorText != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = photoErrorText,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }

            // Pet Name Field with Max 25 chars and live counter
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= 25) name = it
                    },
                    label = { Text("Pet Name *") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isSaving,
                    isError = nameErrorText != null && name.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = {
                        Text(
                            text = "${name.length}/25",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (name.length == 25) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    },
                    supportingText = {
                        if (nameErrorText != null && name.isNotBlank()) {
                            Text(text = nameErrorText, color = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            }

            // Breed / Species Field with ExposedDropdownMenuBox presets (readOnly = true)
            Column {
                ExposedDropdownMenuBox(
                    expanded = breedDropdownExpanded && !isSaving,
                    onExpandedChange = { if (!isSaving) breedDropdownExpanded = !breedDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = breed,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Species / Animal Type *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        singleLine = true,
                        enabled = !isSaving,
                        isError = breedErrorText != null,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = breedDropdownExpanded)
                        },
                        supportingText = {
                            if (breedErrorText != null) {
                                Text(text = breedErrorText, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    )

                    ExposedDropdownMenu(
                        expanded = breedDropdownExpanded,
                        onDismissRequest = { breedDropdownExpanded = false }
                    ) {
                        breedPresets.forEach { preset ->
                            DropdownMenuItem(
                                text = { Text(preset) },
                                onClick = {
                                    breed = preset
                                    breedDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Age Selector (Range: 0..30 yrs)
            Column {
                Text(
                    text = "Age: " + if (age == 0) "Under 1 year (Baby / Puppy / Kitten)" else "$age yrs old",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Slider(
                    value = age.toFloat(),
                    onValueChange = { age = it.toInt() },
                    valueRange = 0f..30f,
                    steps = 29,
                    enabled = !isSaving
                )
            }

            // Gender Segmented Selector Chips
            Column {
                Text(
                    text = "Gender",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Male", "Female").forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            enabled = !isSaving,
                            label = { Text(g) },
                            colors = highContrastChipColors,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            // Health Status Chips using FlowRow
            Column {
                Text(
                    text = "Health & Medical Status",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = isVaccinated,
                        onClick = { isVaccinated = !isVaccinated },
                        enabled = !isSaving,
                        label = { Text("Vaccinated") },
                        colors = highContrastChipColors,
                        shape = RoundedCornerShape(12.dp)
                    )
                    FilterChip(
                        selected = isNeutered,
                        onClick = { isNeutered = !isNeutered },
                        enabled = !isSaving,
                        label = { Text("Neutered") },
                        colors = highContrastChipColors,
                        shape = RoundedCornerShape(12.dp)
                    )
                    FilterChip(
                        selected = isMicrochipped,
                        onClick = { isMicrochipped = !isMicrochipped },
                        enabled = !isSaving,
                        label = { Text("Microchipped") },
                        colors = highContrastChipColors,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Compatibility Requirements (Ideal Space & Activity Level)
            Column {
                Text(
                    text = "Ideal Housing Space",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Apartment", "House with Yard").forEach { space ->
                        FilterChip(
                            selected = idealSpace == space,
                            onClick = { idealSpace = space },
                            enabled = !isSaving,
                            label = { Text(space) },
                            colors = highContrastChipColors,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            Column {
                Text(
                    text = "Activity Level",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Low", "Medium", "High").forEach { act ->
                        FilterChip(
                            selected = activityLevel == act,
                            onClick = { activityLevel = act },
                            enabled = !isSaving,
                            label = { Text(act) },
                            colors = highContrastChipColors,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            // Malaysia State & City Cascading Dropdowns (readOnly = true)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Location (Malaysia State & City)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )

                // State Dropdown
                ExposedDropdownMenuBox(
                    expanded = stateDropdownExpanded && !isSaving,
                    onExpandedChange = { if (!isSaving) stateDropdownExpanded = !stateDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedState,
                        onValueChange = {},
                        readOnly = true,
                        enabled = !isSaving,
                        label = { Text("State / Territory *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateDropdownExpanded)
                        }
                    )

                    ExposedDropdownMenu(
                        expanded = stateDropdownExpanded,
                        onDismissRequest = { stateDropdownExpanded = false }
                    ) {
                        malaysiaStates.forEach { st ->
                            DropdownMenuItem(
                                text = { Text(st) },
                                onClick = {
                                    selectedState = st
                                    val availableCities = malaysiaCitiesMap[st] ?: emptyList()
                                    selectedCity = availableCities.firstOrNull() ?: ""
                                    customCity = ""
                                    stateDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // City Dropdown
                val cityOptions = malaysiaCitiesMap[selectedState] ?: emptyList()
                ExposedDropdownMenuBox(
                    expanded = cityDropdownExpanded && !isSaving,
                    onExpandedChange = { if (!isSaving) cityDropdownExpanded = !cityDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedCity,
                        onValueChange = {},
                        readOnly = true,
                        enabled = !isSaving,
                        label = { Text("City / Area *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = cityDropdownExpanded)
                        }
                    )

                    ExposedDropdownMenu(
                        expanded = cityDropdownExpanded,
                        onDismissRequest = { cityDropdownExpanded = false }
                    ) {
                        cityOptions.forEach { ct ->
                            DropdownMenuItem(
                                text = { Text(ct) },
                                onClick = {
                                    selectedCity = ct
                                    if (ct != "Other") customCity = ""
                                    cityDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Custom City Field revealed when "Other" is selected
                if (selectedCity == "Other") {
                    OutlinedTextField(
                        value = customCity,
                        onValueChange = {
                            if (it.length <= 30) customCity = it
                        },
                        label = { Text("Specify City / Area *") },
                        placeholder = { Text("e.g. Batu Kawan") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isSaving,
                        isError = customCityErrorText != null && customCity.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        supportingText = {
                            if (customCityErrorText != null && customCity.isNotBlank()) {
                                Text(text = customCityErrorText, color = MaterialTheme.colorScheme.error)
                            } else {
                                Text("Type your exact town or city name", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    )
                }

                // Pickup Location Selection Section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Self-Pickup Address Option",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !useCustomPickup,
                            onClick = {
                                if (!isCrossLocation) {
                                    useCustomPickup = false
                                    customPickupAddress = ""
                                }
                            },
                            enabled = !isSaving && !isCrossLocation,
                            label = {
                                Text(
                                    text = "Registered Shelter Address",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            colors = highContrastChipColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        FilterChip(
                            selected = useCustomPickup,
                            onClick = { useCustomPickup = true },
                            enabled = !isSaving,
                            label = {
                                Text(
                                    text = "Designated Pickup Point",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            colors = highContrastChipColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (isCrossLocation) {
                        Text(
                            text = "Pet location ($currentPetCity, $selectedState) differs from shelter location ($shelterCity, $shelterState) — enter the local pickup address",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (useCustomPickup) {
                        OutlinedTextField(
                            value = customPickupAddress,
                            onValueChange = {
                                if (it.length <= 150) customPickupAddress = it
                            },
                            label = { Text("Designated Pickup Address *") },
                            placeholder = { Text("e.g. Batu Kawan Branch, 14110 Simpang Ampat, Penang") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 3,
                            enabled = !isSaving,
                            isError = pickupAddressErrorText != null,
                            shape = RoundedCornerShape(12.dp),
                            supportingText = {
                                if (pickupAddressErrorText != null) {
                                    Text(text = pickupAddressErrorText, color = MaterialTheme.colorScheme.error)
                                } else {
                                    Text("Type exact branch or meetup address for adopters to collect", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        )
                    }
                }
            }

            // Status Selector (Available/Pending for new, Available/Pending/Adopted for edit)
            Column {
                Text(
                    text = "Listing Status",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    statusOptions.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            enabled = !isSaving,
                            label = { Text(st) },
                            colors = highContrastChipColors,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            // Description with Max 1000 Live Counter
            Column {
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        if (it.length <= 1000) description = it
                    },
                    label = { Text("Pet Bio / Description") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text(
                                text = "${description.length} / 1000",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (description.length == 1000) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Save Action Button
            Button(
                onClick = {
                    if (isFormValid) {
                        executeSave()
                    }
                },
                enabled = isFormValid && !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Saving Pet Listing...",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                } else {
                    Text(
                        text = if (initialPet != null) "Save Changes" else "Save Pet Listing",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancel")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Full-Screen Photo Viewer Dialog
    if (showFullScreenPhotoViewer && imageUrl.isNotBlank()) {
        Dialog(
            onDismissRequest = { showFullScreenPhotoViewer = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Full Screen Pet Photo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(),
                    contentScale = ContentScale.Fit
                )

                IconButton(
                    onClick = { showFullScreenPhotoViewer = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(24.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White
                    )
                }
            }
        }
    }

    // Error Alert Dialog to display exact Supabase / Storage / RLS / Network failure exception message
    if (errorMessage != null) {
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = { Text("Failed to Save Pet Listing", fontWeight = FontWeight.Bold) },
            text = { Text(errorMessage!!) },
            confirmButton = {
                Button(onClick = { errorMessage = null }) {
                    Text("OK")
                }
            }
        )
    }
}

/**
 * Creates a FileProvider Uri for a temporary photo file in cache/pet_photos.
 */
private fun createTempPhotoUri(context: Context): Uri {
    val photoDir = File(context.cacheDir, "pet_photos").apply {
        if (!exists()) mkdirs()
    }
    val photoFile = File(photoDir, "pet_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile
    )
}
