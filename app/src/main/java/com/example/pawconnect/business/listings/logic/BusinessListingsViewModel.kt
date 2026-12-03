package com.example.pawconnect.business.listings.logic

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.business.listings.data.PetPrefs
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.remote.dto.AdoptionApplicationDto
import com.example.pawconnect.data.remote.dto.PetDto
import com.example.pawconnect.data.repository.AdoptionRepository
import com.example.pawconnect.data.repository.BusinessRepository
import com.example.pawconnect.data.repository.PetRepository
import com.example.pawconnect.data.repository.PreferenceRepository
import com.example.pawconnect.user.adopt.data.AdopterProfile
import com.example.pawconnect.user.adopt.data.AdoptionApplication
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

    fun silentRefresh(context: Context? = null) {
        viewModelScope.launch {
            try {
                val bId = resolveBusinessId() ?: UserSession.businessId ?: return@launch
                val busDto = businessRepository.fetchBusinessById(bId)
                val busAddress = busDto?.businessAddress ?: "Malaysia"

                // Load My Pets
                val petDtos = petRepository.fetchMyPets(bId)
                _rawPetDtos.value = petDtos
                val mappedPets = petDtos.map { it.toUIModel(busAddress, context) }
                _petListings.value = mappedPets

                // Load Incoming Applications
                val appDtos = adoptionRepository.fetchBusinessApplications(bId)
                _rawApplicationDtos.value = appDtos

                // Fetch applicant preferences & cloud user profile details
                val mappedApps = appDtos.map { dto ->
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

                // Load My Pets
                val petDtos = petRepository.fetchMyPets(bId)
                _rawPetDtos.value = petDtos
                val mappedPets = petDtos.map { it.toUIModel(busAddress, context) }
                _petListings.value = mappedPets

                // Load Incoming Applications
                val appDtos = adoptionRepository.fetchBusinessApplications(bId)
                _rawApplicationDtos.value = appDtos

                // Fetch applicant preferences & cloud user profile details
                val mappedApps = appDtos.map { dto ->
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

                // Require photo when adding a new pet
                if (pet.id.isBlank() && finalImageUrl.isBlank()) {
                    val photoErr = "Pet photo is required."
                    _errorMessage.value = photoErr
                    onResult(Result.failure(Exception(photoErr)))
                    return@launch
                }

                // Upload image if it is a local content:// or file:// URI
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

                val dto = PetDto(
                    petId = pet.id.takeIf { !it.isNullOrBlank() },
                    businessId = bId,
                    petName = pet.name,
                    animalType = animalType,
                    breed = pet.breed,
                    age = pet.age.toDouble(),
                    gender = pet.gender.ifBlank { "Male" },
                    size = size,
                    healthStatus = "Healthy",
                    vaccinationStatus = "Fully Vaccinated",
                    description = pet.description.trim().ifBlank { null },
                    imageUrl = finalImageUrl.ifBlank { null },
                    adoptionStatus = pet.status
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
                // Automatically clean up / withdraw active applications for this pet
                val petApps = _rawApplicationDtos.value.filter { it.petId == petId }
                for (app in petApps) {
                    if (app.applicationId != null) {
                        adoptionRepository.withdrawApplication(app.applicationId)
                    }
                }

                val result = petRepository.deletePet(petId)
                if (result.isSuccess) {
                    manualRefresh()
                } else {
                    _errorMessage.value = result.exceptionOrNull()?.message ?: "Failed to delete pet."
                }
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "deletePet error: ${e.message}", e)
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun approveApplication(applicationId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val appDto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
                if (appDto != null) {
                    // 1. Approve selected application
                    val reviewRes = adoptionRepository.reviewApplication(appDto, approve = true)

                    if (reviewRes.isSuccess) {
                        // 2. Automatically update corresponding pet in Supabase "pets" to "Adopted"
                        val petDto = _rawPetDtos.value.find { it.petId == appDto.petId }
                        if (petDto != null) {
                            petRepository.updatePet(petDto.copy(adoptionStatus = "Adopted"))
                        }

                        // 3. Automatically reject competing pending applications for the same pet
                        val competingApps = _rawApplicationDtos.value.filter {
                            it.petId == appDto.petId && it.applicationId != applicationId && (it.applicationStatus == "Pending" || it.applicationStatus == null)
                        }
                        for (competing in competingApps) {
                            val rejectedDto = competing.copy(
                                adoptionReason = "Another applicant has been selected for this pet."
                            )
                            adoptionRepository.reviewApplication(rejectedDto, approve = false)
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

    fun rejectApplication(applicationId: String, reason: String = "") {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val dto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
                if (dto != null) {
                    val updatedReason = if (reason.isNotBlank()) reason else dto.adoptionReason
                    val updatedDto = dto.copy(adoptionReason = updatedReason)
                    val result = adoptionRepository.reviewApplication(updatedDto, approve = false)
                    if (result.isSuccess) {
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
        val defaultHealth = "$healthStatus • $vaccinationStatus"
        val savedHealth = if (context != null) PetPrefs.getHealthStatus(context, pId, defaultHealth) else defaultHealth
        val savedSpace = if (context != null) PetPrefs.getIdealSpace(context, pId, when (size) {
            "Small" -> "Apartment"
            "Large" -> "House with Yard"
            else -> "Apartment"
        }) else when (size) {
            "Small" -> "Apartment"
            "Large" -> "House with Yard"
            else -> "Apartment"
        }
        val savedActivity = if (context != null) PetPrefs.getActivityLevel(context, pId, "Medium") else "Medium"
        val savedDesc = if (context != null) PetPrefs.getDescription(context, pId, description ?: "") else (description ?: "")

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
            location = businessAddress,
            description = savedDesc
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
            notes = adoptionReason,
            status = applicationStatus ?: "Pending"
        )
    }
}
