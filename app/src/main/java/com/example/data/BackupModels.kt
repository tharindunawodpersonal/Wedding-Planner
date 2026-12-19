package com.example.data

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WeddingBackupJson(
    val budgetItems: List<BudgetItemJson> = emptyList(),
    val budgetCategories: List<String> = emptyList(),
    val itinerary: List<ItineraryTaskJson> = emptyList(),
    val categories: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BudgetItemJson(
    val id: String,
    val category: String,
    val item: String,
    val cost: Double,
    val status: String,
    val displayOrder: Int = 0
)

@JsonClass(generateAdapter = true)
data class ItineraryTaskJson(
    val id: String,
    val day: String,
    val task: String,
    val done: Boolean,
    val displayOrder: Int = 0
)
