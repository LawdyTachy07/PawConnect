package com.example.pawconnect.user.product.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.ShopNotificationHelper
import com.example.pawconnect.user.order.data.OrderStatus
import com.example.pawconnect.user.order.logic.UserOrdersViewModel
import com.example.pawconnect.user.order.ui.UserOrdersUiEvent
import com.example.pawconnect.ui.components.PawConnectBottomBar
import com.example.pawconnect.ui.components.PawConnectTopAppBar
import com.example.pawconnect.user.order.ui.CheckoutRoute
import com.example.pawconnect.user.order.ui.UserOrdersRoute
import com.example.pawconnect.user.product.data.UserShopUiState
import com.example.pawconnect.user.product.logic.UserProductViewModel

/** The pages inside the Shop tab */
private enum class ShopPage { SHOP, DETAIL, CART, CHECKOUT, ORDERS }

/**
 * ROUTE: connects the shop ViewModel to the screens and moves between
 * Shop -> Cart -> Checkout -> My Orders (Module 5 + Module 6, customer side).
 */
@Composable
fun UserShopRoute(
    shopViewModel: UserProductViewModel = viewModel(),
    ordersViewModel: UserOrdersViewModel = viewModel(),
    onProfileClick: () -> Unit = {},
    onBottomItemSelected: (Int) -> Unit = {},
    showAppChrome: Boolean = true
) {
    val uiState by shopViewModel.uiState.collectAsState()
    val ordersState by ordersViewModel.uiState.collectAsState()
    val context = LocalContext.current
    var currentPage by rememberSaveable { mutableStateOf(ShopPage.SHOP) }

    // Load the latest products (and stock) from Supabase whenever the shop page is shown,
    // and check the customer's orders for status changes
    LaunchedEffect(currentPage) {
        if (currentPage == ShopPage.SHOP) {
            shopViewModel.onEvent(UserShopUiEvent.OnRefresh)
            ordersViewModel.onEvent(UserOrdersUiEvent.OnRefresh)
        }
    }

    // Phone notification: "Order Status Update" (e.g. the business shipped the order)
    LaunchedEffect(ordersState.orders, ordersState.isLoading) {
        if (!ordersState.isLoading) {
            ShopNotificationHelper.checkCustomerOrderUpdates(context, ordersState.orders)
        }
    }

    // One place that decides what each event does: navigation here, everything else in the ViewModel
    val onEvent: (UserShopUiEvent) -> Unit = { event ->
        when (event) {
            is UserShopUiEvent.OnProductClicked -> {
                shopViewModel.onEvent(event)        // remember which product
                currentPage = ShopPage.DETAIL       // open its details page
            }
            is UserShopUiEvent.OnCartClicked -> currentPage = ShopPage.CART
            is UserShopUiEvent.OnProfileClicked -> onProfileClick()
            else -> shopViewModel.onEvent(event)
        }
    }

    // Phone back button / gesture goes back one page inside the Shop tab instead of leaving the app
    BackHandler(enabled = currentPage != ShopPage.SHOP) {
        currentPage = if (currentPage == ShopPage.CHECKOUT) ShopPage.CART else ShopPage.SHOP
    }

    Scaffold(
        bottomBar = {
            if (showAppChrome && currentPage == ShopPage.SHOP) {
                PawConnectBottomBar(
                    isBusiness = false,
                    selectedIndex = 1,
                    onItemSelected = onBottomItemSelected
                )
            }
        }
    ) { innerPadding ->
        when (currentPage) {
            ShopPage.DETAIL -> UserProductDetailScreen(
                state = uiState,
                onEvent = onEvent,
                onBackClick = { currentPage = ShopPage.SHOP },
                modifier = Modifier.padding(innerPadding)
            )

            ShopPage.CART -> UserCartScreen(
                state = uiState,
                onEvent = onEvent,
                modifier = Modifier.padding(innerPadding),
                onBackClick = { currentPage = ShopPage.SHOP },
                onProceedToCheckout = { currentPage = ShopPage.CHECKOUT }
            )

            ShopPage.CHECKOUT -> CheckoutRoute(
                cartItems = uiState.cartItems,
                onBackClick = { currentPage = ShopPage.CART },
                onOrderPlaced = {
                    // The order is in Supabase now: empty the cart and show My Orders
                    shopViewModel.onEvent(UserShopUiEvent.OnClearCart)
                    currentPage = ShopPage.ORDERS
                }
            )

            ShopPage.ORDERS -> UserOrdersRoute(
                onBackClick = { currentPage = ShopPage.SHOP },
                viewModel = ordersViewModel
            )

            ShopPage.SHOP -> UserShopScreen(
                state = uiState,
                onEvent = onEvent,
                onMyOrdersClick = { currentPage = ShopPage.ORDERS },
                activeOrderCount = ordersState.orders.count { it.status != OrderStatus.COMPLETED && it.status != OrderStatus.CANCELLED },
                showAppChrome = showAppChrome,
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
            )
        }
    }
}

