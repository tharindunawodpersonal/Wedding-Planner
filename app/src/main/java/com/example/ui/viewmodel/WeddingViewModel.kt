package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.GregorianCalendar

class WeddingViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = WeddingRepository(database.weddingDao())

    val budgetCategories: StateFlow<List<BudgetCategoryEntity>> = repository.budgetCategories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val budgetItems: StateFlow<List<BudgetItemEntity>> = repository.budgetItems
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val itineraryCategories: StateFlow<List<ItineraryCategoryEntity>> = repository.itineraryCategories
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val itineraryTasks: StateFlow<List<ItineraryTaskEntity>> = repository.itineraryTasks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val prefs = application.getSharedPreferences("wedding_prefs", android.content.Context.MODE_PRIVATE)
    
    private val _weddingDateMillis = MutableStateFlow(
        prefs.getLong("wedding_date_millis", GregorianCalendar(2026, Calendar.SEPTEMBER, 14, 0, 0, 0).timeInMillis)
    )
    val weddingDateMillis: StateFlow<Long> = _weddingDateMillis.asStateFlow()

    fun updateWeddingDate(millis: Long) {
        viewModelScope.launch {
            prefs.edit().putLong("wedding_date_millis", millis).apply()
            _weddingDateMillis.value = millis
        }
    }

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    init {
        viewModelScope.launch {
            // Check if lists are completely empty and pre-populate if needed
            val currentBudgetCats = repository.budgetCategories.first()
            val currentItineraryCats = repository.itineraryCategories.first()

            if (currentBudgetCats.isEmpty() && currentItineraryCats.isEmpty()) {
                val defaultBudgetCats = listOf(
                    BudgetCategoryEntity("Main Budget", 0),
                    BudgetCategoryEntity("Attire & Beauty", 1),
                    BudgetCategoryEntity("Venue & Catering", 2),
                    BudgetCategoryEntity("Photography & Video", 3),
                    BudgetCategoryEntity("Decor & Flowers", 4)
                )

                val defaultBudgetItems = listOf(
                    BudgetItemEntity("b1", "Venue & Catering", "Reception Hall Booking", 350000.0, "Paid"),
                    BudgetItemEntity("b2", "Attire & Beauty", "Groom Suit & Accessories", 85000.0, "Ordered"),
                    BudgetItemEntity("b3", "Attire & Beauty", "Bridal Lehengha/Saree", 160000.0, "Ordered"),
                    BudgetItemEntity("b4", "Photography & Video", "Pre-shoot & Wedding Day coverage", 220000.0, "Advance Paid"),
                    BudgetItemEntity("b5", "Decor & Flowers", "Floral Arches & Table Decor", 95000.0, "Pending"),
                    BudgetItemEntity("b6", "Main Budget", "Wedding Cake & Cupcakes", 45000.0, "Ordered")
                )

                val defaultItineraryCats = listOf(
                    ItineraryCategoryEntity("Pre-Wedding Prep", 0),
                    ItineraryCategoryEntity("Ceremony Timeline", 1),
                    ItineraryCategoryEntity("Reception Party", 2),
                    ItineraryCategoryEntity("Homecoming & Details", 3)
                )

                val defaultItineraryTasks = listOf(
                    ItineraryTaskEntity("t1", "Pre-Wedding Prep", "Final Dress & Jewelry Fittings", true),
                    ItineraryTaskEntity("t2", "Pre-Wedding Prep", "Confirm guest list count with venue manager", false),
                    ItineraryTaskEntity("t3", "Ceremony Timeline", "Poruwa ceremony rituals & blessings", false),
                    ItineraryTaskEntity("t4", "Ceremony Timeline", "Exchange of rings & cake cutting ceremony", false),
                    ItineraryTaskEntity("t5", "Reception Party", "Bride & Groom entrance and first dance", false),
                    ItineraryTaskEntity("t6", "Reception Party", "Buffet opening & DJ music dance floor", false),
                    ItineraryTaskEntity("t7", "Homecoming & Details", "Wedding favors distribution to guests", false)
                )

                repository.populateDefaultDataIfEmpty(
                    defaultBudgetCats,
                    defaultBudgetItems,
                    defaultItineraryCats,
                    defaultItineraryTasks
                )
            }
        }
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    // --- Budget Section Actions ---

    fun addBudgetCategory(name: String) {
        viewModelScope.launch {
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) {
                showToast("Please enter a category name.")
                return@launch
            }
            val existing = budgetCategories.value.any { it.name.lowercase() == trimmedName.lowercase() }
            if (existing) {
                showToast("Category '$trimmedName' already exists.")
                return@launch
            }
            val displayOrder = budgetCategories.value.size
            repository.insertBudgetCategory(BudgetCategoryEntity(trimmedName, displayOrder))
            showToast("Added budget category '$trimmedName'")
        }
    }

    fun deleteBudgetCategory(categoryName: String) {
        viewModelScope.launch {
            repository.deleteBudgetCategory(BudgetCategoryEntity(categoryName, 0))
            // Cascade delete items
            val itemsToDelete = budgetItems.value.filter { it.category == categoryName }
            itemsToDelete.forEach { repository.deleteBudgetItemById(it.id) }
            showToast("Deleted category and all its items")
        }
    }

    fun renameBudgetCategory(oldName: String, newName: String) {
        viewModelScope.launch {
            val trimmedNew = newName.trim()
            if (trimmedNew.isEmpty() || oldName == trimmedNew) return@launch
            
            val existing = budgetCategories.value.any { it.name.lowercase() == trimmedNew.lowercase() }
            if (existing) {
                showToast("Category '$trimmedNew' already exists.")
                return@launch
            }

            // Get original order
            val oldCatObj = budgetCategories.value.find { it.name == oldName }
            val displayOrder = oldCatObj?.displayOrder ?: 0

            // Replace category
            repository.deleteBudgetCategory(BudgetCategoryEntity(oldName, 0))
            repository.insertBudgetCategory(BudgetCategoryEntity(trimmedNew, displayOrder))

            // Update items category key
            budgetItems.value.filter { it.category == oldName }.forEach { item ->
                repository.insertBudgetItem(item.copy(category = trimmedNew))
            }
            showToast("Renamed to '$trimmedNew'")
        }
    }

    fun addBudgetItem(item: String, category: String, cost: Double, status: String) {
        viewModelScope.launch {
            val trimmedItem = item.trim()
            if (trimmedItem.isEmpty()) {
                showToast("Please enter item name.")
                return@launch
            }
            val id = "b_" + System.currentTimeMillis().toString()
            val order = budgetItems.value.filter { it.category == category }.size
            repository.insertBudgetItem(BudgetItemEntity(id, category, trimmedItem, cost, status, order))
            showToast("Added item '$trimmedItem'")
        }
    }

    fun updateBudgetItem(id: String, item: String, category: String, cost: Double, status: String) {
        viewModelScope.launch {
            val existing = budgetItems.value.find { it.id == id }
            val order = existing?.displayOrder ?: 0
            repository.insertBudgetItem(BudgetItemEntity(id, category, item, cost, status, order))
        }
    }

    fun deleteBudgetItem(id: String) {
        viewModelScope.launch {
            repository.deleteBudgetItemById(id)
            showToast("Item deleted")
        }
    }

    // --- Itinerary Section Actions ---

    fun addItineraryCategory(name: String) {
        viewModelScope.launch {
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) {
                showToast("Please enter a category name.")
                return@launch
            }
            val existing = itineraryCategories.value.any { it.name.lowercase() == trimmedName.lowercase() }
            if (existing) {
                showToast("Category '$trimmedName' already exists.")
                return@launch
            }
            val displayOrder = itineraryCategories.value.size
            repository.insertItineraryCategory(ItineraryCategoryEntity(trimmedName, displayOrder))
            showToast("Added timeline category '$trimmedName'")
        }
    }

    fun deleteItineraryCategory(categoryName: String) {
        viewModelScope.launch {
            repository.deleteItineraryCategory(ItineraryCategoryEntity(categoryName, 0))
            itineraryTasks.value.filter { it.day == categoryName }.forEach { task ->
                repository.deleteItineraryTaskById(task.id)
            }
            showToast("Category and its tasks deleted")
        }
    }

    fun renameItineraryCategory(oldName: String, newName: String) {
        viewModelScope.launch {
            val trimmedNew = newName.trim()
            if (trimmedNew.isEmpty() || oldName == trimmedNew) return@launch
            
            val existing = itineraryCategories.value.any { it.name.lowercase() == trimmedNew.lowercase() }
            if (existing) {
                showToast("Category '$trimmedNew' already exists.")
                return@launch
            }

            val oldCatObj = itineraryCategories.value.find { it.name == oldName }
            val displayOrder = oldCatObj?.displayOrder ?: 0

            repository.deleteItineraryCategory(ItineraryCategoryEntity(oldName, 0))
            repository.insertItineraryCategory(ItineraryCategoryEntity(trimmedNew, displayOrder))

            itineraryTasks.value.filter { it.day == oldName }.forEach { task ->
                repository.insertItineraryTask(task.copy(day = trimmedNew))
            }
            showToast("Renamed to '$trimmedNew'")
        }
    }

    fun addItineraryTask(task: String, day: String) {
        viewModelScope.launch {
            val trimmedTask = task.trim()
            if (trimmedTask.isEmpty()) {
                showToast("Please enter task description.")
                return@launch
            }
            val id = "t_" + System.currentTimeMillis().toString()
            val order = itineraryTasks.value.filter { it.day == day }.size
            repository.insertItineraryTask(ItineraryTaskEntity(id, day, trimmedTask, false, order))
            showToast("Task added")
        }
    }

    fun toggleItineraryTask(task: ItineraryTaskEntity) {
        viewModelScope.launch {
            repository.insertItineraryTask(task.copy(done = !task.done))
        }
    }

    fun updateItineraryTaskText(task: ItineraryTaskEntity, newText: String) {
        viewModelScope.launch {
            repository.insertItineraryTask(task.copy(task = newText))
        }
    }

    fun deleteItineraryTask(id: String) {
        viewModelScope.launch {
            repository.deleteItineraryTaskById(id)
            showToast("Task deleted")
        }
    }

    // --- Import / Export Json API ---

    suspend fun getBackupJson(): String {
        val items = repository.budgetItems.first()
        val cats = repository.budgetCategories.first()
        val tasks = repository.itineraryTasks.first()
        val days = repository.itineraryCategories.first()

        val backup = WeddingBackupJson(
            budgetItems = items.map { BudgetItemJson(it.id, it.category, it.item, it.cost, it.status, it.displayOrder) },
            budgetCategories = cats.map { it.name },
            itinerary = tasks.map { ItineraryTaskJson(it.id, it.day, it.task, it.done, it.displayOrder) },
            categories = days.map { it.name }
        )

        val adapter = moshi.adapter(WeddingBackupJson::class.java).indent("  ")
        return adapter.toJson(backup)
    }

    private fun extractRootJsonObject(input: String): String? {
        val start = input.indexOf('{')
        if (start == -1) return null
        var depth = 0
        var inString = false
        var escape = false
        for (i in start until input.length) {
            val c = input[i]
            if (escape) {
                escape = false
                continue
            }
            if (c == '\\') {
                if (inString) escape = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return input.substring(start, i + 1)
                    }
                }
            }
        }
        return null
    }

    fun importBackupJson(jsonString: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                val adapter = moshi.adapter(WeddingBackupJson::class.java)
                val backup = try {
                    adapter.fromJson(jsonString)
                } catch (e: Exception) {
                    // Attempt recovery if the JSON has leftover trailing data from an overwrite bug
                    val sanitized = extractRootJsonObject(jsonString)
                    if (sanitized != null) {
                        adapter.fromJson(sanitized)
                    } else {
                        throw e
                    }
                }
                if (backup == null) {
                    showToast("Error: Data is corrupt or invalid.")
                    return@launch
                }

                val newCats = backup.budgetCategories.mapIndexed { index, name ->
                    BudgetCategoryEntity(name, index)
                }
                val newItems = backup.budgetItems.map {
                    BudgetItemEntity(it.id, it.category, it.item, it.cost, it.status, it.displayOrder)
                }
                val newItineraryCats = backup.categories.mapIndexed { index, name ->
                    ItineraryCategoryEntity(name, index)
                }
                val newTasks = backup.itinerary.map {
                    ItineraryTaskEntity(it.id, it.day, it.task, it.done, it.displayOrder)
                }

                repository.clearAndImport(newCats, newItems, newItineraryCats, newTasks)
                showToast("Perfect! Data imported successfully.")
                onSuccess()
            } catch (e: Exception) {
                e.printStackTrace()
                showToast("Import failed. Make sure it is a valid .json wedding plan.")
            }
        }
    }

    // --- Reordering Actions ---

    fun moveBudgetCategory(categoryName: String, up: Boolean) {
        viewModelScope.launch {
            val list = budgetCategories.value.sortedBy { it.displayOrder }
            val index = list.indexOfFirst { it.name == categoryName }
            if (index == -1) return@launch
            val targetIndex = if (up) index - 1 else index + 1
            if (targetIndex in list.indices) {
                val item1 = list[index]
                val item2 = list[targetIndex]
                repository.insertBudgetCategory(item1.copy(displayOrder = item2.displayOrder))
                repository.insertBudgetCategory(item2.copy(displayOrder = item1.displayOrder))
            }
        }
    }

    fun moveBudgetItem(itemId: String, up: Boolean) {
        viewModelScope.launch {
            val item1 = budgetItems.value.find { it.id == itemId } ?: return@launch
            val list = budgetItems.value.filter { it.category == item1.category }.sortedBy { it.displayOrder }
            val index = list.indexOfFirst { it.id == itemId }
            if (index == -1) return@launch
            val targetIndex = if (up) index - 1 else index + 1
            if (targetIndex in list.indices) {
                val item2 = list[targetIndex]
                repository.insertBudgetItem(item1.copy(displayOrder = item2.displayOrder))
                repository.insertBudgetItem(item2.copy(displayOrder = item1.displayOrder))
            }
        }
    }

    fun moveItineraryCategory(categoryName: String, up: Boolean) {
        viewModelScope.launch {
            val list = itineraryCategories.value.sortedBy { it.displayOrder }
            val index = list.indexOfFirst { it.name == categoryName }
            if (index == -1) return@launch
            val targetIndex = if (up) index - 1 else index + 1
            if (targetIndex in list.indices) {
                val item1 = list[index]
                val item2 = list[targetIndex]
                repository.insertItineraryCategory(item1.copy(displayOrder = item2.displayOrder))
                repository.insertItineraryCategory(item2.copy(displayOrder = item1.displayOrder))
            }
        }
    }

    fun moveItineraryTask(taskId: String, up: Boolean) {
        viewModelScope.launch {
            val item1 = itineraryTasks.value.find { it.id == taskId } ?: return@launch
            val list = itineraryTasks.value.filter { it.day == item1.day }.sortedBy { it.displayOrder }
            val index = list.indexOfFirst { it.id == taskId }
            if (index == -1) return@launch
            val targetIndex = if (up) index - 1 else index + 1
            if (targetIndex in list.indices) {
                val item2 = list[targetIndex]
                repository.insertItineraryTask(item1.copy(displayOrder = item2.displayOrder))
                repository.insertItineraryTask(item2.copy(displayOrder = item1.displayOrder))
            }
        }
    }

    fun updateBudgetCategoryOrder(list: List<BudgetCategoryEntity>) {
        viewModelScope.launch {
            list.forEachIndexed { index, entity ->
                repository.insertBudgetCategory(entity.copy(displayOrder = index))
            }
        }
    }

    fun updateBudgetItemOrder(list: List<BudgetItemEntity>) {
        viewModelScope.launch {
            list.forEachIndexed { index, entity ->
                repository.insertBudgetItem(entity.copy(displayOrder = index))
            }
        }
    }

    fun updateItineraryCategoryOrder(list: List<ItineraryCategoryEntity>) {
        viewModelScope.launch {
            list.forEachIndexed { index, entity ->
                repository.insertItineraryCategory(entity.copy(displayOrder = index))
            }
        }
    }

    fun updateItineraryTaskOrder(list: List<ItineraryTaskEntity>) {
        viewModelScope.launch {
            list.forEachIndexed { index, entity ->
                repository.insertItineraryTask(entity.copy(displayOrder = index))
            }
        }
    }
}
