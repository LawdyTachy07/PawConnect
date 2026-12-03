package com.example.pawconnect.data.model

/**
 * Product categories allowed by the PRODUCT table (data dictionary).
 * The business picks one when adding a product, and the customer filters the shop by them.
 */
object ProductCategory {
    val ALL = listOf(
        "Food",
        "Toys",
        "Accessories",
        "Grooming Supplies",
        "Health Supplies",
        "Others"
    )
}
