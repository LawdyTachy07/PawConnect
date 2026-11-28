package com.example.pawconnect

import android.os.Bundle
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.UserManagement.data.UserProfile
import com.example.pawconnect.UserManagement.logic.AuthViewModel
import com.example.pawconnect.UserManagement.ui.LoginScreen
import com.example.pawconnect.UserManagement.ui.ProfileScreen
import com.example.pawconnect.UserManagement.ui.RegisterScreen
import com.example.pawconnect.ui.components.PawConnectBottomBar
import com.example.pawconnect.ui.components.PawConnectTopAppBar
import com.example.pawconnect.ui.theme.PawConnectTheme
import com.example.pawconnect.user.product.logic.UserProductViewModel
import com.example.pawconnect.user.order.logic.OrderViewModel

// Import User Screens
import com.example.pawconnect.user.adopt.ui.UserAdoptScreen
import com.example.pawconnect.user.product.ui.UserShopScreen
import com.example.pawconnect.user.book.ui.UserBookScreen

// Import Business Screens
import com.example.pawconnect.business.overview.ui.BusinessOverviewScreen
import com.example.pawconnect.business.listings.ui.BusinessListingsHubScreen
import com.example.pawconnect.business.orders.BusinessOrdersScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PawConnectNotificationHelper.createNotificationChannel(this)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        setContent {
            PawConnectTheme(darkTheme = false) {
                val authViewModel: AuthViewModel = viewModel()
                val authState by authViewModel.uiState.collectAsState()
                var registerRole by rememberSaveable { mutableStateOf<String?>(null) }

                val currentUser = authState.currentUser
                if (currentUser == null) {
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
                    PawConnectMainShell(
                        currentUser = currentUser,
                        authViewModel = authViewModel
                    )
                }
            }
        }
    }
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

    val userProductViewModel: UserProductViewModel = viewModel()
    val orderViewModel: OrderViewModel = viewModel() // Initialized shared OrderViewModel for Module 6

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
                // The top/bottom bars already cover the status & navigation bars.
                // Without this, every inner Scaffold adds that space again (the white gaps).
                .consumeWindowInsets(innerPadding)
        ) {
            if (isBusinessRole) {
                // BUSINESS SCREENS
                when (selectedTabIndex) {
                    0 -> BusinessOverviewScreen()
                    1 -> BusinessListingsHubScreen(
                        // "View Order" in the Products section jumps to the Orders tab
                        onViewOrderClick = { selectedTabIndex = 2 },
                        // Add / Edit Pet or Product opens full screen
                        onEditorOpenChange = { isOpen -> hideAppChrome = isOpen }
                    )
                    2 -> BusinessOrdersScreen(orderViewModel = orderViewModel)
                    3 -> ProfileScreen(
                        authViewModel = authViewModel,
                        onLoggedOut = { }
                    )
                }
            } else {
                // USER SCREENS
                when (selectedTabIndex) {
                    0 -> UserAdoptScreen(currentUserName = currentUser.fullName)
                    1 -> UserShopScreen(
                        shopViewModel = userProductViewModel,
                        orderViewModel = orderViewModel,
                        onProfileClick = {
                            selectedTabIndex = 3
                        },
                        onBottomItemSelected = { index ->
                            selectedTabIndex = index
                        },
                        showAppChrome = false
                    )
                    2 -> UserBookScreen()
                    3 -> ProfileScreen(
                        authViewModel = authViewModel,
                        onLoggedOut = { }
                    )
                }
            }
        }
    }
}