/**
 * SCREEN: the product list. Only draws [state] and reports actions through [onEvent].
 */
@Composable
fun UserShopScreen(
    state: UserShopUiState,
    onEvent: (UserShopUiEvent) -> Unit,
    onMyOrdersClick: () -> Unit,
    showAppChrome: Boolean,
    modifier: Modifier = Modifier,
    activeOrderCount: Int = 0
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            onEvent(UserShopUiEvent.OnDismissError)
        }
    }

    Box(modifier = modifier) {
        UserShopContent(
            state = state,
            onEvent = onEvent,
            onMyOrdersClick = onMyOrdersClick,
            activeOrderCount = activeOrderCount,
            showAppChrome = showAppChrome
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun UserShopContent(
    state: UserShopUiState,
    onEvent: (UserShopUiEvent) -> Unit,
    onMyOrdersClick: () -> Unit,
    activeOrderCount: Int,
    showAppChrome: Boolean
) {
    val filteredProducts = state.filteredProducts

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        if (showAppChrome) {
            PawConnectTopAppBar(
                subtitle = "Pet Shop",
                initials = "U",
                onProfileClick = { onEvent(UserShopUiEvent.OnProfileClicked) }
            )
        }

        if (state.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Weekly Pick Banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8D6)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(text = "🐾 Weekly Pick", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF8B4513))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = "Discover something special for your furry friend!", color = Color(0xFF5D4037))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Search & Cart Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.searchText,
                    onValueChange = { onEvent(UserShopUiEvent.OnSearchTextChange(it)) },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Search products...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true
                )

                Surface(
                    onClick = { onEvent(UserShopUiEvent.OnCartClicked) },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFE8D6)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color(0xFF8B4513))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(text = "Cart (${state.cartItemCount})", color = Color(0xFF8B4513), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Module 6: the customer's order history - a full-width card so it is clearly tappable
            Surface(
                onClick = onMyOrdersClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Orders",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = if (activeOrderCount > 0) "$activeOrderCount active order(s) · track or cancel"
                            else "Track, view or cancel your orders",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    if (activeOrderCount > 0) {
                        Badge { Text("$activeOrderCount") }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open My Orders",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(text = "Categories", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.categories.forEach { category ->
                    FilterChip(
                        selected = state.selectedCategory == category,
                        onClick = { onEvent(UserShopUiEvent.OnCategorySelected(category)) },
                        label = { Text(text = category, maxLines = 1) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // FR 5.3: sort by price
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.priceSorts.forEach { sort ->
                    FilterChip(
                        selected = state.selectedPriceSort == sort,
                        onClick = { onEvent(UserShopUiEvent.OnPriceSortSelected(sort)) },
                        label = { Text(text = sort, maxLines = 1) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(text = "Popular Now", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))

            if (filteredProducts.isEmpty()) {
                Text(text = if (state.isLoading) "Loading products..." else "No products found.", modifier = Modifier.padding(vertical = 24.dp), color = Color.Gray)
            } else {
                filteredProducts.chunked(2).forEach { productRow ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        productRow.forEach { product ->
                            UserProductCard(
                                product = product,
                                quantityInCart = state.quantityInCart(product.id),
                                onAddToCart = { onEvent(UserShopUiEvent.OnAddToCart(product.id)) },
                                onClick = { onEvent(UserShopUiEvent.OnProductClicked(product.id)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (productRow.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}