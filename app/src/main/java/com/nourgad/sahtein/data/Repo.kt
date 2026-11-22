package com.nourgad.sahtein.data

import android.content.Context
import androidx.room.withTransaction
import com.nourgad.sahtein.domain.Calc
import com.nourgad.sahtein.domain.ExerciseDb
import com.nourgad.sahtein.domain.Food
import com.nourgad.sahtein.notify.Alarms
import java.time.LocalDate

fun todayEpoch(): Long = LocalDate.now().toEpochDay()

data class SetDraft(val exerciseId: String, val reps: Int, val weightKg: Double)

class Repo(private val context: Context) {
    private val db = AppDb.get(context)
    val dao = db.dao()

    val profile = dao.profile()
    val slots = dao.slots()

    suspend fun completeOnboarding(profile: Profile, slots: List<MealSlot>) {
        db.withTransaction {
            dao.saveProfile(profile)
            dao.clearSlots()
            dao.insertSlots(slots)
            dao.saveWeight(WeightEntry(profile.startEpochDay, profile.currentWeight))
        }
        Alarms.scheduleAll(context)
    }

    suspend fun saveProfile(p: Profile) = dao.saveProfile(p)

    suspend fun saveSlots(slots: List<MealSlot>) {
        // Keep existing slot ids so past logs stay linked to their meal.
        db.withTransaction {
            val keep = slots.filter { it.id != 0L }.map { it.id }.toSet()
            dao.slotsNow().filter { it.id !in keep }.forEach { dao.deleteSlot(it) }
            val ordered = slots.mapIndexed { i, s -> s.copy(sortOrder = i) }
            ordered.filter { it.id != 0L }.forEach { dao.updateSlot(it) }
            dao.insertSlots(ordered.filter { it.id == 0L })
        }
        Alarms.scheduleAll(context)
    }

    fun foodLog(day: Long, slotId: Long, food: Food, qty: Double, unit: String, method: String): FoodLog {
        val grams = food.gramsFor(unit, qty)
        val k = grams / 100.0
        return FoodLog(
            epochDay = day, slotId = slotId, foodId = food.id, name = food.ar + "|" + food.en,
            qty = qty, unit = unit, grams = grams,
            kcal = food.kcal * k, protein = food.p * k, carbs = food.c * k, fat = food.f * k, method = method,
        )
    }

    suspend fun addLogs(logs: List<FoodLog>) = dao.insertLogs(logs)

    suspend fun addCustom(day: Long, slotId: Long, name: String, kcal: Double, p: Double, c: Double, f: Double) =
        dao.insertLogs(listOf(FoodLog(epochDay = day, slotId = slotId, foodId = "custom", name = "$name|$name",
            qty = 1.0, unit = "piece", grams = 0.0, kcal = kcal, protein = p, carbs = c, fat = f, method = "custom")))

    suspend fun copyFromDay(fromDay: Long, toDay: Long, slotId: Long): Int {
        val src = dao.logsForNow(fromDay).filter { it.slotId == slotId }
        dao.insertLogs(src.map { it.copy(id = 0, epochDay = toDay, method = "copy", createdAt = System.currentTimeMillis()) })
        return src.size
    }

    suspend fun deleteLog(log: FoodLog) = dao.deleteLog(log)

    suspend fun logWeight(kg: Double) {
        dao.saveWeight(WeightEntry(todayEpoch(), kg))
        dao.profileNow()?.let { dao.saveProfile(it.copy(currentWeight = kg)) }
    }

    suspend fun saveWorkout(title: String, minutes: Int, sets: List<SetDraft>): Double {
        val p = dao.profileNow() ?: return 0.0
        val mets = sets.mapNotNull { ExerciseDb.byId[it.exerciseId]?.met }
        val met = if (mets.isEmpty()) 5.0 else mets.average()
        val kcal = Calc.workoutKcal(met, p.currentWeight, minutes.toDouble())
        val day = todayEpoch()
        val id = dao.insertSession(WorkoutSession(epochDay = day, title = title, minutes = minutes, kcal = kcal))
        val numbering = HashMap<String, Int>()
        dao.insertSets(sets.map { s ->
            val n = (numbering[s.exerciseId] ?: 0) + 1
            numbering[s.exerciseId] = n
            SetLog(sessionId = id, epochDay = day, exerciseId = s.exerciseId, setNo = n, reps = s.reps, weightKg = s.weightKg)
        })
        return kcal
    }

    suspend fun lastSets(exerciseId: String) = dao.lastSetsFor(exerciseId)

