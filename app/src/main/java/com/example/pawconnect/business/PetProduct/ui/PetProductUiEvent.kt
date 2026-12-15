package com.example.pawconnect.business.PetProduct.ui

import com.example.pawconnect.business.PetProduct.data.BusinessProduct

sealed interface PetProductUiEvent {
    data object OnRefresh : PetProductUiEvent

    data class OnSaveProduct(val product: BusinessProduct, val imageBytes: ByteArray?) : PetProductUiEvent

    data object OnProductSavedHandled : PetProductUiEvent
    data class OnDeleteProduct(val productId: String) : PetProductUiEvent
    data class OnRestockProduct(val productId: String, val amount: Int) : PetProductUiEvent
    data object OnDismissMessage : PetProductUiEvent

    data object OnViewOrderClicked : PetProductUiEvent
}
