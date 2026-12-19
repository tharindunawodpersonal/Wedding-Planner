package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budget_categories")
data class BudgetCategoryEntity(
    @PrimaryKey val name: String,
    val displayOrder: Int
)

@Entity(tableName = "budget_items")
data class BudgetItemEntity(
    @PrimaryKey val id: String,
    val category: String,
    val item: String,
    val cost: Double,
    val status: String,
    val displayOrder: Int = 0
)

@Entity(tableName = "itinerary_categories")
data class ItineraryCategoryEntity(
    @PrimaryKey val name: String,
    val displayOrder: Int
)

@Entity(tableName = "itinerary_tasks")
data class ItineraryTaskEntity(
    @PrimaryKey val id: String,
    val day: String, // Matches the category name (e.g. pre-wedding, homecoming, etc.)
    val task: String,
    val done: Boolean,
    val displayOrder: Int = 0
)
