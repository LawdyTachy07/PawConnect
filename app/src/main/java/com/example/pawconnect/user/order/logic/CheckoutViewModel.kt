package com.example.pawconnect.user.order.logic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pawconnect.UserManagement.ui.WalletManager
import com.example.pawconnect.data.repository.CartLine
import com.example.pawconnect.data.repository.OrderRepository
import com.example.pawconnect.data.repository.UserRepository
import com.example.pawconnect.user.order.data.CheckoutUiState
import com.example.pawconnect.user.order.data.OrderItem
import com.example.pawconnect.user.order.ui.CheckoutUiEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CheckoutViewModel(
    private val orderRepository: OrderRepository = OrderRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CheckoutUiState())
    val uiState: StateFlow<CheckoutUiState> = _uiState.asStateFlow()

    /**
     * Called when the checkout page opens (like BiteSavers' loadOffer).
     * Starts a fresh checkout and fills the delivery details from the customer's profile.
     */
    fun loadCheckout(cartItems: List<OrderItem>) {
        _uiState.value = CheckoutUiState(cartItems = cartItems, isLoading = true)

        viewModelScope.launch {
            val user = userRepository.fetchCurrentUser()        // full name + address
            val account = userRepository.fetchCurrentAccount()  // phone number

            _uiState.update {
                it.copy(
                    isLoading = false,
                    customerName = user?.fullName.orEmpty(),
                    customerPhone = account?.phoneNo.orEmpty(),
                    deliveryAddress = user?.address.orEmpty()
                )
            }
        }
    }

    // THE SWITCHBOARD
    fun onEvent(event: CheckoutUiEvent) {
        when (event) {
            is CheckoutUiEvent.OnNameChange -> _uiState.update {
                it.copy(
                    customerName = event.name,
                    errorMessage = null,
                    nameError = if (it.attemptedSubmit) CheckoutValidator.validateName(event.name) else null
                )
            }
            is CheckoutUiEvent.OnPhoneChange -> _uiState.update {
                it.copy(
                    customerPhone = event.phone,
                    errorMessage = null,
                    phoneError = if (it.attemptedSubmit) CheckoutValidator.validatePhone(event.phone) else null
                )
            }
            is CheckoutUiEvent.OnAddressChange -> _uiState.update {
                it.copy(
                    deliveryAddress = event.address,
                    errorMessage = null,
                    addressError = if (it.attemptedSubmit) CheckoutValidator.validateAddress(event.address) else null
                )
            }
            is CheckoutUiEvent.OnConfirmOrderClicked -> placeOrder()
            is CheckoutUiEvent.OnOrderPlacedHandled -> _uiState.update { it.copy(isOrderPlaced = false) }
            is CheckoutUiEvent.OnNavigateBack -> {
                // Navigation is handled by CheckoutRoute
            }
        }
    }

    private fun placeOrder() {
        val state = _uiState.value
        if (state.isLoading) return

        // 1. Validate before sending anything to Supabase
        val nameError = CheckoutValidator.validateName(state.customerName)
        val phoneError = CheckoutValidator.validatePhone(state.customerPhone)
        val addressError = CheckoutValidator.validateAddress(state.deliveryAddress)
        _uiState.update {
            it.copy(attemptedSubmit = true, nameError = nameError, phoneError = phoneError, addressError = addressError)
        }

        when {
            state.cartItems.isEmpty() -> {
                _uiState.update { it.copy(errorMessage = "Your cart is empty. Add a product before checking out.") }
                return
            }
            nameError != null || phoneError != null || addressError != null -> {
                _uiState.update { it.copy(errorMessage = "Please fix the highlighted delivery details.") }
                return
            }
        }

        // 2. Check wallet balance, create ORDER rows in Supabase, then deduct wallet & log transaction
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            WalletManager.syncWithSupabase()
            val totalAmount = state.total
            if (WalletManager.balance < totalAmount) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Insufficient wallet balance (RM %.2f). Please top up in My Wallet first.".format(WalletManager.balance)
                    )
                }
                return@launch
            }

            val result = orderRepository.placeOrder(
                cart = state.cartItems.map { CartLine(it.productId, it.quantity) },
                recipientName = state.customerName.trim(),
                recipientPhone = CheckoutValidator.cleanPhone(state.customerPhone),
                deliveryAddress = state.deliveryAddress.trim()
            )

            if (result.isSuccess) {
                val orderId = result.getOrNull()?.orderId
                val txnTitle = if (!orderId.isNullOrBlank()) "Pet Shop Order ($orderId)" else "Pet Shop Order"
                WalletManager.deduct(totalAmount, txnTitle)
                if (!orderId.isNullOrBlank()) {
                    orderRepository.updatePaymentStatus(orderId, "Paid")
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        placedOrderId = orderId,
                        isOrderPlaced = true
                    )
                }
            } else {
                // e.g. "Only 2 unit(s) of this product are in stock."
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.exceptionOrNull()?.message)
                }
            }
        }
    }
}