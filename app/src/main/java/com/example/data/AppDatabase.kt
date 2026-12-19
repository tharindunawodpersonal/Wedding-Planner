package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WeddingDao {
    @Query("SELECT * FROM budget_categories ORDER BY displayOrder ASC")
    fun getBudgetCategories(): Flow<List<BudgetCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgetCategory(category: BudgetCategoryEntity)

    @Delete
    suspend fun deleteBudgetCategory(category: BudgetCategoryEntity)

    @Query("SELECT * FROM budget_items ORDER BY displayOrder ASC")
    fun getBudgetItems(): Flow<List<BudgetItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgetItem(item: BudgetItemEntity)

    @Query("DELETE FROM budget_items WHERE id = :id")
    suspend fun deleteBudgetItemById(id: String)

    @Query("SELECT * FROM itinerary_categories ORDER BY displayOrder ASC")
    fun getItineraryCategories(): Flow<List<ItineraryCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItineraryCategory(category: ItineraryCategoryEntity)

    @Delete
    suspend fun deleteItineraryCategory(category: ItineraryCategoryEntity)

    @Query("SELECT * FROM itinerary_tasks ORDER BY displayOrder ASC")
    fun getItineraryTasks(): Flow<List<ItineraryTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItineraryTask(task: ItineraryTaskEntity)

    @Query("DELETE FROM itinerary_tasks WHERE id = :id")
    suspend fun deleteItineraryTaskById(id: String)

    @Query("DELETE FROM budget_categories")
    suspend fun clearBudgetCategories()

    @Query("DELETE FROM budget_items")
    suspend fun clearBudgetItems()

    @Query("DELETE FROM itinerary_categories")
    suspend fun clearItineraryCategories()

    @Query("DELETE FROM itinerary_tasks")
    suspend fun clearItineraryTasks()

    @Transaction
    suspend fun clearAndImport(
        budgetCategories: List<BudgetCategoryEntity>,
        budgetItems: List<BudgetItemEntity>,
        itineraryCategories: List<ItineraryCategoryEntity>,
        itineraryTasks: List<ItineraryTaskEntity>
    ) {
        clearBudgetCategories()
        clearBudgetItems()
        clearItineraryCategories()
        clearItineraryTasks()

        budgetCategories.forEach { insertBudgetCategory(it) }
        budgetItems.forEach { insertBudgetItem(it) }
        itineraryCategories.forEach { insertItineraryCategory(it) }
        itineraryTasks.forEach { insertItineraryTask(it) }
    }
}

@Database(
    entities = [
        BudgetCategoryEntity::class,
         BudgetItemEntity::class,
         ItineraryCategoryEntity::class,
         ItineraryTaskEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun weddingDao(): WeddingDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wedding_planner_db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
