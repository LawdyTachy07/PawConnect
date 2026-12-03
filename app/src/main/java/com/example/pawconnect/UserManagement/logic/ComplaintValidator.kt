package com.example.pawconnect.UserManagement.logic

object ComplaintValidator {
    val CATEGORIES = listOf(
        "Service Quality",
        "Product Quality",
        "Adoption Process",
        "Staff Behaviour",
        "Others"
    )

    val STATUSES = listOf(
        "Pending",
        "In Review",
        "Resolved",
        "Dismissed"
    )

    fun validate(
        businessId: String,
        category: String,
        description: String
    ): String? {
        if (businessId.isBlank()) {
            return "Please select a target business or shelter."
        }
        if (category !in CATEGORIES) {
            return "Please select a valid complaint category."
        }
        val trimmed = description.trim()
        if (trimmed.length < 10) {
            return "Description must be at least 10 characters (currently ${trimmed.length})."
        }
        if (trimmed.length > 1000) {
            return "Description cannot exceed 1000 characters."
        }
        return null
    }
}