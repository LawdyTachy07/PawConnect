package com.example.pawconnect

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.UserManagement.data.UserProfile
import com.example.pawconnect.UserManagement.logic.AuthViewModel
import com.example.pawconnect.UserManagement.ui.LoginScreen
import com.example.pawconnect.UserManagement.ui.ProfileScreen
import com.example.pawconnect.UserManagement.ui.RegisterScreen
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.data.repository.AdoptionRepository
import com.example.pawconnect.data.repository.PetRepository
import com.example.pawconnect.ui.components.PawConnectBottomBar
import com.example.pawconnect.ui.components.PawConnectTopAppBar
import com.example.pawconnect.ui.theme.PawConnectTheme
import com.example.pawconnect.user.adopt.data.AdoptionNoteHelper
import com.example.pawconnect.user.adopt.data.NotificationPrefs
import com.example.pawconnect.user.product.logic.UserProductViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// Import User Screens
import com.example.pawconnect.user.adopt.ui.UserAdoptScreen
import com.example.pawconnect.user.product.ui.UserShopRoute
import com.example.pawconnect.user.book.ui.UserBookScreen

// Import Business Screens
import com.example.pawconnect.business.overview.ui.BusinessOverviewRoute
import com.example.pawconnect.business.listings.ui.BusinessListingsHubScreen
import com.example.pawconnect.business.order.ui.BusinessOrdersRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PawConnectNotificationHelper.createNotificationChannel(this)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        }

        // Lifecycle-aware OS-level background notification & deadline auto-expiry polling loop
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val adoptionRepo = AdoptionRepository()
                val petRepo = PetRepository()
                var isInitialLoad = true

                while (isActive) {
                    val uid = UserSession.userId
                    if (!uid.isNullOrBlank()) {
                        try {
                            val appDtos = adoptionRepo.fetchMyApplications()
                            val petDtos = petRepo.fetchAvailablePets()

                            // Auto-expiry check for approved applications past their deadline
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
                                        val res = adoptionRepo.reviewApplication(updatedDto, approve = false)
                                        if (res.isSuccess) {
                                            val pet = petDtos.find { it.petId == dto.petId }
                                            if (pet != null) {
                                                petRepo.updatePet(pet.copy(adoptionStatus = "Available"))
                                            }
                                        }
                                    }
                                }
                            }

                            // Fetch updated applications after auto-expiry checks
                            val refreshedAppDtos = adoptionRepo.fetchMyApplications()
                            val seenKeys = NotificationPrefs.getSeenBannerKeys(this@MainActivity)

                            for (dto in refreshedAppDtos) {
                                val status = dto.applicationStatus ?: "Pending"
                                if (status == "Approved" || status == "Rejected") {
                                    val key = "${dto.applicationId}_$status"
                                    if (isInitialLoad) {
                                        NotificationPrefs.markBannerSeen(this@MainActivity, key)
                                    } else if (!seenKeys.contains(key)) {
                                        NotificationPrefs.markBannerSeen(this@MainActivity, key)
                                        val pet = petDtos.find { it.petId == dto.petId }
                                        val petName = pet?.petName ?: "Rescued Pet"
                                        PawConnectNotificationHelper.showAdoptionStatusNotification(
                                            this@MainActivity,
                                            (dto.applicationId ?: key).hashCode(),
                                            petName,
                                            status
                                        )
                                    }
                                }
                            }
                            isInitialLoad = false
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Background notification polling error: ${e.message}")
                        }
                    } else {
                        isInitialLoad = true
                    }
                    delay(5000L)
                }
            }
        }

        setContent {
            PawConnectTheme(darkTheme = false) {
                val authViewModel: AuthViewModel = viewModel()
                val authState by authViewModel.uiState.collectAsState()
                var registerRole by rememberSaveable { mutableStateOf<String?>(null) }

                // One set of ViewModels per logged-in account (#2): when the account changes or
                // logs out, the old account's ViewModels (cart, bookings, applications...) are cleared.
                val sessionScope: SessionScopeViewModel = viewModel()

                val currentUser = authState.currentUser
                if (currentUser == null) {
                    LaunchedEffect(Unit) { sessionScope.clearSession() }
                    val targetRole = registerRole
                    if (targetRole != null) {
                        RegisterScreen(
                            authViewModel = authViewModel,
                            initialRole = targetRole,
                            onNavigateBack = { registerRole = null },
                            onRegisterSuccess = { registerRole = null }
                        )
                    } else {
                        LoginScreen(
                            authViewModel = authViewModel,
                            onNavigateToRegister = { role -> registerRole = role },
                            onLoginSuccess = { }
                        )
                    }
                } else {
                    val sessionOwner = remember(currentUser.id) { sessionScope.ownerFor(currentUser.id) }
                    CompositionLocalProvider(LocalViewModelStoreOwner provides sessionOwner) {
                        PawConnectMainShell(
                            currentUser = currentUser,
                            authViewModel = authViewModel
                        )
                    }
                }
            }
        }
    }
}

