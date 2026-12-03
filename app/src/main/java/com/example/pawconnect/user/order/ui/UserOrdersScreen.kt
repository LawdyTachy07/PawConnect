package com.example.pawconnect.user.order.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.ShopNotificationHelper
import com.example.pawconnect.user.order.data.OrderStatus
import com.example.pawconnect.user.order.data.UserOrder
import com.example.pawconnect.user.order.data.UserOrdersUiState
import com.example.pawconnect.user.order.logic.UserOrdersViewModel

/**
 * ROUTE: connects UserOrdersViewModel to the screen.
 */
@Composable
fun UserOrdersRoute(
    onBackClick: () -> Unit,
    viewModel: UserOrdersViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Always show the latest status (the business may have shipped the order)
    LaunchedEffect(Unit) {
        viewModel.onEvent(UserOrdersUiEvent.OnRefresh)
    }

    // Phone notification: "Order Status Update" when the business shipped / completed an order
    LaunchedEffect(uiState.orders, uiState.isLoading) {
        if (!uiState.isLoading) {
            ShopNotificationHelper.checkCustomerOrderUpdates(context, uiState.orders)
        }
    }

    UserOrdersScreen(
        state = uiState,
        onEvent = { event ->
            when (event) {
                is UserOrdersUiEvent.OnNavigateBack -> onBackClick()
                else -> viewModel.onEvent(event)
            }
        }
    )
}

/**
 * SCREEN: only draws [state] and reports what the customer does through [onEvent].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserOrdersScreen(
    state: UserOrdersUiState,
    onEvent: (UserOrdersUiEvent) -> Unit
) {
    val orders = state.orders
    val snackbarHostState = remember { SnackbarHostState() }
    var orderPendingCancel by remember { mutableStateOf<UserOrder?>(null) }

    LaunchedEffect(state.errorMessage, state.successMessage) {
        val message = state.errorMessage ?: state.successMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onEvent(UserOrdersUiEvent.OnDismissMessage)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "My Orders",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onEvent(UserOrdersUiEvent.OnNavigateBack) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSecondary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.secondary
                )
            )
        }
    ) { innerPadding ->
        if (orders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (state.isLoading) "Loading your orders..." else "You have no orders yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(orders, key = { it.orderId }) { order ->
                    UserOrderCard(
                        order = order,
                        onCancelClick = { orderPendingCancel = order }
                    )
                }
            }
        }
    }

    orderPendingCancel?.let { order ->
        CancelOrderDialog(
            order = order,
            onConfirm = {
                onEvent(UserOrdersUiEvent.OnCancelOrder(order.orderId))
                orderPendingCancel = null
            },
            onDismiss = { orderPendingCancel = null }
        )
    }
}

@Composable
private fun CancelOrderDialog(
    order: UserOrder,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cancel Order?") },
        text = { Text("Cancel order #${order.orderId}? The items will be returned to the shop's stock.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Cancel Order", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep Order") }
        }
    )
}

@Composable
private fun UserOrderCard(
    order: UserOrder,
    onCancelClick: () -> Unit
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
                        text = "Order #${order.orderId}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = order.orderDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OrderStatusBadge(status = order.status)
            }

            // Processing -> Shipped -> Completed
            OrderProgressTracker(status = order.status)

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            order.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${item.productName} × ${item.quantity}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "RM %.2f".format(item.price * item.quantity),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Deliver to: ${order.deliveryAddress}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    // FR 6.2: delivery fee is part of the total the customer paid
                    Text(
                        text = if (order.deliveryFee == 0.0) "Delivery: FREE" else "Delivery: RM %.2f".format(order.deliveryFee),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Total: RM %.2f".format(order.totalPaid),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (order.canCancel) {
                    OutlinedButton(
                        onClick = onCancelClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Cancel Order", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

/** Shows where the order is: Processing -> Shipped -> Completed (or Cancelled). */
@Composable
private fun OrderProgressTracker(status: OrderStatus) {
    if (status == OrderStatus.CANCELLED) {
        Text(
            text = "This order was cancelled. The items went back to the shop's stock.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
        return
    }
    val steps = listOf(OrderStatus.PROCESSING, OrderStatus.SHIPPED, OrderStatus.COMPLETED)
    val currentStep = steps.indexOf(status)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { index, step ->
            val done = index <= currentStep
            Surface(
                shape = RoundedCornerShape(50),
                color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(10.dp)
            ) {}
            Spacer(Modifier.width(4.dp))
            Text(
                text = step.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (index == currentStep) FontWeight.Bold else FontWeight.Normal,
                color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (index < steps.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    color = if (index < currentStep) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
            }
        }
    }
    if (status == OrderStatus.PROCESSING) {
        Text(
            text = "You can cancel this order until the shop ships it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun OrderStatusBadge(status: OrderStatus) {
    val (bgColor, textColor) = when (status) {
        OrderStatus.PROCESSING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        OrderStatus.SHIPPED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        OrderStatus.COMPLETED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.primary
        OrderStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor
    ) {
        Text(
            text = status.label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}