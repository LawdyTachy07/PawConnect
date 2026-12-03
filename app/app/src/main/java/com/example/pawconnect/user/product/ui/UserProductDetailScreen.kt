package com.example.pawconnect.user.product.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.pawconnect.user.product.data.UserShopUiState

/**
 * SCREEN: full details of one product (like BiteSavers' food details page).
 * Uses the same state as the shop, so the cart buttons here and in the shop always match.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProductDetailScreen(
    state: UserShopUiState,
    onEvent: (UserShopUiEvent) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val product = state.selectedProduct
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            onEvent(UserShopUiEvent.OnDismissError)
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Product Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Cart with the number of items
                    BadgedBox(
                        badge = { if (state.cartItemCount > 0) Badge { Text("${state.cartItemCount}") } },
                        modifier = Modifier.padding(end = 16.dp)
                    ) {
                        IconButton(onClick = { onEvent(UserShopUiEvent.OnCartClicked) }) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = "Cart")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (product != null) {
                val inCart = state.quantityInCart(product.id)
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (inCart > 0) {
                            // - qty +
                            OutlinedIconButton(onClick = { onEvent(UserShopUiEvent.OnRemoveFromCart(product.id)) }) {
                                Icon(Icons.Default.Remove, contentDescription = "Remove one")
                            }
                            Text("$inCart", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            OutlinedIconButton(
                                onClick = { onEvent(UserShopUiEvent.OnAddToCart(product.id)) },
                                enabled = inCart < product.stockQuantity
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add one")
                            }
                            Spacer(Modifier.weight(1f))
                            Button(onClick = { onEvent(UserShopUiEvent.OnCartClicked) }) {
                                Text("View Cart • RM %.2f".format(state.cartSubtotal))
                            }
                        } else {
                            Button(
                                onClick = { onEvent(UserShopUiEvent.OnAddToCart(product.id)) },
                                enabled = !product.isSoldOut,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (product.isSoldOut) "Sold Out" else "Add to Cart • RM %.2f".format(product.price))
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (product == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("This product is no longer available.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Photo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.2f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (!product.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = product.imageUrl,
                        contentDescription = product.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Outlined.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            // Category + stock
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(product.category) })
                AssistChip(
                    onClick = {},
                    label = { Text(product.badge) },
                    colors = if (product.isSoldOut || product.stockQuantity <= product.minStockLevel)
                        AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error)
                    else AssistChipDefaults.assistChipColors()
                )
            }

            // Name + price
            Text(product.name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                "RM %.2f".format(product.price),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            // Sold by
            if (product.businessName.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text("Sold by ${product.businessName}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            HorizontalDivider()

            // Description
            Text("Description", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                product.description.ifBlank { "No description provided." },
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            // Stock info
            Text("Availability", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(
                when {
                    product.isSoldOut -> "Sold out - check back later."
                    else -> "${product.stockQuantity} unit(s) available"
                },
                fontSize = 15.sp,
                color = if (product.isSoldOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}