/**
 * Keeps the ViewModels of the screens after login in a store that belongs to ONE account (#2).
 * Without it every screen's ViewModel lived as long as the Activity, so after logging out and in
 * as someone else the new account still saw the previous account's data until a refresh.
 * Lives in the Activity's ViewModelStore itself, so the store survives screen rotation.
 */
class SessionScopeViewModel : ViewModel() {
    private var accountId: String? = null
    private var store: ViewModelStore? = null

    /** The ViewModel owner for this account; a different account gets a fresh, empty store. */
    fun ownerFor(id: String): ViewModelStoreOwner {
        val current = store
        val activeStore = if (current != null && accountId == id) current else {
            current?.clear()
            ViewModelStore().also { store = it; accountId = id }
        }
        return object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = activeStore
        }
    }

    /** Logout: clears every ViewModel of the account that just left. */
    fun clearSession() {
        store?.clear()
        store = null
        accountId = null
    }

    override fun onCleared() = clearSession()
}

@Composable
fun PawConnectMainShell(
    currentUser: UserProfile,
    authViewModel: AuthViewModel
) {
    // Automatically set mode based on authenticated user's role ("business" vs "user")
    val isBusinessRole = currentUser.role == "business"

    // Track currently selected bottom tab index (0 to 3) preserved across rotation
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val userProductViewModel: UserProductViewModel = viewModel() // Module 5: shop + cart (kept when switching tabs)

    // True while a full-screen Add / Edit form is open: hides the top bar and bottom bar
    var hideAppChrome by rememberSaveable { mutableStateOf(false) }

    // Compute initials from user's full name or organization name
    val initials = remember(currentUser.fullName, currentUser.organizationName) {
        val sourceName = if (isBusinessRole && !currentUser.organizationName.isNullOrBlank()) {
            currentUser.organizationName
        } else {
            currentUser.fullName
        }
        sourceName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "PC" }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (!hideAppChrome) {
                PawConnectTopAppBar(
                    subtitle = if (isBusinessRole) {
                        currentUser.organizationName ?: currentUser.fullName
                    } else {
                        currentUser.fullName
                    },
                    initials = initials,
                    onProfileClick = {
                        selectedTabIndex = 3
                    }
                )
            }
        },
        bottomBar = {
            if (!hideAppChrome) {
                PawConnectBottomBar(
                    isBusiness = isBusinessRole,
                    selectedIndex = selectedTabIndex,
                    onItemSelected = { index ->
                        selectedTabIndex = index
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            if (isBusinessRole) {
                // BUSINESS SCREENS
                when (selectedTabIndex) {
                    0 -> BusinessOverviewRoute(
                        onOpenListings = { selectedTabIndex = 1 },
                        onOpenOrders = { selectedTabIndex = 2 }
                    )
                    1 -> BusinessListingsHubScreen(
                        onViewOrderClick = { selectedTabIndex = 2 },
                        onEditorOpenChange = { isOpen -> hideAppChrome = isOpen }
                    )
                    2 -> BusinessOrdersRoute()
                    3 -> ProfileScreen(
                        authViewModel = authViewModel,
                        onLoggedOut = { }
                    )
                }
            } else {
                // USER SCREENS
                when (selectedTabIndex) {
                    0 -> UserAdoptScreen(currentUserName = currentUser.fullName)
                    1 -> UserShopRoute(
                        shopViewModel = userProductViewModel,
                        onProfileClick = {
                            selectedTabIndex = 3
                        },
                        onBottomItemSelected = { index ->
                            selectedTabIndex = index
                        },
                        showAppChrome = false
                    )
                    2 -> UserBookScreen(onProfileClick = { selectedTabIndex = 3 })
                    3 -> ProfileScreen(
                        authViewModel = authViewModel,
                        onLoggedOut = { }
                    )
                }
            }
        }
    }
}
