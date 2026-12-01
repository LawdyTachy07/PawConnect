package com.example.pawconnect.business.listings.logic

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
        refresh()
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

    fun refresh() {
        viewModelScope.launch {
            _isLoading.value = true
            _isRefreshing.value = true
            try {
                val bId = resolveBusinessId() ?: UserSession.businessId ?: "B0001"

                // Load My Pets
                val petDtos = petRepository.fetchMyPets(bId)
                _rawPetDtos.value = petDtos
                val mappedPets = petDtos.map { it.toUIModel() }
                _petListings.value = mappedPets

                // Load Incoming Applications
                val appDtos = adoptionRepository.fetchBusinessApplications(bId)
                _rawApplicationDtos.value = appDtos

                // Fetch applicant preferences and compute match score dynamically for each application
                val mappedApps = appDtos.map { dto ->
                    val pet = mappedPets.find { it.id == dto.petId }
                    val pref = preferenceRepository.fetchPreferenceByUserId(dto.userId)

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

                    dto.toUIModel(score, adopterProfile)
                }
                _incomingApplications.value = mappedApps
            } catch (e: Exception) {
                Log.e("BusinessListingsVM", "refresh error: ${e.message}", e)
                _errorMessage.value = e.message
            } finally {
                _isLoading.value = false
                _isRefreshing.value = false
            }
        }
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
                    refresh()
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
        refresh()
    }

    fun updatePet(pet: Pet) {
        refresh()
    }

    fun deletePet(petId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = petRepository.deletePet(petId)
            if (result.isSuccess) {
                refresh()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
            _isLoading.value = false
        }
    }

    fun approveApplication(applicationId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val dto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
            if (dto != null) {
                val result = adoptionRepository.reviewApplication(dto, approve = true)
                if (result.isSuccess) {
                    refresh()
                } else {
                    _errorMessage.value = result.exceptionOrNull()?.message
                }
            }
            _isLoading.value = false
        }
    }

    fun rejectApplication(applicationId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val dto = _rawApplicationDtos.value.find { it.applicationId == applicationId }
            if (dto != null) {
                val result = adoptionRepository.reviewApplication(dto, approve = false)
                if (result.isSuccess) {
                    refresh()
                } else {
                    _errorMessage.value = result.exceptionOrNull()?.message
                }
            }
            _isLoading.value = false
        }
    }

    fun deleteApplication(applicationId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = adoptionRepository.withdrawApplication(applicationId)
            if (result.isSuccess) {
                refresh()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.message
            }
            _isLoading.value = false
        }
    }

    private fun PetDto.toUIModel(): Pet {
        return Pet(
            id = petId ?: "",
            businessId = businessId,
            name = petName,
            breed = breed ?: animalType,
            age = age.toInt(),
            gender = gender,
            healthStatus = "$healthStatus • $vaccinationStatus",
            status = adoptionStatus ?: "Available",
            imageUrl = imageUrl ?: "",
            idealSpace = when (size) {
                "Small" -> "Apartment"
                "Large" -> "House with Yard"
                else -> "Apartment"
            },
            activityLevel = "Medium",
            location = "Malaysia",
            description = description ?: ""
        )
    }

    private fun AdoptionApplicationDto.toUIModel(
        matchScore: Int,
        adopterProfile: AdopterProfile
    ): AdoptionApplication {
        return AdoptionApplication(
            id = applicationId ?: "",
            petId = petId,
            userId = userId,
            applicantName = applicantName,
            contactNo = contactNo,
            housingType = adopterProfile.housingType,
            dailyFreeHours = adopterProfile.dailyFreeHours,
            hasExperience = adopterProfile.hasExperience,
            matchScore = matchScore,
            notes = adoptionReason,
            status = applicationStatus ?: "Pending"
        )
    }
}
