package com.nourgad.sahtein.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import com.nourgad.sahtein.domain.Activity
import com.nourgad.sahtein.domain.Calc
import com.nourgad.sahtein.domain.Plan
import kotlinx.coroutines.flow.Flow

@Entity
data class Profile(
    @PrimaryKey val id: Int = 1,
    val female: Boolean,
    val birthYear: Int,
    val heightCm: Double,
    val startWeight: Double,
    val currentWeight: Double,
    val goalWeight: Double,
    val activity: Int,
    val paceKgWeek: Double,
    val summaryMinute: Int = 22 * 60,
    val workoutAddBackPct: Int = 0,
    val startEpochDay: Long,
    @androidx.room.ColumnInfo(defaultValue = "BALANCED") val dietStyle: String = "BALANCED",
) {
    fun plan(): Plan = Calc.plan(
        female, birthYear, heightCm, currentWeight, goalWeight,
        Activity.entries[activity.coerceIn(0, Activity.entries.size - 1)], paceKgWeek,
        style = com.nourgad.sahtein.domain.DietStyle.from(dietStyle),
    )
}

@Entity
data class MealSlot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val minuteOfDay: Int,
    val pct: Int,
    val reminderOn: Boolean = true,
    val sortOrder: Int,
    /** Minutes before the meal time to remind (0 = at the meal time). */
    @ColumnInfo(defaultValue = "0") val remindBefore: Int = 0,
)

@Entity
data class FoodLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val slotId: Long,
    val foodId: String, // FoodDb id, or "custom"
    val name: String,
    val qty: Double,
    val unit: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val method: String, // search / voice / recent / custom / copy
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity
data class WeightEntry(
    @PrimaryKey val epochDay: Long,
    val kg: Double,
)

@Entity
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val title: String,
    val minutes: Int,
    val kcal: Double,
)

@Entity
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val epochDay: Long,
    val exerciseId: String,
    val setNo: Int,
    val reps: Int,
    val weightKg: Double,
)

@Entity
data class WaterLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val ml: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

/** A supplement the user takes on a schedule (creatine, protein shake, vitamins…). */
@Entity
data class Supplement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String, // creatine / protein / other
    val dose: String,
    val minuteOfDay: Int,
    val enabled: Boolean = true,
    /** Food added to the log when taken (e.g. "whey"), empty for none. */
    val foodId: String = "",
    val qty: Double = 1.0,
)

@Entity
data class SupplementLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val supplementId: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity
data class Measurement(
    @PrimaryKey val epochDay: Long,
    val waistCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val hipCm: Double? = null,
    val thighCm: Double? = null,
    /** Progress photo stored privately inside the app, or null. */
    val photoPath: String? = null,
)

@Entity
data class Recipe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val servings: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity
data class RecipeItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val foodId: String,
    val name: String,
    val qty: Double,
    val unit: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
)

@Dao
interface AppDao {
    // Profile
    @Query("SELECT * FROM Profile WHERE id = 1")
    fun profile(): Flow<Profile?>

    @Query("SELECT * FROM Profile WHERE id = 1")
    suspend fun profileNow(): Profile?

    @Upsert
    suspend fun saveProfile(p: Profile)

    // Slots
    @Query("SELECT * FROM MealSlot ORDER BY sortOrder")
    fun slots(): Flow<List<MealSlot>>

    @Query("SELECT * FROM MealSlot ORDER BY sortOrder")
    suspend fun slotsNow(): List<MealSlot>

    @Query("SELECT * FROM MealSlot WHERE id = :id")
    suspend fun slot(id: Long): MealSlot?

    @Insert
    suspend fun insertSlots(slots: List<MealSlot>)

    @Update
    suspend fun updateSlot(slot: MealSlot)

    @Delete
    suspend fun deleteSlot(slot: MealSlot)

    @Query("DELETE FROM MealSlot")
    suspend fun clearSlots()

    // Food logs
    @Query("SELECT * FROM FoodLog WHERE epochDay = :day ORDER BY createdAt")
    fun logsFor(day: Long): Flow<List<FoodLog>>

    @Query("SELECT * FROM FoodLog WHERE epochDay = :day ORDER BY createdAt")
    suspend fun logsForNow(day: Long): List<FoodLog>

