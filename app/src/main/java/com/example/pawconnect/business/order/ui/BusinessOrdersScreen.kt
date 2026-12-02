package com.example.pawconnect.business.order.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.ShopNotificationHelper
import com.example.pawconnect.business.order.data.BusinessOrdersUiState
import com.example.pawconnect.business.order.logic.BusinessOrdersViewModel
import com.example.pawconnect.user.order.data.OrderStatus
import com.example.pawconnect.user.order.data.UserOrder
import com.example.pawconnect.user.order.ui.OrderStatusBadge

/**
 * ROUTE: connects BusinessOrdersViewModel to the screen.
 */
@Composable
fun BusinessOrdersRoute(
    modifier: Modifier = Modifier,
    viewModel: BusinessOrdersViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Load new orders from Supabase every time the Orders tab opens
    LaunchedEffect(Unit) {
        viewModel.onEvent(BusinessOrdersUiEvent.OnRefresh)
    }

    // Phone notification: "New Order Received" / "Order Cancelled"
    LaunchedEffect(uiState.orders, uiState.isLoading) {
        if (!uiState.isLoading) {
            ShopNotificationHelper.checkBusinessOrderUpdates(context, uiState.orders)
        }
    }

    BusinessOrdersScreen(
        state = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier
    )
}

/**
 * SCREEN: only draws [state] and reports what the business does through [onEvent].
 */
@Composable
fun BusinessOrdersScreen(
    state: BusinessOrdersUiState,
    onEvent: (BusinessOrdersUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredOrders = state.filteredOrders
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage, state.successMessage) {
        val message = state.errorMessage ?: state.successMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onEvent(BusinessOrdersUiEvent.OnDismissMessage)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Filter Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.filters.forEach { filter ->
                val isSelected = state.selectedFilter == filter
                FilterChip(
                    selected = isSelected,
                    onClick = { onEvent(BusinessOrdersUiEvent.OnFilterSelected(filter)) },
                    label = { Text(filter, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    border = null
                )
            }
        }

        if (state.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (filteredOrders.isEmpty() && !state.isLoading) {
            Text(
                text = if (state.selectedFilter == "All") "No shopping orders yet."
                       else "No ${state.selectedFilter.lowercase()} orders.",
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(filteredOrders, key = { it.orderId }) { order ->
                BusinessOrderCard(
                    order = order,
                    onMarkShipped = {
                        onEvent(BusinessOrdersUiEvent.OnMarkShipped(order.orderId))
                    },
                    onMarkCompleted = {
                        onEvent(BusinessOrdersUiEvent.OnMarkCompleted(order.orderId))
                    }
                )
            }
        }
    }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun BusinessOrderCard(
    order: UserOrder,
    onMarkShipped: () -> Unit,
    onMarkCompleted: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "#${order.orderId} • ${order.customerName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${order.customerPhone} | ${order.orderDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OrderStatusBadge(status = order.status)
            }

            Text(
                text = "Address: ${order.deliveryAddress}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            order.items.forEach { item ->
                Text(
                    text = "• ${item.productName} × ${item.quantity} (RM %.2f)".format(item.price * item.quantity),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Net Payout Box (95% to partner after 5% platform fee)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Gross: RM %.2f (-5%% fee)".format(order.subtotal),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Net Payout: RM %.2f".format(order.partnerPayout),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Action Buttons for Business Partner
            when (order.status) {
                OrderStatus.PROCESSING -> {
                    Button(
                        onClick = onMarkShipped,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text("Dispatch / Mark as Shipped", style = MaterialTheme.typography.labelLarge)
                    }
                }
                OrderStatus.SHIPPED -> {
                    Button(
                        onClick = onMarkCompleted,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary
                        )
                    ) {
                        Text("Confirm Delivery Completed", style = MaterialTheme.typography.labelLarge)
                    }
                }
                else -> Unit
            }
        }
    }
}