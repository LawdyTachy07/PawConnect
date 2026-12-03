package com.example.pawconnect.business.PetProduct.ui

import com.example.pawconnect.business.PetProduct.data.BusinessProduct

/** Everything the business can do on the product inventory page. */
sealed interface PetProductUiEvent {
    data object OnRefresh : PetProductUiEvent

    /** Add (product.id is empty) or edit a product. imageBytes = the new photo, or null to keep the old one. */
    data class OnSaveProduct(val product: BusinessProduct, val imageBytes: ByteArray?) : PetProductUiEvent

    data object OnProductSavedHandled : PetProductUiEvent
    data class OnDeleteProduct(val productId: String) : PetProductUiEvent
    data class OnRestockProduct(val productId: String, val amount: Int) : PetProductUiEvent
    data object OnDismissMessage : PetProductUiEvent

    /** Navigation (handled by the Route, not the ViewModel) */
    data object OnViewOrderClicked : PetProductUiEvent
}
