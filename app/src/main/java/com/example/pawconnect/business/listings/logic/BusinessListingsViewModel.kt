package com.example.pawconnect.business.listings.logic

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.business.listings.data.PetLocationData
import com.example.pawconnect.business.listings.data.PetPrefs
import com.example.pawconnect.business.listings.data.PickupAddressHelper
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AdoptionApplicationDto
import com.example.pawconnect.data.remote.dto.PetDto
import com.example.pawconnect.data.repository.AdoptionRepository
import com.example.pawconnect.data.repository.BusinessRepository
import com.example.pawconnect.data.repository.PetRepository
import com.example.pawconnect.data.repository.PreferenceRepository
import com.example.pawconnect.user.adopt.data.AdopterProfile
import com.example.pawconnect.user.adopt.data.AdoptionApplication
import com.example.pawconnect.user.adopt.data.AdoptionNoteHelper
import com.example.pawconnect.user.adopt.data.Pet
import com.example.pawconnect.user.adopt.logic.LifestyleCompatibilityMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for Business Pet Listing Management and Adoption Application Review connected to Supabase.
 */
class BusinessListingsViewModel(
    private val petRepository: PetRepository = PetRepository(),
    private val adoptionRepository: AdoptionRepository = AdoptionRepository(),
    private val businessRepository: BusinessRepository = BusinessRepository(),
    private val preferenceRepository: PreferenceRepository = PreferenceRepository()
) : ViewModel() {

    private val _petListings = MutableStateFlow<List<Pet>>(emptyList())
    val petListings: StateFlow<List<Pet>> = _petListings.asStateFlow()

    private val _rawPetDtos = MutableStateFlow<List<PetDto>>(emptyList())

    private val _incomingApplications = MutableStateFlow<List<AdoptionApplication>>(emptyList())
    val incomingApplications: StateFlow<List<AdoptionApplication>> = _incomingApplications.asStateFlow()

    private val _rawApplicationDtos = MutableStateFlow<List<AdoptionApplicationDto>>(emptyList())

    private val _shelterState = MutableStateFlow("Selangor")
    val shelterState: StateFlow<String> = _shelterState.asStateFlow()

    private val _shelterCity = MutableStateFlow("Petaling Jaya")
    val shelterCity: StateFlow<String> = _shelterCity.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    init {
        manualRefresh()
    }

    private suspend fun resolveBusinessId(): String? {
        val bId = UserSession.businessId
        if (!bId.isNullOrBlank()) {
            return bId
        }

        val accId = UserSession.accountId
        if (!accId.isNullOrBlank()) {
            val busDto = businessRepository.fetchBusinessByAccountId(accId)
            if (busDto?.businessId != null) {
                UserSession.setProfileIds(UserSession.userId, busDto.businessId)
                return busDto.businessId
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

    fun silentRefresh(context: Context? = null) {
        viewModelScope.launch {
            try {
                val bId = resolveBusinessId() ?: UserSession.businessId ?: return@launch
                val busDto = businessRepository.fetchBusinessById(bId)
                val busAddress = busDto?.businessAddress ?: "Malaysia"

                val (sState, sCity) = PetLocationData.resolveShelterStateAndCity(busAddress)
                _shelterState.value = sState
                _shelterCity.value = sCity

                val petDtos = petRepository.fetchMyPets(bId)
                _rawPetDtos.value = petDtos
                val mappedPets = petDtos.map { it.toUIModel(busAddress, context) }
                _petListings.value = mappedPets

                val appDtos = adoptionRepository.fetchBusinessApplications(bId)
                checkAndExpireDeadlines(appDtos, petDtos)
                val refreshedAppDtos = adoptionRepository.fetchBusinessApplications(bId)
                _rawApplicationDtos.value = refreshedAppDtos

                val mappedApps = refreshedAppDtos.map { dto ->
                    val pet = mappedPets.find { it.id == dto.petId }
                    val pref = preferenceRepository.fetchPreferenceByUserId(dto.userId)
                    val userDto = businessRepository.fetchUserById(dto.userId)
                    val accDto = if (userDto?.accountId != null) businessRepository.fetchAccountById(userDto.accountId) else null

                    val adopterProfile = if (pref != null) {
                        val housing = pref.preferredAnimalType ?: dto.housingType
                        val freeHours = pref.minAge?.toInt() ?: 1
                        val exp = pref.preferredBreed?.contains("true") == true
                        AdopterProfile(
                            housingType = housing,
                            dailyFreeHours = freeHours,
                            hasExperience = exp,
                            hasCompletedQuiz = true
                        )
                    } else {
                        AdopterProfile(
                            housingType = dto.housingType,
                            dailyFreeHours = 1,
                            hasExperience = false,
                            hasCompletedQuiz = false
                        )
                    }

                    val score = if (pet != null) {
                        LifestyleCompatibilityMatcher.calculateMatchScore(adopterProfile, pet)
                    } else {
                        85
                    }

                    val email = accDto?.email ?: ""
                    val addr = userDto?.address ?: ""

                    dto.toUIModel(score, adopterProfile, email, addr)
                }
                _incomingApplications.value = mappedApps
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "silentRefresh error: ${e.message}", e)
            }
        }
    }

    fun manualRefresh(context: Context? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            _isRefreshing.value = true
            try {
                val bId = resolveBusinessId() ?: UserSession.businessId ?: return@launch
                val busDto = businessRepository.fetchBusinessById(bId)
                val busAddress = busDto?.businessAddress ?: "Malaysia"

                val (sState, sCity) = PetLocationData.resolveShelterStateAndCity(busAddress)
                _shelterState.value = sState
                _shelterCity.value = sCity

                val petDtos = petRepository.fetchMyPets(bId)
                _rawPetDtos.value = petDtos
                val mappedPets = petDtos.map { it.toUIModel(busAddress, context) }
                _petListings.value = mappedPets

                val appDtos = adoptionRepository.fetchBusinessApplications(bId)
                checkAndExpireDeadlines(appDtos, petDtos)
                val refreshedAppDtos = adoptionRepository.fetchBusinessApplications(bId)
                _rawApplicationDtos.value = refreshedAppDtos

                val mappedApps = refreshedAppDtos.map { dto ->
                    val pet = mappedPets.find { it.id == dto.petId }
                    val pref = preferenceRepository.fetchPreferenceByUserId(dto.userId)
                    val userDto = businessRepository.fetchUserById(dto.userId)
                    val accDto = if (userDto?.accountId != null) businessRepository.fetchAccountById(userDto.accountId) else null

                    val adopterProfile = if (pref != null) {
                        val housing = pref.preferredAnimalType ?: dto.housingType
                        val freeHours = pref.minAge?.toInt() ?: 1
                        val exp = pref.preferredBreed?.contains("true") == true
                        AdopterProfile(
                            housingType = housing,
                            dailyFreeHours = freeHours,
                            hasExperience = exp,
                            hasCompletedQuiz = true
                        )
                    } else {
                        AdopterProfile(
                            housingType = dto.housingType,
                            dailyFreeHours = 1,
                            hasExperience = false,
                            hasCompletedQuiz = false
                        )
                    }

                    val score = if (pet != null) {
                        LifestyleCompatibilityMatcher.calculateMatchScore(adopterProfile, pet)
                    } else {
                        85
                    }

                    val email = accDto?.email ?: ""
                    val addr = userDto?.address ?: ""

                    dto.toUIModel(score, adopterProfile, email, addr)
                }
                _incomingApplications.value = mappedApps
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "manualRefresh error: ${e.message}", e)
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
                _isRefreshing.value = false
            }
        }
    }

    fun refresh() {
        manualRefresh()
    }

    fun savePetFromUI(pet: Pet, context: Context, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val bId = resolveBusinessId()
                if (bId.isNullOrBlank()) {
                    val err = "No business profile found for this account (account_id=${UserSession.accountId}). Please log in or register as a Business."
                    _errorMessage.value = err
                    onResult(Result.failure(Exception(err)))
                    return@launch
                }

                var finalImageUrl = pet.imageUrl

                if (pet.id.isBlank() && finalImageUrl.isBlank()) {
                    val photoErr = "Pet photo is required."
                    _errorMessage.value = photoErr
                    onResult(Result.failure(Exception(photoErr)))
                    return@launch
                }

                if (finalImageUrl.startsWith("content://") || finalImageUrl.startsWith("file://")) {
                    val uri = Uri.parse(finalImageUrl)
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.isNotEmpty()) {
                        val uploadResult = petRepository.uploadPetImage(bytes)
                        if (uploadResult.isSuccess) {
                            finalImageUrl = uploadResult.getOrNull() ?: finalImageUrl
                        } else {
                            val uploadErr = uploadResult.exceptionOrNull()?.message ?: "Failed to upload pet photo to Supabase Storage."
                            _errorMessage.value = uploadErr
                            onResult(Result.failure(Exception(uploadErr)))
                            return@launch
                        }
                    }
                }

                val animalType = when {
                    pet.breed.contains("Cat", ignoreCase = true) -> "Cat"
                    pet.breed.contains("Dog", ignoreCase = true) -> "Dog"
                    pet.breed.contains("Rabbit", ignoreCase = true) -> "Rabbit"
                    pet.breed.contains("Bird", ignoreCase = true) -> "Bird"
                    pet.breed.contains("Hamster", ignoreCase = true) -> "Hamster"
                    else -> "Other"
                }

                val size = when (pet.idealSpace) {
                    "House with Yard" -> "Large"
                    "Apartment" -> "Small"
                    else -> "Medium"
                }

                val finalPickup = if (pet.useCustomPickup && pet.customPickupAddress.isNotBlank()) {
                    pet.customPickupAddress.trim()
                } else {
                    null
                }

                val areaString = pet.petArea?.takeIf { it.isNotBlank() } ?: pet.location.takeIf { it.isNotBlank() }

                val bio = pet.description.trim()
                val metaSuffix = "[META]: activity=${pet.activityLevel}|health=${pet.healthStatus}"
                val fullDesc = if (bio.isNotBlank()) "$bio\n$metaSuffix" else metaSuffix

                val vacStatus = if (pet.healthStatus.contains("Vaccinated", ignoreCase = true)) {
                    "Fully Vaccinated"
                } else {
                    "Not Vaccinated"
                }

                val metaTag = "[META]: activity=${pet.activityLevel}|health=${pet.healthStatus}"
                val cleanBio = pet.description.trim()
                val encodedDescription = if (cleanBio.isNotBlank()) "$cleanBio\n$metaTag" else metaTag

                val dto = PetDto(
                    petId = pet.id.takeIf { !it.isNullOrBlank() },
                    businessId = bId,
                    petName = pet.name,
                    animalType = animalType,
                    breed = pet.breed,
                    age = pet.age.toDouble(),
                    gender = genderValidation(pet.gender),
                    size = size,
                    healthStatus = "Healthy",
                    vaccinationStatus = if (pet.healthStatus.contains("Vaccinated", ignoreCase = true)) "Fully Vaccinated" else "Not Vaccinated",
                    description = encodedDescription,
                    imageUrl = finalImageUrl.ifBlank { null },
                    adoptionStatus = pet.status,
                    petArea = areaString,
                    pickupAddress = finalPickup
                )

                val result = if (pet.id.isBlank()) {
                    petRepository.addPet(dto)
                } else {
                    petRepository.updatePet(dto)
                }

                if (result.isSuccess) {
                    manualRefresh(context)
                    onResult(Result.success(Unit))
                } else {
                    val saveErr = result.exceptionOrNull()?.message ?: "Failed to save pet listing to Supabase database."
                    _errorMessage.value = saveErr
                    onResult(Result.failure(Exception(saveErr)))
                }
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "savePetFromUI error: ${e.message}", e)
                val exMsg = e.message ?: "An unexpected error occurred while saving pet."
                _errorMessage.value = exMsg
                onResult(Result.failure(Exception(exMsg)))
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun genderValidation(gender: String): String {
        return if (gender.contains("Female", ignoreCase = true)) "Female" else "Male"
    }

    fun addPet(pet: Pet) {
        manualRefresh()
    }

    fun updatePet(pet: Pet) {
        manualRefresh()
    }

    fun deletePet(petId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val firstAttempt = petRepository.deletePet(petId)
                if (firstAttempt.isSuccess) {
                    manualRefresh()
                } else {
                    val err = firstAttempt.exceptionOrNull()
                    val petApps = _rawApplicationDtos.value.filter { it.petId == petId }
                    for (app in petApps) {
                        if (app.applicationId != null) {
                            adoptionRepository.withdrawApplication(app.applicationId)
                        }
                    }
                    val retryAttempt = petRepository.deletePet(petId)
                    if (retryAttempt.isSuccess) {
                        manualRefresh()
                    } else {
                        _errorMessage.value = retryAttempt.exceptionOrNull()?.message ?: err?.message ?: "Failed to delete pet."
                    }
                }
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "deletePet error: ${e.message}", e)
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun approveApplication(
        applicationId: String,
        pickupDeadlineHours: Int = 48,
        note: String = ""
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val appDto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
                if (appDto != null) {
                    val applicantMsg = AdoptionNoteHelper.extractApplicantMessage(appDto.adoptionReason)
                    val deadlineMillis = System.currentTimeMillis() + (pickupDeadlineHours * 3600_000L)
                    val encodedReason = AdoptionNoteHelper.encode(
                        applicantMessage = applicantMsg,
                        shelterNote = note.ifBlank { null },
                        pickupDeadlineMillis = deadlineMillis,
                        isHandoverCompleted = false
                    )

                    val updatedAppDto = appDto.copy(
                        applicationStatus = "Approved",
                        adoptionReason = encodedReason
                    )

                    val reviewRes = adoptionRepository.reviewApplication(updatedAppDto, approve = true)

                    if (reviewRes.isSuccess) {
                        adoptionRepository.updateApplication(updatedAppDto)
                        val petDto = _rawPetDtos.value.find { it.petId == appDto.petId }
                        if (petDto != null) {
                            petRepository.updatePet(petDto.copy(adoptionStatus = "Adopted"))
                        }

                        val competingApps = _rawApplicationDtos.value.filter {
                            it.petId == appDto.petId && it.applicationId != applicationId && (it.applicationStatus == "Pending" || it.applicationStatus == null)
                        }
                        for (competing in competingApps) {
                            val competingApplicantMsg = AdoptionNoteHelper.extractApplicantMessage(competing.adoptionReason)
                            val competingReason = AdoptionNoteHelper.encode(
                                applicantMessage = competingApplicantMsg,
                                shelterNote = "Another applicant has been selected for this pet."
                            )
                            val rejectedDto = competing.copy(
                                applicationStatus = "Rejected",
                                adoptionReason = competingReason
                            )
                            val compRes = adoptionRepository.reviewApplication(rejectedDto, approve = false)
                            if (compRes.isSuccess) {
                                adoptionRepository.updateApplication(rejectedDto)
                            }
                        }

                        manualRefresh()
                    } else {
                        _errorMessage.value = reviewRes.exceptionOrNull()?.message ?: "Failed to approve application."
                    }
                }
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "approveApplication error: ${e.message}", e)
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun confirmHandover(applicationId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val appDto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
                if (appDto != null) {
                    val applicantMsg = AdoptionNoteHelper.extractApplicantMessage(appDto.adoptionReason)
                    val shelterNote = AdoptionNoteHelper.extractShelterNote(appDto.adoptionReason)
                    val deadlineMillis = AdoptionNoteHelper.extractPickupDeadlineMillis(appDto.adoptionReason)

                    val encodedReason = AdoptionNoteHelper.encode(
                        applicantMessage = applicantMsg,
                        shelterNote = shelterNote,
                        pickupDeadlineMillis = deadlineMillis,
                        isHandoverCompleted = true
                    )

                    val updatedDto = appDto.copy(adoptionReason = encodedReason)
                    val result = adoptionRepository.updateApplication(updatedDto)
                    if (result.isSuccess) {
                        manualRefresh()
                    } else {
                        _errorMessage.value = result.exceptionOrNull()?.message ?: "Failed to confirm handover."
                    }
                }
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "confirmHandover error: ${e.message}", e)
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun cancelApprovedNoShow(applicationId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val appDto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
                if (appDto != null) {
                    val applicantMsg = AdoptionNoteHelper.extractApplicantMessage(appDto.adoptionReason)
                    val encodedReason = AdoptionNoteHelper.encode(
                        applicantMessage = applicantMsg,
                        shelterNote = "Cancelled due to self-pickup no-show."
                    )

                    val updatedDto = appDto.copy(
                        applicationStatus = "Rejected",
                        adoptionReason = encodedReason
                    )

                    val reviewRes = adoptionRepository.reviewApplication(updatedDto, approve = false)
                    if (reviewRes.isSuccess) {
                        adoptionRepository.updateApplication(updatedDto)
                        petRepository.updateAdoptionStatus(appDto.petId, "Available")
                        manualRefresh()
                    } else {
                        _errorMessage.value = reviewRes.exceptionOrNull()?.message ?: "Failed to cancel adoption."
                    }
                }
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "cancelApprovedNoShow error: ${e.message}", e)
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun rejectApplication(applicationId: String, reason: String = "") {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val dto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
                if (dto != null) {
                    val applicantMsg = AdoptionNoteHelper.extractApplicantMessage(dto.adoptionReason)
                    val encodedReason = AdoptionNoteHelper.encode(applicantMsg, reason.ifBlank { null })
                    val updatedDto = dto.copy(adoptionReason = encodedReason)
                    val result = adoptionRepository.reviewApplication(updatedDto, approve = false)
                    if (result.isSuccess) {
                        adoptionRepository.updateApplication(updatedDto)
                        manualRefresh()
                    } else {
                        _errorMessage.value = result.exceptionOrNull()?.message ?: "Failed to reject application."
                    }
                }
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "rejectApplication error: ${e.message}", e)
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deleteApplication(applicationId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = adoptionRepository.withdrawApplication(applicationId)
            if (result.isSuccess) {
                manualRefresh()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
            _isLoading.value = false
        }
    }

    private fun PetDto.toUIModel(businessAddress: String = "Malaysia", context: Context? = null): Pet {
        val pId = petId ?: petName.lowercase()
        val rawDesc = description ?: ""
        val cleanDesc = PickupAddressHelper.extractCleanDescription(rawDesc)
        val activityFromMeta = PickupAddressHelper.extractActivityLevel(rawDesc)
        val healthFromMeta = PickupAddressHelper.extractHealthTags(rawDesc)

        val activityFromDto = if (vaccinationStatus.startsWith("Activity:")) {
            vaccinationStatus.removePrefix("Activity:").trim()
        } else null
        val savedActivity = activityFromMeta
            ?: activityFromDto
            ?: if (context != null) PetPrefs.getActivityLevel(context, pId, "Medium") else "Medium"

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
        val savedSpace = spaceFromDto
            ?: if (context != null) PetPrefs.getIdealSpace(context, pId, fallbackSpace) else fallbackSpace

        val rawHealth = healthStatus
        val savedHealth = if (!healthFromMeta.isNullOrBlank() && !healthFromMeta.equals("None", ignoreCase = true) && !healthFromMeta.equals("Healthy", ignoreCase = true)) {
            healthFromMeta
        } else if (rawHealth.isNotBlank() && !rawHealth.equals("Healthy", ignoreCase = true) && !rawHealth.equals("None", ignoreCase = true)) {
            rawHealth
        } else if (context != null) {
            PetPrefs.getHealthStatus(context, pId, "")
        } else {
            ""
        }

        val (sState, sCity) = PetLocationData.resolveShelterStateAndCity(businessAddress)
        val fallbackArea = "$sCity, $sState"

        val resolvedArea = petArea?.takeIf { it.isNotBlank() }
            ?: if (context != null) PetPrefs.getLocation(context, pId, "") else ""
        val finalArea = if (!resolvedArea.isNullOrBlank()) resolvedArea else fallbackArea

        val resolvedPickup = pickupAddress?.takeIf { it.isNotBlank() }
            ?: if (context != null) PetPrefs.getCustomPickupAddress(context, pId, "") else null

        val useCustomPickup = !resolvedPickup.isNullOrBlank()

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
            idealSpace = savedSpace,
            activityLevel = savedActivity,
            location = finalArea,
            description = cleanDesc,
            shelterName = "PawConnect Shelter",
            shelterAddress = businessAddress,
            petArea = finalArea,
            pickupAddress = resolvedPickup,
            useCustomPickup = useCustomPickup,
            customPickupAddress = resolvedPickup ?: ""
        )
    }

    private fun AdoptionApplicationDto.toUIModel(
        matchScore: Int,
        adopterProfile: AdopterProfile,
        applicantEmail: String = "",
        applicantAddress: String = ""
    ): AdoptionApplication {
        return AdoptionApplication(
            id = applicationId ?: "",
            petId = petId,
            userId = userId,
            applicantName = applicantName,
            contactNo = contactNo,
            applicantEmail = applicantEmail,
            applicantAddress = applicantAddress,
            housingType = adopterProfile.housingType,
            dailyFreeHours = adopterProfile.dailyFreeHours,
            hasExperience = adopterProfile.hasExperience,
            matchScore = matchScore,
            notes = adoptionReason ?: "",
            status = applicationStatus ?: "Pending"
        )
    }
}
