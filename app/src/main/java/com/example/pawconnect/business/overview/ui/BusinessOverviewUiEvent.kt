package com.example.pawconnect.business.overview.ui

sealed interface BusinessOverviewUiEvent {
    data object OnRefresh : BusinessOverviewUiEvent
    data object OnDismissError : BusinessOverviewUiEvent

    data object OnOpenListings : BusinessOverviewUiEvent
    data object OnOpenOrders : BusinessOverviewUiEvent
}
