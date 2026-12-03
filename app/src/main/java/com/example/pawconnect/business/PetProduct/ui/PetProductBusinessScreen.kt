
package com.example.pawconnect.business.PetProduct.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.business.PetProduct.data.PetProductUiState
import com.example.pawconnect.ShopNotificationHelper
import com.example.pawconnect.business.order.logic.BusinessOrdersViewModel
import com.example.pawconnect.business.order.ui.BusinessOrdersUiEvent
import com.example.pawconnect.business.PetProduct.logic.PetProductBusinessViewModel
import com.example.pawconnect.business.PetProduct.logic.ProductValidator

/**
 * ROUTE: connects the ViewModel to the screen (same pattern as BiteSavers' OrdersRoute).
 */
@Composable
fun PetProductBusinessRoute(
    viewModel: PetProductBusinessViewModel = viewModel(),
    ordersViewModel: BusinessOrdersViewModel = viewModel(),
    onViewOrderClick: () -> Unit = {},
    // Tells the parent when Add / Edit opens or closes (so it can go full screen)
    onEditorOpenChange: (Boolean) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val ordersState by ordersViewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Load the latest products and orders from Supabase every time this page opens
    LaunchedEffect(Unit) {
        viewModel.onEvent(PetProductUiEvent.OnRefresh)
        ordersViewModel.onEvent(BusinessOrdersUiEvent.OnRefresh)
    }

    // Unique Feature 3: phone notification when a product reaches its minimum stock level
    LaunchedEffect(uiState.lowStockProducts, uiState.isLoading) {
        if (!uiState.isLoading) {
            ShopNotificationHelper.notifyLowStock(context, uiState.lowStockProducts)
        }
    }

    // Module 6: phone notification for new orders and cancelled orders
    LaunchedEffect(ordersState.orders, ordersState.isLoading) {
        if (!ordersState.isLoading) {
            ShopNotificationHelper.checkBusinessOrderUpdates(context, ordersState.orders)
        }
    }

    PetProductBusinessScreen(
        state = uiState,
        onEvent = { event ->
            when (event) {
                is PetProductUiEvent.OnViewOrderClicked -> onViewOrderClick()
                else -> viewModel.onEvent(event)
            }
        },
        onEditorOpenChange = onEditorOpenChange
    )
}

/**
 * SCREEN: only draws the UI from [state] and reports what the business does through [onEvent].
 */