    @Query("SELECT * FROM FoodLog WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    fun logsBetween(from: Long, to: Long): Flow<List<FoodLog>>

    @Query("SELECT * FROM FoodLog WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, createdAt")
    suspend fun logsBetweenNow(from: Long, to: Long): List<FoodLog>

    @Query("SELECT * FROM FoodLog ORDER BY createdAt DESC LIMIT 200")
    fun recentLogs(): Flow<List<FoodLog>>

    @Query("SELECT DISTINCT epochDay FROM FoodLog ORDER BY epochDay DESC")
    fun loggedDays(): Flow<List<Long>>

    @Insert
    suspend fun insertLogs(logs: List<FoodLog>)

    @Delete
    suspend fun deleteLog(log: FoodLog)

    // Weight
    @Query("SELECT * FROM WeightEntry ORDER BY epochDay")
    fun weights(): Flow<List<WeightEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveWeight(w: WeightEntry)

    // Workouts
    @Query("SELECT * FROM WorkoutSession ORDER BY epochDay DESC, id DESC")
    fun sessions(): Flow<List<WorkoutSession>>

    @Insert
    suspend fun insertSession(s: WorkoutSession): Long

    @Insert
    suspend fun insertSets(sets: List<SetLog>)

    @Query("SELECT * FROM SetLog WHERE exerciseId = :exerciseId AND sessionId = (SELECT MAX(sessionId) FROM SetLog WHERE exerciseId = :exerciseId) ORDER BY setNo")
    suspend fun lastSetsFor(exerciseId: String): List<SetLog>

    @Query("SELECT MAX(weightKg) FROM SetLog WHERE exerciseId = :exerciseId")
    suspend fun bestWeight(exerciseId: String): Double?

    @Query("SELECT * FROM SetLog")
    fun allSets(): Flow<List<SetLog>>

    // Water
    @Query("SELECT * FROM WaterLog ORDER BY epochDay, createdAt")
    fun water(): Flow<List<WaterLog>>

    @Query("SELECT COALESCE(SUM(ml), 0) FROM WaterLog WHERE epochDay = :day")
    suspend fun waterForDay(day: Long): Int

    @Insert
    suspend fun insertWater(w: WaterLog)

    @Delete
    suspend fun deleteWater(w: WaterLog)

    // Supplements
    @Query("SELECT * FROM Supplement ORDER BY minuteOfDay")
    fun supplements(): Flow<List<Supplement>>

    @Query("SELECT * FROM Supplement ORDER BY minuteOfDay")
    suspend fun supplementsNow(): List<Supplement>

    @Query("SELECT * FROM Supplement WHERE id = :id")
    suspend fun supplement(id: Long): Supplement?

    @Upsert
    suspend fun saveSupplement(s: Supplement): Long

    @Delete
    suspend fun deleteSupplement(s: Supplement)

    @Query("SELECT * FROM SupplementLog ORDER BY epochDay")
    fun supplementLogs(): Flow<List<SupplementLog>>

    @Query("SELECT COUNT(*) FROM SupplementLog WHERE epochDay = :day AND supplementId = :id")
    suspend fun supplementTaken(day: Long, id: Long): Int

    @Insert
    suspend fun insertSupplementLog(l: SupplementLog)

    @Query("DELETE FROM SupplementLog WHERE epochDay = :day AND supplementId = :id")
    suspend fun untakeSupplement(day: Long, id: Long)

    // Measurements
    @Query("SELECT * FROM Measurement ORDER BY epochDay")
    fun measurements(): Flow<List<Measurement>>

    @Upsert
    suspend fun saveMeasurement(m: Measurement)

    @Delete
    suspend fun deleteMeasurement(m: Measurement)

    // Recipes
    @Query("SELECT * FROM Recipe ORDER BY name")
    fun recipes(): Flow<List<Recipe>>

    @Query("SELECT * FROM RecipeItem")
    fun recipeItems(): Flow<List<RecipeItem>>

    @Insert
    suspend fun insertRecipe(r: Recipe): Long

    @Update
    suspend fun updateRecipe(r: Recipe)

    @Insert
    suspend fun insertRecipeItems(items: List<RecipeItem>)

    @Query("DELETE FROM RecipeItem WHERE recipeId = :recipeId")
    suspend fun clearRecipeItems(recipeId: Long)

    @Query("DELETE FROM Recipe WHERE id = :id")
    suspend fun deleteRecipe(id: Long)

    // Backup: read everything at once
    @Query("SELECT * FROM MealSlot") suspend fun allSlots(): List<MealSlot>
    @Query("SELECT * FROM FoodLog") suspend fun allLogs(): List<FoodLog>
    @Query("SELECT * FROM WeightEntry") suspend fun allWeights(): List<WeightEntry>
    @Query("SELECT * FROM WorkoutSession") suspend fun allSessions(): List<WorkoutSession>
    @Query("SELECT * FROM SetLog") suspend fun allSetsNow(): List<SetLog>
    @Query("SELECT * FROM WaterLog") suspend fun allWater(): List<WaterLog>
    @Query("SELECT * FROM Supplement") suspend fun allSupplements(): List<Supplement>
    @Query("SELECT * FROM SupplementLog") suspend fun allSupplementLogs(): List<SupplementLog>
    @Query("SELECT * FROM Measurement") suspend fun allMeasurements(): List<Measurement>
    @Query("SELECT * FROM Recipe") suspend fun allRecipes(): List<Recipe>
    @Query("SELECT * FROM RecipeItem") suspend fun allRecipeItems(): List<RecipeItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSlots(x: List<MealSlot>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putLogs(x: List<FoodLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWeights(x: List<WeightEntry>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSessions(x: List<WorkoutSession>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSets(x: List<SetLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWater(x: List<WaterLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSupplements(x: List<Supplement>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSupplementLogs(x: List<SupplementLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMeasurements(x: List<Measurement>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRecipes(x: List<Recipe>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRecipeItems(x: List<RecipeItem>)

    // Reset
    @Query("DELETE FROM WaterLog") suspend fun clearWater()
    @Query("DELETE FROM Supplement") suspend fun clearSupplements()
    @Query("DELETE FROM SupplementLog") suspend fun clearSupplementLogs()
    @Query("DELETE FROM Measurement") suspend fun clearMeasurements()
    @Query("DELETE FROM Recipe") suspend fun clearRecipes()
    @Query("DELETE FROM RecipeItem") suspend fun clearAllRecipeItems()
    @Query("DELETE FROM FoodLog") suspend fun clearLogs()
    @Query("DELETE FROM WeightEntry") suspend fun clearWeights()
    @Query("DELETE FROM WorkoutSession") suspend fun clearSessions()
    @Query("DELETE FROM SetLog") suspend fun clearSets()
    @Query("DELETE FROM Profile") suspend fun clearProfile()
}

@Database(
    entities = [
        Profile::class, MealSlot::class, FoodLog::class, WeightEntry::class, WorkoutSession::class, SetLog::class,
        WaterLog::class, Supplement::class, SupplementLog::class, Measurement::class, Recipe::class, RecipeItem::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var instance: AppDb? = null

        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "sahtein.db")
                .build().also { instance = it }
        }
    }
}
