package com.example.pawconnect.business.overview.ui

/** Everything the business can do on the Overview tab. */
sealed interface BusinessOverviewUiEvent {
    data object OnRefresh : BusinessOverviewUiEvent
    data object OnDismissError : BusinessOverviewUiEvent

    /** Navigation (handled by the Route, not the ViewModel) */
    data object OnOpenListings : BusinessOverviewUiEvent
    data object OnOpenOrders : BusinessOverviewUiEvent
}
