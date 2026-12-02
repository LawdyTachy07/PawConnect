package com.example.pawconnect.user.navigation

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.pawconnect.user.order.ui.CheckoutRoute
import com.example.pawconnect.user.order.ui.UserOrdersRoute
import com.example.pawconnect.user.product.logic.UserProductViewModel
import com.example.pawconnect.user.product.ui.UserCartScreen
import com.example.pawconnect.user.product.ui.UserShopUiEvent

object UserRoutes {
    const val CART = "user_cart"
    const val CHECKOUT = "user_checkout"
    const val ORDERS = "user_orders"
}

/**
 * Optional NavHost version of Cart -> Checkout -> My Orders.
 * (The app currently moves between these pages inside UserShopRoute.)
 */
fun NavGraphBuilder.userOrderNavGraph(
    navController: NavController,
    shopViewModel: UserProductViewModel
) {
    // 1. Cart
    composable(UserRoutes.CART) {
        val state by shopViewModel.uiState.collectAsState()
        UserCartScreen(
            state = state,
            onEvent = shopViewModel::onEvent,
            onBackClick = { navController.popBackStack() },
            onProceedToCheckout = { navController.navigate(UserRoutes.CHECKOUT) }
        )
    }

    // 2. Module 6: Checkout
    composable(UserRoutes.CHECKOUT) {
        val state by shopViewModel.uiState.collectAsState()
        CheckoutRoute(
            cartItems = state.cartItems,
            onBackClick = { navController.popBackStack() },
            onOrderPlaced = {
                shopViewModel.onEvent(UserShopUiEvent.OnClearCart)
                navController.navigate(UserRoutes.ORDERS) {
                    popUpTo(UserRoutes.CART)
                }
            }
        )
    }

    // 3. Module 6: My Orders
    composable(UserRoutes.ORDERS) {
        UserOrdersRoute(onBackClick = { navController.popBackStack() })
    }
}
