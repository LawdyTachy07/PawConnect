package com.example.pawconnect.user.adopt.logic

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.business.listings.data.PickupAddressHelper
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AdoptionApplicationDto
import com.example.pawconnect.data.remote.dto.PetDto
import com.example.pawconnect.data.remote.dto.UserPreferenceDto
import com.example.pawconnect.data.repository.AdoptionRepository
import com.example.pawconnect.data.repository.BusinessRepository
import com.example.pawconnect.data.repository.PetRepository
import com.example.pawconnect.data.repository.PreferenceRepository
import com.example.pawconnect.user.adopt.data.AdopterProfile
import com.example.pawconnect.user.adopt.data.AdoptionApplication
import com.example.pawconnect.user.adopt.data.AdoptionNoteHelper
import com.example.pawconnect.user.adopt.data.NotificationPrefs
import com.example.pawconnect.user.adopt.data.Pet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel managing state and business logic for the Pet Adoption module connected to live Supabase tables.
 */
class UserAdoptViewModel(
    private val petRepository: PetRepository = PetRepository(),
    private val adoptionRepository: AdoptionRepository = AdoptionRepository(),
    private val preferenceRepository: PreferenceRepository = PreferenceRepository(),
    private val businessRepository: BusinessRepository = BusinessRepository()
) : ViewModel() {

    private val _adopterProfile = MutableStateFlow(
        AdopterProfile(
            housingType = "Apartment",
            dailyFreeHours = 1,
            hasExperience = false,
            hasCompletedQuiz = false
        )
    )
    val adopterProfile: StateFlow<AdopterProfile> = _adopterProfile.asStateFlow()

    private val _favoritePetIds = MutableStateFlow<Set<String>>(emptySet())
    val favoritePetIds: StateFlow<Set<String>> = _favoritePetIds.asStateFlow()

    private val _readNotificationAppIds = MutableStateFlow<Set<String>>(emptySet())
    val readNotificationAppIds: StateFlow<Set<String>> = _readNotificationAppIds.asStateFlow()

    private val _hiddenHistoryAppIds = MutableStateFlow<Set<String>>(emptySet())
    val hiddenHistoryAppIds: StateFlow<Set<String>> = _hiddenHistoryAppIds.asStateFlow()

    private val _pets = MutableStateFlow<List<Pet>>(emptyList())
    val pets: StateFlow<List<Pet>> = _pets.asStateFlow()

    private val _allReferencedPets = MutableStateFlow<List<Pet>>(emptyList())
    val allReferencedPets: StateFlow<List<Pet>> = _allReferencedPets.asStateFlow()

    private val _rawPetDtos = MutableStateFlow<List<PetDto>>(emptyList())

    private val _applications = MutableStateFlow<List<AdoptionApplication>>(emptyList())
    val applications: StateFlow<List<AdoptionApplication>> = _applications.asStateFlow()

    private val _rawApplicationDtos = MutableStateFlow<List<AdoptionApplicationDto>>(emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow("All pets")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    init {
        manualRefresh()
        loadUserPreferences()
    }

    private suspend fun resolveUserId(): String? {
        val uid = UserSession.userId
        if (!uid.isNullOrBlank()) {
            return uid
        }

        val accId = UserSession.accountId
        if (!accId.isNullOrBlank()) {
            val userDto = businessRepository.fetchUserByAccountId(accId)
            if (userDto?.userId != null) {
                UserSession.setProfileIds(userDto.userId, UserSession.businessId)
                return userDto.userId
            }
        }
        return null
    }

    private suspend fun checkAndExpireDeadlines(
        appDtos: List<AdoptionApplicationDto>,
        petDtos: List<PetDto>
    ) {
        val now = System.currentTimeMillis()
        for (dto in appDtos) {
            if (dto.applicationStatus == "Approved") {
                val isHandoverDone = AdoptionNoteHelper.extractIsHandoverCompleted(dto.adoptionReason)
                val deadlineMillis = AdoptionNoteHelper.extractPickupDeadlineMillis(dto.adoptionReason)
                if (!isHandoverDone && deadlineMillis != null && now > deadlineMillis) {
                    val applicantMsg = AdoptionNoteHelper.extractApplicantMessage(dto.adoptionReason)
                    val encodedReason = AdoptionNoteHelper.encode(
                        applicantMessage = applicantMsg,
                        shelterNote = "Automatically cancelled: Self-pickup deadline expired."
                    )
                    val updatedDto = dto.copy(
                        applicationStatus = "Rejected",
                        adoptionReason = encodedReason
                    )
                    val res = adoptionRepository.reviewApplication(updatedDto, approve = false)
                    if (res.isSuccess) {
                        adoptionRepository.updateApplication(updatedDto)
                        val petDto = petDtos.find { it.petId == dto.petId }
                        if (petDto != null) {
                            petRepository.updatePet(petDto.copy(adoptionStatus = "Available"))
                        }
                    }
                }
            }
        }
    }

    fun loadUserPreferences() {
        viewModelScope.launch {
            try {
                resolveUserId()
                val pref = preferenceRepository.fetchMyPreference()
                if (pref != null) {
                    val housing = pref.preferredAnimalType ?: "Apartment"
                    val freeHours = pref.minAge?.toInt() ?: 1
                    val exp = pref.preferredBreed?.contains("true") == true
                    _adopterProfile.value = AdopterProfile(
                        housingType = housing,
                        dailyFreeHours = freeHours,
                        hasExperience = exp,
                        hasCompletedQuiz = true
                    )
                    refreshMappedApplicationsScores()
                }
            } catch (e: Exception) {
                Log.e("UserAdoptVM", "loadUserPreferences error: ${e.message}", e)
            }
        }
    }

    private fun refreshMappedApplicationsScores() {
        val currentProfile = _adopterProfile.value
        val updatedApps = _applications.value.map { app ->
            val pet = _allReferencedPets.value.find { it.id == app.petId }
            val appProfile = AdopterProfile(
                housingType = app.housingType,
                dailyFreeHours = currentProfile.dailyFreeHours,
                hasExperience = currentProfile.hasExperience
            )
            val score = if (pet != null) LifestyleCompatibilityMatcher.calculateMatchScore(appProfile, pet) else app.matchScore
            app.copy(
                dailyFreeHours = currentProfile.dailyFreeHours,
                hasExperience = currentProfile.hasExperience,
                matchScore = score
            )
        }
        _applications.value = updatedApps
    }

    fun silentRefresh(context: Context? = null) {
        viewModelScope.launch {
            try {
                val uid = resolveUserId() ?: UserSession.userId ?: ""
                if (context != null && uid.isNotBlank()) {
                    if (_favoritePetIds.value.isEmpty()) {
                        _favoritePetIds.value = NotificationPrefs.getFavoritePetIds(context, uid)
                    }
                    if (_readNotificationAppIds.value.isEmpty()) {
                        _readNotificationAppIds.value = NotificationPrefs.getReadNotificationIds(context, uid)
                    }
                    _hiddenHistoryAppIds.value = NotificationPrefs.getHiddenHistoryAppIds(context, uid)
                }

                val businesses = businessRepository.fetchBusinesses()
                val businessMap = businesses.associateBy { it.businessId }

                val availablePetDtos = petRepository.fetchAvailablePets()
                val appDtos = adoptionRepository.fetchMyApplications()

                val availablePetIds = availablePetDtos.mapNotNull { it.petId }.toSet()
                val appPetIds = appDtos.map { it.petId }.distinct()
                val missingPetIds = appPetIds.filter { !availablePetIds.contains(it) }

                val missingPetDtos = if (missingPetIds.isNotEmpty()) {
                    petRepository.fetchPetsByIds(missingPetIds)
                } else emptyList()

                val allPetDtos = availablePetDtos + missingPetDtos
                _rawPetDtos.value = allPetDtos

                checkAndExpireDeadlines(appDtos, allPetDtos)
                val refreshedAppDtos = adoptionRepository.fetchMyApplications()
                _rawApplicationDtos.value = refreshedAppDtos

                val mappedPets = allPetDtos.map { dto ->
                    val bDto = businessMap[dto.businessId]
                    val sName = bDto?.businessName ?: "PawConnect Shelter"
                    val sAddress = bDto?.businessAddress ?: "Kuala Lumpur, Malaysia"
                    val displayLoc = "$sName • $sAddress"
                    dto.toUIModel(shelterName = sName, shelterAddress = sAddress, location = displayLoc, context = context)
                }
                _allReferencedPets.value = mappedPets
                _pets.value = mappedPets.filter { it.status.equals("Available", ignoreCase = true) }

                val currentProfile = _adopterProfile.value
                val currentHidden = _hiddenHistoryAppIds.value
                val mappedApps = refreshedAppDtos
                    .filter { !currentHidden.contains(it.applicationId) }
                    .map { dto ->
                        val pet = mappedPets.find { it.id == dto.petId }
                        val appProfile = AdopterProfile(
                            housingType = dto.housingType,
                            dailyFreeHours = currentProfile.dailyFreeHours,
                            hasExperience = currentProfile.hasExperience
                        )
                        val score = if (pet != null) LifestyleCompatibilityMatcher.calculateMatchScore(appProfile, pet) else 85
                        dto.toUIModel(
                            matchScore = score,
                            dailyFreeHours = currentProfile.dailyFreeHours,
                            hasExperience = currentProfile.hasExperience
                        )
                    }
                _applications.value = mappedApps
            } catch (e: Exception) {
                Log.e("UserAdoptVM", "silentRefresh error: ${e.message}", e)
            }
        }
    }

    fun manualRefresh(context: Context? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            _isRefreshing.value = true
            try {
                val uid = resolveUserId() ?: UserSession.userId ?: ""
                if (context != null && uid.isNotBlank()) {
                    if (_favoritePetIds.value.isEmpty()) {
                        _favoritePetIds.value = NotificationPrefs.getFavoritePetIds(context, uid)
                    }
                    if (_readNotificationAppIds.value.isEmpty()) {
                        _readNotificationAppIds.value = NotificationPrefs.getReadNotificationIds(context, uid)
                    }
                    _hiddenHistoryAppIds.value = NotificationPrefs.getHiddenHistoryAppIds(context, uid)
                }

                val businesses = businessRepository.fetchBusinesses()
                val businessMap = businesses.associateBy { it.businessId }

                val availablePetDtos = petRepository.fetchAvailablePets()
                val appDtos = adoptionRepository.fetchMyApplications()

                val availablePetIds = availablePetDtos.mapNotNull { it.petId }.toSet()
                val appPetIds = appDtos.map { it.petId }.distinct()
                val missingPetIds = appPetIds.filter { !availablePetIds.contains(it) }

                val missingPetDtos = if (missingPetIds.isNotEmpty()) {
                    petRepository.fetchPetsByIds(missingPetIds)
                } else emptyList()

                val allPetDtos = availablePetDtos + missingPetDtos
                _rawPetDtos.value = allPetDtos

                checkAndExpireDeadlines(appDtos, allPetDtos)
                val refreshedAppDtos = adoptionRepository.fetchMyApplications()
                _rawApplicationDtos.value = refreshedAppDtos

                val mappedPets = allPetDtos.map { dto ->
                    val bDto = businessMap[dto.businessId]
                    val sName = bDto?.businessName ?: "PawConnect Shelter"
                    val sAddress = bDto?.businessAddress ?: "Kuala Lumpur, Malaysia"
                    val displayLoc = "$sName • $sAddress"
                    dto.toUIModel(shelterName = sName, shelterAddress = sAddress, location = displayLoc, context = context)
                }
                _allReferencedPets.value = mappedPets
                _pets.value = mappedPets.filter { it.status.equals("Available", ignoreCase = true) }

                val currentProfile = _adopterProfile.value
                val currentHidden = _hiddenHistoryAppIds.value
                val mappedApps = refreshedAppDtos
                    .filter { !currentHidden.contains(it.applicationId) }
                    .map { dto ->
                        val pet = mappedPets.find { it.id == dto.petId }
                        val appProfile = AdopterProfile(
                            housingType = dto.housingType,
                            dailyFreeHours = currentProfile.dailyFreeHours,
                            hasExperience = currentProfile.hasExperience
                        )
                        val score = if (pet != null) LifestyleCompatibilityMatcher.calculateMatchScore(appProfile, pet) else 85
                        dto.toUIModel(
                            matchScore = score,
                            dailyFreeHours = currentProfile.dailyFreeHours,
                            hasExperience = currentProfile.hasExperience
                        )
                    }
                _applications.value = mappedApps
            } catch (e: Exception) {
                Log.e("UserAdoptVM", "manualRefresh error: ${e.message}", e)
            } finally {
                _isLoading.value = false
                _isRefreshing.value = false
            }
        }
    }

    fun refresh() {
        manualRefresh()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun toggleFavorite(petId: String, context: Context? = null) {
        val newFavs = if (_favoritePetIds.value.contains(petId)) {
            _favoritePetIds.value - petId
        } else {
            _favoritePetIds.value + petId
        }
        _favoritePetIds.value = newFavs
        if (context != null) {
            val uid = UserSession.userId ?: ""
            NotificationPrefs.saveFavoritePetIds(context, uid, newFavs)
        }
    }

    fun markNotificationsAsRead(context: Context? = null) {
        val updatedIds = _applications.value
            .filter { it.status == "Approved" || it.status == "Rejected" }
            .map { it.id }
            .toSet()
        val newRead = _readNotificationAppIds.value + updatedIds
        _readNotificationAppIds.value = newRead
        if (context != null) {
            val uid = UserSession.userId ?: ""
            NotificationPrefs.saveReadNotificationIds(context, uid, newRead)
        }
    }

    fun hideApplicationHistory(appId: String, context: Context? = null) {
        _hiddenHistoryAppIds.value = _hiddenHistoryAppIds.value + appId
        _applications.value = _applications.value.filter { it.id != appId }
        if (context != null) {
            val uid = UserSession.userId ?: ""
            NotificationPrefs.hideHistoryAppId(context, uid, appId)
        }
    }

    fun hasPendingApplication(petId: String): Boolean {
        return _applications.value.any { it.petId == petId && it.status == "Pending" }
    }

    fun updateAdopterProfile(housingType: String, dailyFreeHours: Int, hasExperience: Boolean) {
        _adopterProfile.value = AdopterProfile(
            housingType = housingType,
            dailyFreeHours = dailyFreeHours,
            hasExperience = hasExperience,
            hasCompletedQuiz = true
        )
        refreshMappedApplicationsScores()

        viewModelScope.launch {
            try {
                val uid = resolveUserId() ?: return@launch
                val dto = UserPreferenceDto(
                    userId = uid,
                    preferredAnimalType = housingType,
                    minAge = dailyFreeHours.toDouble(),
                    preferredBreed = "hasExperience:$hasExperience"
                )
                preferenceRepository.savePreference(dto)
            } catch (e: Exception) {
                Log.e("UserAdoptVM", "savePreference error: ${e.message}", e)
            }
        }
    }

    fun submitApplication(
        petId: String,
        applicantName: String,
        contactNo: String,
        notes: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val uid = resolveUserId()
                if (uid.isNullOrBlank()) {
                    val err = "No user profile found for account (id=${UserSession.accountId}). Please log in as a user."
                    onResult(Result.failure(Exception(err)))
                    return@launch
                }

                val currentProfile = _adopterProfile.value
                val dbHousing = when (currentProfile.housingType) {
                    "Apartment" -> "Apartment"
                    "Condo", "Condominium" -> "Condominium"
                    "House with Yard", "Landed House" -> "Landed House"
                    else -> "Others"
                }

                val dto = AdoptionApplicationDto(
                    userId = uid,
                    petId = petId,
                    applicantName = applicantName,
                    contactNo = contactNo,
                    housingType = dbHousing,
                    adoptionReason = notes
                )

                val result = adoptionRepository.submitApplication(dto)
                if (result.isSuccess) {
                    manualRefresh()
                    onResult(Result.success(Unit))
                } else {
                    val errMsg = result.exceptionOrNull()?.message ?: "Failed to submit adoption application."
                    onResult(Result.failure(Exception(errMsg)))
                }
            } catch (e: Exception) {
                Log.e("UserAdoptVM", "submitApplication error: ${e.message}", e)
                val exMsg = e.message ?: "An unexpected error occurred while submitting application."
                onResult(Result.failure(Exception(exMsg)))
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateApplication(
        applicationId: String,
        applicantName: String,
        contactNo: String,
        notes: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val existingDto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
                if (existingDto == null) {
                    onResult(Result.failure(Exception("Application not found.")))
                    return@launch
                }

                val existingShelterNote = AdoptionNoteHelper.extractShelterNote(existingDto.adoptionReason)
                val existingDeadline = AdoptionNoteHelper.extractPickupDeadlineMillis(existingDto.adoptionReason)
                val existingHandover = AdoptionNoteHelper.extractIsHandoverCompleted(existingDto.adoptionReason)

                val updatedReason = AdoptionNoteHelper.encode(
                    applicantMessage = notes,
                    shelterNote = existingShelterNote,
                    pickupDeadlineMillis = existingDeadline,
                    isHandoverCompleted = existingHandover
                )

                val updatedDto = existingDto.copy(
                    applicantName = applicantName,
                    contactNo = contactNo,
                    adoptionReason = updatedReason
                )
                val result = adoptionRepository.updateApplication(updatedDto)
                if (result.isSuccess) {
                    manualRefresh()
                    onResult(Result.success(Unit))
                } else {
                    val errMsg = result.exceptionOrNull()?.message ?: "Failed to update application."
                    onResult(Result.failure(Exception(errMsg)))
                }
            } catch (e: Exception) {
                Log.e("UserAdoptVM", "updateApplication error: ${e.message}", e)
                val exMsg = e.message ?: "An unexpected error occurred while updating application."
                onResult(Result.failure(Exception(exMsg)))
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun withdrawApplication(applicationId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val result = adoptionRepository.withdrawApplication(applicationId)
                if (result.isSuccess) {
                    manualRefresh()
                    onResult(Result.success(Unit))
                } else {
                    val errMsg = result.exceptionOrNull()?.message ?: "Failed to withdraw application."
                    onResult(Result.failure(Exception(errMsg)))
                }
            } catch (e: Exception) {
                Log.e("UserAdoptVM", "withdrawApplication error: ${e.message}", e)
                val exMsg = e.message ?: "An unexpected error occurred while withdrawing application."
                onResult(Result.failure(Exception(exMsg)))
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun getFilteredAndSortedPets(): List<Pair<Pet, Int>> {
        val currentProfile = _adopterProfile.value
        val query = _searchQuery.value.lowercase().trim()
        val filter = _selectedFilter.value
        val favs = _favoritePetIds.value

        val petsWithScores = _pets.value.map { pet ->
            val score = LifestyleCompatibilityMatcher.calculateMatchScore(currentProfile, pet)
            pet to score
        }

        val filtered = petsWithScores.filter { (pet, score) ->
            val effectivePickup = if (pet.useCustomPickup && pet.customPickupAddress.isNotBlank()) {
                pet.customPickupAddress
            } else {
                pet.shelterAddress
            }

            val matchesSearch = query.isEmpty() ||
                    pet.name.lowercase().contains(query) ||
                    pet.breed.lowercase().contains(query) ||
                    pet.location.lowercase().contains(query) ||
                    pet.shelterName.lowercase().contains(query) ||
                    pet.shelterAddress.lowercase().contains(query) ||
                    effectivePickup.lowercase().contains(query)

            val breedLower = pet.breed.lowercase()
            val isDog = breedLower.contains("dog") || breedLower.contains("retriever") || breedLower.contains("bulldog")
            val isCat = breedLower.contains("cat") || breedLower.contains("shorthair")

            val matchesFilter = when (filter) {
                "Dogs" -> isDog
                "Cats" -> isCat
                "Others" -> !isDog && !isCat
                "Saved ♥" -> favs.contains(pet.id)
                "Best Match" -> score >= 80
                else -> true
            }

            matchesSearch && matchesFilter
        }

        return if (filter == "Best Match") {
            filtered.sortedByDescending { it.second }
        } else {
            filtered
        }
    }

    private fun PetDto.toUIModel(
        shelterName: String = "PawConnect Shelter",
        shelterAddress: String = "Kuala Lumpur, Malaysia",
        location: String = "Malaysia",
        context: Context? = null
    ): Pet {
        val pId = petId ?: petName.lowercase()
        val rawDesc = description ?: ""
        val cleanDesc = PickupAddressHelper.extractCleanDescription(rawDesc)
        val cloudPickupAddr = PickupAddressHelper.extractCustomPickupAddress(rawDesc)
        val activityFromMeta = PickupAddressHelper.extractActivityLevel(rawDesc)
        val healthFromMeta = PickupAddressHelper.extractHealthTags(rawDesc)

        val resolvedArea = petArea?.takeIf { it.isNotBlank() } ?: location
        val resolvedPickup = pickupAddress?.takeIf { it.isNotBlank() } ?: cloudPickupAddr

        val activityFromDto = if (vaccinationStatus.startsWith("Activity:")) {
            vaccinationStatus.removePrefix("Activity:").trim()
        } else null
        val activityLevel = activityFromMeta
            ?: activityFromDto
            ?: if (context != null) com.example.pawconnect.business.listings.data.PetPrefs.getActivityLevel(context, pId, "Medium") else "Medium"

        val spaceFromDto = when (size) {
            "Large" -> "House with Yard"
            "Small" -> "Apartment"
            else -> null
        }
        val fallbackSpace = when (size) {
            "Small" -> "Apartment"
            "Large" -> "House with Yard"
            else -> "Apartment"
        }
        val idealSpace = spaceFromDto
            ?: if (context != null) com.example.pawconnect.business.listings.data.PetPrefs.getIdealSpace(context, pId, fallbackSpace) else fallbackSpace

        val rawHealth = healthStatus
        val savedHealth = if (!healthFromMeta.isNullOrBlank() && !healthFromMeta.equals("None", ignoreCase = true) && !healthFromMeta.equals("Healthy", ignoreCase = true)) {
            healthFromMeta
        } else if (rawHealth.isNotBlank() && !rawHealth.equals("Healthy", ignoreCase = true) && !rawHealth.equals("None", ignoreCase = true)) {
            rawHealth
        } else if (context != null) {
            com.example.pawconnect.business.listings.data.PetPrefs.getHealthStatus(context, pId, "")
        } else {
            ""
        }

        return Pet(
            id = petId ?: "",
            businessId = businessId,
            name = petName,
            breed = breed ?: animalType,
            age = age.toInt(),
            gender = gender,
            healthStatus = savedHealth,
            status = adoptionStatus ?: "Available",
            imageUrl = imageUrl ?: "",
            idealSpace = idealSpace,
            activityLevel = activityLevel,
            location = resolvedArea,
            description = cleanDesc,
            shelterName = shelterName,
            shelterAddress = shelterAddress,
            petArea = resolvedArea,
            pickupAddress = resolvedPickup,
            useCustomPickup = !resolvedPickup.isNullOrBlank(),
            customPickupAddress = resolvedPickup ?: ""
        )
    }

    private fun AdoptionApplicationDto.toUIModel(
        matchScore: Int = 85,
        dailyFreeHours: Int = 1,
        hasExperience: Boolean = false
    ): AdoptionApplication {
        return AdoptionApplication(
            id = applicationId ?: "",
            petId = petId,
            userId = userId,
            applicantName = applicantName,
            contactNo = contactNo,
            housingType = housingType,
            dailyFreeHours = dailyFreeHours,
            hasExperience = hasExperience,
            matchScore = matchScore,
            notes = adoptionReason ?: "",
            status = applicationStatus ?: "Pending"
        )
    }
}