    suspend fun wipe() {
        Alarms.cancelAll(context) // before deleting the slots, so their alarms can be found
        db.withTransaction {
            dao.clearLogs(); dao.clearWeights(); dao.clearSessions(); dao.clearSets(); dao.clearSlots(); dao.clearProfile()
            dao.clearWater(); dao.clearSupplements(); dao.clearSupplementLogs(); dao.clearMeasurements()
            dao.clearRecipes(); dao.clearAllRecipeItems()
        }
        java.io.File(context.filesDir, "progress").deleteRecursively()
    }

    // ---------- water ----------
    suspend fun addWater(ml: Int, day: Long = todayEpoch()) = dao.insertWater(WaterLog(epochDay = day, ml = ml))
    suspend fun deleteWater(w: WaterLog) = dao.deleteWater(w)

    // ---------- supplements ----------
    suspend fun saveSupplement(s: Supplement) { dao.saveSupplement(s); Alarms.scheduleAll(context) }
    suspend fun deleteSupplement(s: Supplement) { Alarms.cancelSupplement(context, s.id); dao.deleteSupplement(s) }

    /** Marks a supplement as taken today; a protein shake also goes into the food log. */
    suspend fun takeSupplement(id: Long, day: Long = todayEpoch()) {
        if (dao.supplementTaken(day, id) > 0) return
        val s = dao.supplement(id) ?: return
        dao.insertSupplementLog(SupplementLog(epochDay = day, supplementId = id))
        val food = com.nourgad.sahtein.domain.FoodDb.byId[s.foodId]
        if (food != null) {
            val slot = currentSlotFor(dao.slotsNow())
            if (slot != null) dao.insertLogs(listOf(foodLog(day, slot.id, food, s.qty, food.units.first().first, "supplement")))
        }
    }

    suspend fun untakeSupplement(id: Long, day: Long = todayEpoch()) = dao.untakeSupplement(day, id)

    // ---------- measurements ----------
    suspend fun saveMeasurement(m: Measurement) = dao.saveMeasurement(m)
    suspend fun deleteMeasurement(m: Measurement) {
        m.photoPath?.let { java.io.File(it).delete() }
        dao.deleteMeasurement(m)
    }

    // ---------- recipes ----------
    suspend fun saveRecipe(recipe: Recipe, items: List<RecipeItem>): Long = db.withTransaction {
        val id = if (recipe.id == 0L) dao.insertRecipe(recipe) else { dao.updateRecipe(recipe); recipe.id }
        dao.clearRecipeItems(id)
        dao.insertRecipeItems(items.map { it.copy(id = 0, recipeId = id) })
        id
    }

    suspend fun deleteRecipe(id: Long) = db.withTransaction { dao.clearRecipeItems(id); dao.deleteRecipe(id) }

    // ---------- Ramadan mode: swap the meal plan, keep the normal one to restore later ----------
    suspend fun setRamadan(on: Boolean, settings: AppSettings, names: Triple<String, String, String>) {
        val current = dao.slotsNow()
        if (on) {
            val iftar = settings.iftarMinute
            val snack = (iftar + 180) % 1440
            val suhoor = settings.suhoorMinute
            val already = current.firstOrNull { it.name == names.first }
            if (already != null) {
                // Already in Ramadan mode: only move the times, keep the meals (and their logs).
                current.forEach { slot ->
                    val m = when (slot.name) { names.first -> iftar; names.second -> snack; names.third -> suhoor; else -> slot.minuteOfDay }
                    dao.updateSlot(slot.copy(minuteOfDay = m))
                }
                Alarms.scheduleAll(context)
                return
            }
            Prefs.saveNormalSlots(context, current)
            db.withTransaction {
                dao.clearSlots()
                dao.insertSlots(listOf(
                    MealSlot(name = names.first, minuteOfDay = iftar, pct = 50, sortOrder = 0, remindBefore = 15),
                    MealSlot(name = names.second, minuteOfDay = snack, pct = 15, sortOrder = 1),
                    MealSlot(name = names.third, minuteOfDay = suhoor, pct = 35, sortOrder = 2, remindBefore = 30),
                ))
            }
        } else {
            val normal = Prefs.normalSlots(context)
            if (normal.isNotEmpty()) db.withTransaction { dao.clearSlots(); dao.putSlots(normal) }
        }
        Alarms.scheduleAll(context)
    }
}

/** FoodLog.name stores "arabic|english"; pick by language. */
fun FoodLog.displayName(arabic: Boolean): String {
    val parts = name.split('|')
    return if (arabic) parts.first() else parts.getOrElse(1) { parts.first() }
}

/** The meal closest to now: the last one whose time has come (up to 1 h early), else the first. */
fun currentSlotFor(slots: List<MealSlot>): MealSlot? {
    val now = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    return slots.lastOrNull { it.minuteOfDay <= now + 60 } ?: slots.firstOrNull()
}
