package com.example.data

import kotlinx.coroutines.flow.Flow

class WeddingRepository(private val weddingDao: WeddingDao) {

    val budgetCategories: Flow<List<BudgetCategoryEntity>> = weddingDao.getBudgetCategories()
    val budgetItems: Flow<List<BudgetItemEntity>> = weddingDao.getBudgetItems()
    val itineraryCategories: Flow<List<ItineraryCategoryEntity>> = weddingDao.getItineraryCategories()
    val itineraryTasks: Flow<List<ItineraryTaskEntity>> = weddingDao.getItineraryTasks()

    suspend fun insertBudgetCategory(category: BudgetCategoryEntity) {
        weddingDao.insertBudgetCategory(category)
    }

    suspend fun deleteBudgetCategory(category: BudgetCategoryEntity) {
        weddingDao.deleteBudgetCategory(category)
    }

    suspend fun insertBudgetItem(item: BudgetItemEntity) {
        weddingDao.insertBudgetItem(item)
    }

    suspend fun deleteBudgetItemById(id: String) {
        weddingDao.deleteBudgetItemById(id)
    }

    suspend fun insertItineraryCategory(category: ItineraryCategoryEntity) {
        weddingDao.insertItineraryCategory(category)
    }

    suspend fun deleteItineraryCategory(category: ItineraryCategoryEntity) {
        weddingDao.deleteItineraryCategory(category)
    }

    suspend fun insertItineraryTask(task: ItineraryTaskEntity) {
        weddingDao.insertItineraryTask(task)
    }

    suspend fun deleteItineraryTaskById(id: String) {
        weddingDao.deleteItineraryTaskById(id)
    }

    suspend fun clearAndImport(
        budgetCategories: List<BudgetCategoryEntity>,
        budgetItems: List<BudgetItemEntity>,
        itineraryCategories: List<ItineraryCategoryEntity>,
        itineraryTasks: List<ItineraryTaskEntity>
    ) {
        weddingDao.clearAndImport(budgetCategories, budgetItems, itineraryCategories, itineraryTasks)
    }

    suspend fun populateDefaultDataIfEmpty(
        defaultBudgetCats: List<BudgetCategoryEntity>,
        defaultBudgetItems: List<BudgetItemEntity>,
        defaultItineraryCats: List<ItineraryCategoryEntity>,
        defaultItineraryTasks: List<ItineraryTaskEntity>
    ) {
        // We will perform check and insertion inside a suspend block
        // Checked in ViewModel or here
        defaultBudgetCats.forEach { weddingDao.insertBudgetCategory(it) }
        defaultBudgetItems.forEach { weddingDao.insertBudgetItem(it) }
        defaultItineraryCats.forEach { weddingDao.insertItineraryCategory(it) }
        defaultItineraryTasks.forEach { weddingDao.insertItineraryTask(it) }
    }
}
