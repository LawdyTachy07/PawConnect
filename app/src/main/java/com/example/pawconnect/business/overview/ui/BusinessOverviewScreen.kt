package com.example.pawconnect.business.overview.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.business.overview.data.BusinessOverviewUiState
import com.example.pawconnect.business.overview.logic.BusinessOverviewViewModel
import com.example.pawconnect.user.order.ui.OrderStatusBadge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * ROUTE: connects BusinessOverviewViewModel to the screen.
 */
@Composable
fun BusinessOverviewRoute(
    modifier: Modifier = Modifier,
    onOpenListings: () -> Unit = {},
    onOpenOrders: () -> Unit = {},
    viewModel: BusinessOverviewViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Fresh numbers every time the Overview tab opens
    LaunchedEffect(Unit) {
        viewModel.onEvent(BusinessOverviewUiEvent.OnRefresh)
    }

    BusinessOverviewScreen(
        state = uiState,
        onEvent = { event ->
            when (event) {
                is BusinessOverviewUiEvent.OnOpenListings -> onOpenListings()
                is BusinessOverviewUiEvent.OnOpenOrders -> onOpenOrders()
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier
    )
}

/**
 * SCREEN: the business dashboard. Only draws [state] and reports taps through [onEvent].
 */
@Composable
fun BusinessOverviewScreen(
    state: BusinessOverviewUiState,
    onEvent: (BusinessOverviewUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            onEvent(BusinessOverviewUiEvent.OnDismissError)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---------------- HEADER ----------------
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(greeting(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    Text(
                        text = state.businessName.ifBlank { "Your Business" },
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOf(state.businessType, todayLabel()).filter { it.isNotBlank() }.joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
                IconButton(onClick = { onEvent(BusinessOverviewUiEvent.OnRefresh) }, enabled = !state.isLoading) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }

            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // ---------------- SHOP (Module 5 & 6) ----------------
            SectionTitle("Shop")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Sales this month",
                    value = "RM %.2f".format(state.salesThisMonth),
                    icon = Icons.Outlined.Payments,
                    tint = Color(0xFF2E7D32),
                    background = Color(0xFFE8F5E9),
                    modifier = Modifier.weight(1f),
                    onClick = { onEvent(BusinessOverviewUiEvent.OnOpenOrders) }
                )
                StatCard(
                    title = "Orders to ship",
                    value = "${state.ordersToShip}",
                    icon = Icons.Outlined.LocalShipping,
                    tint = Color(0xFF1565C0),
                    background = Color(0xFFE3F2FD),
                    modifier = Modifier.weight(1f),
                    onClick = { onEvent(BusinessOverviewUiEvent.OnOpenOrders) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Low stock",
                    value = "${state.lowStockCount}",
                    icon = Icons.Outlined.WarningAmber,
                    tint = Color(0xFFE58A00),
                    background = Color(0xFFFFF3E0),
                    modifier = Modifier.weight(1f),
                    onClick = { onEvent(BusinessOverviewUiEvent.OnOpenListings) }
                )
                StatCard(
                    title = "Products",
                    value = "${state.totalProducts}",
                    icon = Icons.Outlined.Inventory2,
                    tint = Color(0xFF6A1B9A),
                    background = Color(0xFFF3E5F5),
                    modifier = Modifier.weight(1f),
                    onClick = { onEvent(BusinessOverviewUiEvent.OnOpenListings) }
                )
            }

            // ---------------- ADOPTION & SERVICES ----------------
            SectionTitle("Adoption & Services")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Pets available",
                    value = "${state.petsAvailable}",
                    icon = Icons.Outlined.Pets,
                    tint = Color(0xFF00796B),
                    background = Color(0xFFE0F2F1),
                    modifier = Modifier.weight(1f),
                    onClick = { onEvent(BusinessOverviewUiEvent.OnOpenListings) }
                )
                StatCard(
                    title = "Pending applications",
                    value = "${state.pendingApplications}",
                    icon = Icons.AutoMirrored.Outlined.Assignment,
                    tint = Color(0xFFAD1457),
                    background = Color(0xFFFCE4EC),
                    modifier = Modifier.weight(1f),
                    onClick = { onEvent(BusinessOverviewUiEvent.OnOpenListings) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Upcoming bookings",
                    value = "${state.upcomingBookings}",
                    icon = Icons.Outlined.EventAvailable,
                    tint = Color(0xFF283593),
                    background = Color(0xFFE8EAF6),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Open complaints",
                    value = "${state.openComplaints}",
                    icon = Icons.Outlined.ReportProblem,
                    tint = Color(0xFFC62828),
                    background = Color(0xFFFFEBEE),
                    modifier = Modifier.weight(1f)
                )
            }

            // ---------------- NEEDS ATTENTION: LOW STOCK ----------------
            if (state.lowStockProducts.isNotEmpty()) {
                SectionTitle("Low stock - restock soon", actionText = "Manage", onAction = { onEvent(BusinessOverviewUiEvent.OnOpenListings) })
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        state.lowStockProducts.take(3).forEachIndexed { index, product ->
                            if (index > 0) HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(product.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Minimum ${product.minStockLevel}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = if (product.stockQuantity <= 0) "Sold out" else "${product.stockQuantity} left",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // ---------------- RECENT ORDERS ----------------
            SectionTitle("Recent orders", actionText = "View all", onAction = { onEvent(BusinessOverviewUiEvent.OnOpenOrders) })
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (state.recentOrders.isEmpty()) {
                        Text(
                            text = if (state.isLoading) "Loading..." else "No shopping orders yet.",
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.recentOrders.forEachIndexed { index, order ->
                        if (index > 0) HorizontalDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Order #${order.orderId}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${order.customerName} · ${order.orderDate}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("RM %.2f".format(order.subtotal), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            OrderStatusBadge(status = order.status)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun SectionTitle(title: String, actionText: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (actionText != null) {
            TextButton(onClick = onAction) {
                Text(actionText)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}

/** One number tile, e.g. "Orders to ship: 2". Tappable when [onClick] is given. */
@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    background: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(10.dp))
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = tint, maxLines = 1)
            Text(title, fontSize = 12.sp, color = Color(0xFF424242), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp), color = background, content = content)
    } else {
        Surface(modifier = modifier, shape = RoundedCornerShape(16.dp), color = background, content = content)
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning,"
    in 12..17 -> "Good afternoon,"
    else -> "Good evening,"
}

private fun todayLabel(): String = SimpleDateFormat("EEE, d MMM yyyy", Locale.US).format(Date())