@Composable
fun PetProductBusinessScreen(
    state: PetProductUiState,
    onEvent: (PetProductUiEvent) -> Unit,
    onEditorOpenChange: (Boolean) -> Unit = {}
) {

    val products = state.products
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }


    // Add / Edit screen
    var showAddEditScreen by remember {
        mutableStateOf(false)
    }

    var editingProduct by remember {
        mutableStateOf<BusinessProduct?>(null)
    }

    LaunchedEffect(showAddEditScreen) {
        onEditorOpenChange(showAddEditScreen)
    }

    // Show success / error messages from the ViewModel
    // (while the Add / Edit form is open, its errors are shown inside the form instead)
    LaunchedEffect(state.errorMessage, state.successMessage, showAddEditScreen) {
        if (showAddEditScreen) return@LaunchedEffect
        val message = state.errorMessage ?: state.successMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onEvent(PetProductUiEvent.OnDismissMessage)
        }
    }

    // Close the Add / Edit form after Supabase saved the product
    LaunchedEffect(state.isProductSaved) {
        if (state.isProductSaved) {
            showAddEditScreen = false
            editingProduct = null
            onEvent(PetProductUiEvent.OnProductSavedHandled)
        }
    }

    // Phone back button / gesture closes the Add / Edit form instead of leaving the app
    BackHandler(enabled = showAddEditScreen) {
        showAddEditScreen = false
        editingProduct = null
    }

    // Delete confirmation
    var productPendingDelete by remember {
        mutableStateOf<BusinessProduct?>(null)
    }

    // Restock
    var selectedProductId by remember {
        mutableStateOf<String?>(null)
    }

    var restockAmount by remember {
        mutableStateOf("10")
    }

    val selectedProduct = products.find {
        it.id == selectedProductId
    }

    // -----------------------------------------
    // ADD / EDIT PRODUCT SCREEN
    // -----------------------------------------

    if (showAddEditScreen) {

        AddEditProductScreen(
            existingProduct = editingProduct,

            // Used to stop duplicate product names (ignores the product being edited)
            otherProductNames = products
                .filter { it.id != editingProduct?.id }
                .map { it.name },

            onBackClick = {
                showAddEditScreen = false
                editingProduct = null
            },

            isSaving = state.isSaving,

            // Error from Supabase (e.g. upload failed) shown inside the form
            saveError = state.errorMessage,

            onSaveProduct = { product ->
                // New photo picked? Read it so the ViewModel can upload it to Supabase Storage
                val imageBytes = product.imageUri?.let { readImageBytes(context, it) }

                // ADD (id is empty) or UPDATE - the form closes when the save succeeds
                onEvent(PetProductUiEvent.OnSaveProduct(product, imageBytes))
            }
        )

        return
    }

    // -----------------------------------------
    // MAIN BUSINESS SCREEN
    // -----------------------------------------

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),

            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {

            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // -----------------------------------------
            // PAGE HEADING
            // -----------------------------------------

            Column {

                Text(
                    text = "Stock & Shopping Orders",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Manage your products and inventory",
                    color = Color.Gray,
                    fontSize = 14.sp
                )
            }

            // -----------------------------------------
            // ORDERS TO SHIP (opens the Orders tab)
            // -----------------------------------------

            if (state.ordersToShip > 0) {
                Surface(
                    onClick = { onEvent(PetProductUiEvent.OnViewOrderClicked) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFE3F2FD)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalShipping,
                            contentDescription = null,
                            tint = Color(0xFF1565C0),
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.ordersToShip} order(s) to ship",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )
                            Text(
                                text = "Tap to view and update your orders.",
                                color = Color(0xFF0D47A1),
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "View orders",
                            tint = Color(0xFF0D47A1)
                        )
                    }
                }
            }

            // -----------------------------------------
            // LOW STOCK INFORMATION
            // -----------------------------------------

            Card(
                modifier = Modifier.fillMaxWidth(),

                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFFFF3E0)
                ),

                shape = RoundedCornerShape(16.dp)
            ) {

                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = Color(0xFFE58A00),
                        modifier = Modifier.size(30.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {

                        Text(
                            text = "${state.lowStockCount} Low Stock Products",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8A5200)
                        )

                        Text(
                            text = "Check your inventory and restock when needed.",
                            color = Color(0xFF8A5200),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // -----------------------------------------
            // INVENTORY HEADING
            // -----------------------------------------

            Row(
                modifier = Modifier.fillMaxWidth(),

                horizontalArrangement = Arrangement.SpaceBetween,

                verticalAlignment = Alignment.CenterVertically
            ) {

                Column {

                    Text(
                        text = "Product Inventory",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "${state.totalProducts} products · ${state.totalUnits} units",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }

                // ADD PRODUCT BUTTON

                Button(
                    onClick = {
                        editingProduct = null
                        showAddEditScreen = true
                    }
                ) {

                    Text("+ Add")
                }
            }

            // -----------------------------------------
            // PRODUCT LISTINGS
            // -----------------------------------------

            if (products.isEmpty()) {

                Text(
                    text = "No products added yet.",
                    color = Color.Gray
                )

            } else {

                products.forEach { product ->

                    // ALL ACTIONS ARE INSIDE THIS CARD

                    ProductListingCard(
                        product = product,

                        // EDIT PRODUCT
                        onEditClick = {

                            editingProduct = product
                            showAddEditScreen = true
                        },

                        // DELETE PRODUCT
                        onDeleteClick = {

                            productPendingDelete = product
                        },

                        // RESTOCK PRODUCT
                        onRestockClick = {

                            selectedProductId = product.id
                            restockAmount = "10"
                        }
                    )

                    // IMPORTANT:
                    // No additional Edit / Delete row here.
                }
            }
        }
    }

    // -----------------------------------------
    // DELETE CONFIRMATION DIALOG
    // -----------------------------------------

    productPendingDelete?.let { product ->

        AlertDialog(

            onDismissRequest = {
                productPendingDelete = null
            },

            title = {
                Text("Delete Product?")
            },

            text = {
                Text(
                    "Delete ${product.name}? If customers have ordered it before, it will be removed from your shop but still shown in their past orders."
                )
            },

            confirmButton = {

                TextButton(
                    onClick = {

                        onEvent(PetProductUiEvent.OnDeleteProduct(product.id))

                        productPendingDelete = null
                    }
                ) {

                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        productPendingDelete = null
                    }
                ) {

                    Text("Cancel")
                }
            }
        )
    }

    // -----------------------------------------
    // RESTOCK DIALOG
    // -----------------------------------------

    if (selectedProduct != null) {

        AlertDialog(

            onDismissRequest = {

                selectedProductId = null
                restockAmount = "10"
            },

            title = {

                Text("Restock ${selectedProduct.name}")
            },

            text = {

                Column {

                    Text(
                        text = "Current stock: ${selectedProduct.stockQuantity} units"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    val restockError = if (restockAmount.isEmpty()) {
                        "Quantity is required."
                    } else {
                        ProductValidator.validateRestock(
                            amount = restockAmount,
                            currentStock = selectedProduct.stockQuantity
                        )
                    }

                    OutlinedTextField(

                        value = restockAmount,

                        onValueChange = { value ->

                            if (value.isEmpty() || value.all { it.isDigit() }) {

                                restockAmount = value.take(5)
                            }
                        },

                        isError = restockError != null,

                        supportingText = {
                            if (restockError != null) {
                                Text(
                                    text = restockError,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                val newTotal = selectedProduct.stockQuantity + restockAmount.toInt()
                                Text("New stock will be $newTotal units")
                            }
                        },

                        label = {
                            Text("Quantity")
                        },

                        placeholder = {
                            Text("Enter additional stock")
                        },

                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        ),

                        singleLine = true
                    )
                }
            },

            confirmButton = {

                TextButton(

                    onClick = {

                        val amount = restockAmount.toIntOrNull()

                        if (amount != null &&
                            ProductValidator.validateRestock(restockAmount, selectedProduct.stockQuantity) == null
                        ) {

                            onEvent(
                                PetProductUiEvent.OnRestockProduct(
                                    productId = selectedProduct.id,
                                    amount = amount
                                )
                            )

                            selectedProductId = null
                            restockAmount = "10"
                        }
                    },

                    enabled = restockAmount.isNotEmpty() &&
                            ProductValidator.validateRestock(restockAmount, selectedProduct.stockQuantity) == null
                ) {

                    Text("Restock")
                }
            },

            dismissButton = {

                TextButton(

                    onClick = {

                        selectedProductId = null
                        restockAmount = "10"
                    }
                ) {

                    Text("Cancel")
                }
            }
        )
    }
}

/**
 * Reads the photo (from the camera or the gallery) so it can be uploaded.
 * Big camera photos are made smaller (max 1280 px, JPEG 80%) so the upload is fast.
 * Returns null if it cannot be read.
 */
private fun readImageBytes(context: android.content.Context, uriString: String): ByteArray? =
    try {
        val original = context.contentResolver.openInputStream(android.net.Uri.parse(uriString))
            ?.use { android.graphics.BitmapFactory.decodeStream(it) }
            ?: return null

        val scale = minOf(1f, 1280f / maxOf(original.width, original.height))
        val resized = if (scale < 1f) {
            android.graphics.Bitmap.createScaledBitmap(
                original, (original.width * scale).toInt(), (original.height * scale).toInt(), true
            )
        } else original

        java.io.ByteArrayOutputStream().use { out ->
            resized.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
            out.toByteArray()
        }
    } catch (e: Exception) {
        null
    }
