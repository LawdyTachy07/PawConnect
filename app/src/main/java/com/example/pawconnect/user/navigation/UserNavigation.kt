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

fun NavGraphBuilder.userOrderNavGraph(
    navController: NavController,
    shopViewModel: UserProductViewModel
) {

    composable(UserRoutes.CART) {
        val state by shopViewModel.uiState.collectAsState()
        UserCartScreen(
            state = state,
            onEvent = shopViewModel::onEvent,
            onBackClick = { navController.popBackStack() },
            onProceedToCheckout = { navController.navigate(UserRoutes.CHECKOUT) }
        )
    }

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

    composable(UserRoutes.ORDERS) {
        UserOrdersRoute(onBackClick = { navController.popBackStack() })
    }
}
