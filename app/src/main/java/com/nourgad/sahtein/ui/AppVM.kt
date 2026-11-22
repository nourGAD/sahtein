package com.nourgad.sahtein.ui

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nourgad.sahtein.data.AiClient
import com.nourgad.sahtein.data.AiItem
import com.nourgad.sahtein.data.AiQuota
import com.nourgad.sahtein.data.AppSettings
import com.nourgad.sahtein.data.Extra
import com.nourgad.sahtein.data.Measurement
import com.nourgad.sahtein.data.Prefs
import com.nourgad.sahtein.data.Recipe
import com.nourgad.sahtein.data.RecipeItem
import com.nourgad.sahtein.data.Supplement
import com.nourgad.sahtein.data.SupplementLog
import com.nourgad.sahtein.data.WaterLog
import com.nourgad.sahtein.data.FoodLog
import com.nourgad.sahtein.data.MealSlot
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.data.Repo
import com.nourgad.sahtein.data.SetDraft
import com.nourgad.sahtein.data.SetLog
import com.nourgad.sahtein.data.WeightEntry
import com.nourgad.sahtein.data.WorkoutSession
import com.nourgad.sahtein.data.todayEpoch
import com.nourgad.sahtein.domain.Food
import com.nourgad.sahtein.notify.Alarms
import com.nourgad.sahtein.widget.TodayWidget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileState(val loaded: Boolean, val profile: Profile?)

/** One row of the active workout. */
class ActiveSet(val exerciseId: String, reps: String, kg: String, done: Boolean = false) {
    val reps = mutableStateOf(reps)
    val kg = mutableStateOf(kg)
    val done = mutableStateOf(done)
}

class AppVM(app: Application) : AndroidViewModel(app) {
    val repo = Repo(app)
    private val dao = repo.dao

    val profile: StateFlow<ProfileState> = repo.profile.map { ProfileState(true, it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfileState(false, null))
    val slots: StateFlow<List<MealSlot>> = repo.slots.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val allLogs: StateFlow<List<FoodLog>> = dao.logsBetween(0, Long.MAX_VALUE).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recent: StateFlow<List<FoodLog>> = dao.recentLogs().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val weights: StateFlow<List<WeightEntry>> = dao.weights().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sessions: StateFlow<List<WorkoutSession>> = dao.sessions().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sets: StateFlow<List<SetLog>> = dao.allSets().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val ai = AiClient(app)
    val language = mutableStateOf(com.nourgad.sahtein.data.Prefs.language(app))

    fun isArabic(): Boolean = when (language.value) {
        "ar" -> true
        "en" -> false
        else -> com.nourgad.sahtein.domain.LangCtx.deviceIsArabic()
    }

    fun setLanguage(code: String) {
        language.value = code
        com.nourgad.sahtein.data.Prefs.setLanguage(getApplication(), code)
        viewModelScope.launch { TodayWidget.refresh(getApplication()) }
    }
    val aiQuota = mutableStateOf<AiQuota?>(null)

    // ---------- v0.3: extras ----------
    val settings = mutableStateOf(Prefs.settings(app))
    val water: StateFlow<List<WaterLog>> = dao.water().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val supplements: StateFlow<List<Supplement>> = dao.supplements().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val supplementLogs: StateFlow<List<SupplementLog>> = dao.supplementLogs().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val measurements: StateFlow<List<Measurement>> = dao.measurements().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recipes: StateFlow<List<Recipe>> = dao.recipes().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recipeItems: StateFlow<List<RecipeItem>> = dao.recipeItems().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Change settings, save them and re-plan every reminder. */
    fun updateSettings(change: (AppSettings) -> AppSettings) {
        val new = change(settings.value)
        settings.value = new
        Prefs.saveSettings(getApplication(), new)
        viewModelScope.launch { Alarms.scheduleAll(getApplication()) }
    }

    fun setRamadan(on: Boolean, names: Triple<String, String, String>) {
        updateSettings { it.copy(ramadanOn = on) }
        viewModelScope.launch { repo.setRamadan(on, settings.value, names) }
    }

    fun turnOn(extra: Extra) = when (extra) {
        Extra.WATER -> updateSettings { it.copy(waterOn = true) }
        Extra.TIPS -> updateSettings { it.copy(tipsOn = true) }
        Extra.CHALLENGES -> updateSettings { it.copy(challengesOn = true) }
        Extra.SUPPLEMENTS -> updateSettings { it.copy(supplementsOn = true) }
        Extra.MEASUREMENTS -> updateSettings { it.copy(measurementsOn = true) }
        Extra.RAMADAN -> Unit // needs the iftar time: handled in Settings
    }

    /** Hide a "try this" suggestion for a week. */
    fun snoozeSuggestion(extra: Extra) {
        Prefs.hideSuggestion(getApplication(), extra, todayEpoch() + 7)
        suggestionTick.value++
    }
    val suggestionTick = mutableStateOf(0)
    fun suggestionHidden(extra: Extra): Boolean = Prefs.suggestionHiddenUntil(getApplication(), extra) > todayEpoch()

    fun addWater(ml: Int) = viewModelScope.launch { repo.addWater(ml); TodayWidget.refresh(getApplication()) }
    fun deleteWater(w: WaterLog) = viewModelScope.launch { repo.deleteWater(w) }

    fun saveSupplement(s: Supplement) = viewModelScope.launch { repo.saveSupplement(s) }
    fun deleteSupplement(s: Supplement) = viewModelScope.launch { repo.deleteSupplement(s) }
    fun toggleSupplement(id: Long, taken: Boolean) = viewModelScope.launch {
        if (taken) repo.takeSupplement(id) else repo.untakeSupplement(id)
    }

    fun saveMeasurement(m: Measurement) = viewModelScope.launch { repo.saveMeasurement(m) }
    fun deleteMeasurement(m: Measurement) = viewModelScope.launch { repo.deleteMeasurement(m) }

    fun saveRecipe(r: Recipe, items: List<RecipeItem>, onSaved: (Long) -> Unit = {}) =
        viewModelScope.launch { onSaved(repo.saveRecipe(r, items)) }
    fun deleteRecipe(id: Long) = viewModelScope.launch { repo.deleteRecipe(id) }

    /** Logs [servings] of a saved recipe into a meal. */
    fun logRecipe(day: Long, slotId: Long, recipe: Recipe, items: List<RecipeItem>, servings: Double) = viewModelScope.launch {
        val k = servings / recipe.servings.coerceAtLeast(1)
        repo.addLogs(listOf(FoodLog(
            epochDay = day, slotId = slotId, foodId = "recipe:${recipe.id}", name = "${recipe.name}|${recipe.name}",
            qty = servings, unit = "serving", grams = items.sumOf { it.grams } * k,
            kcal = items.sumOf { it.kcal } * k, protein = items.sumOf { it.protein } * k,
            carbs = items.sumOf { it.carbs } * k, fat = items.sumOf { it.fat } * k, method = "recipe",
        )))
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun logIdea(day: Long, slotId: Long, idea: com.nourgad.sahtein.domain.MealIdea) = viewModelScope.launch {
        repo.addLogs(idea.items.mapNotNull { i ->
            com.nourgad.sahtein.domain.FoodDb.byId[i.foodId]?.let { repo.foodLog(day, slotId, it, i.qty, i.unit, "idea") }
        })
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun exportBackup(uri: android.net.Uri, done: (Boolean) -> Unit) = viewModelScope.launch {
        done(runCatching { com.nourgad.sahtein.data.Backup.export(getApplication(), uri) }.isSuccess)
    }

    fun importBackup(uri: android.net.Uri, done: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = runCatching { com.nourgad.sahtein.data.Backup.import(getApplication(), uri) }.getOrDefault(false)
        if (ok) {
            settings.value = Prefs.settings(getApplication())
            language.value = Prefs.language(getApplication())
        }
        done(ok)
    }

    init {
        // Keep the home-screen widget in sync with what's logged.
        viewModelScope.launch { allLogs.collect { TodayWidget.refresh(getApplication()) } }
    }

    fun refreshQuota() = viewModelScope.launch { ai.quota()?.let { aiQuota.value = it } }

    fun addAiItems(day: Long, slotId: Long, items: List<AiItem>, method: String) = viewModelScope.launch {
        repo.addLogs(items.map {
            FoodLog(
                epochDay = day, slotId = slotId, foodId = it.foodId.ifBlank { "ai" },
                name = "${it.nameAr.ifBlank { it.nameEn }}|${it.nameEn.ifBlank { it.nameAr }}",
                qty = it.grams, unit = "g", grams = it.grams,
                kcal = it.kcal, protein = it.protein, carbs = it.carbs, fat = it.fat, method = method,
            )
        })
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun addPer100(day: Long, slotId: Long, name: String, grams: Double, kcal100: Double, p100: Double, c100: Double, f100: Double) =
        viewModelScope.launch {
            val k = grams / 100.0
            repo.addLogs(listOf(FoodLog(
                epochDay = day, slotId = slotId, foodId = "barcode", name = "$name|$name", qty = grams, unit = "g", grams = grams,
                kcal = kcal100 * k, protein = p100 * k, carbs = c100 * k, fat = f100 * k, method = "barcode",
            )))
            Alarms.cancelFollowUp(getApplication(), slotId)
        }

    fun completeOnboarding(p: Profile, slots: List<MealSlot>) = viewModelScope.launch { repo.completeOnboarding(p, slots) }
    fun saveProfile(p: Profile) = viewModelScope.launch { repo.saveProfile(p); Alarms.scheduleAll(getApplication()) }
    fun saveSlots(s: List<MealSlot>) = viewModelScope.launch { repo.saveSlots(s) }

    fun addFood(day: Long, slotId: Long, food: Food, qty: Double, unit: String, method: String) = viewModelScope.launch {
        repo.addLogs(listOf(repo.foodLog(day, slotId, food, qty, unit, method)))
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun addMany(day: Long, slotId: Long, items: List<Triple<Food, Double, String>>, method: String) = viewModelScope.launch {
        repo.addLogs(items.map { (f, q, u) -> repo.foodLog(day, slotId, f, q, u, method) })
        Alarms.cancelFollowUp(getApplication(), slotId)
    }

    fun readd(day: Long, slotId: Long, log: FoodLog) = viewModelScope.launch {
        repo.addLogs(listOf(log.copy(id = 0, epochDay = day, slotId = slotId, method = "recent", createdAt = System.currentTimeMillis())))
    }

    fun addCustom(day: Long, slotId: Long, name: String, kcal: Double, p: Double, c: Double, f: Double) =
        viewModelScope.launch { repo.addCustom(day, slotId, name, kcal, p, c, f) }

    fun copyYesterday(day: Long, slotId: Long) = viewModelScope.launch { repo.copyFromDay(day - 1, day, slotId) }
    fun deleteLog(log: FoodLog) = viewModelScope.launch { repo.deleteLog(log) }
    fun logWeight(kg: Double) = viewModelScope.launch { repo.logWeight(kg) }
    fun wipe() = viewModelScope.launch { repo.wipe(); Prefs.saveSettings(getApplication(), AppSettings()); settings.value = AppSettings() }

    // ---------- Active workout ----------
    val activeTitle = mutableStateOf("")
    val activeSets = mutableStateListOf<ActiveSet>()
    val activeStart = mutableStateOf(0L)
    val lastSets = mutableStateOf<Map<String, List<SetLog>>>(emptyMap())

    fun startWorkout(title: String, exerciseIds: List<String>, defaultSets: (String) -> Int) {
        activeTitle.value = title
        activeSets.clear()
        activeStart.value = System.currentTimeMillis()
        viewModelScope.launch {
            val last = exerciseIds.associateWith { repo.lastSets(it) }
            lastSets.value = last
            exerciseIds.forEach { id ->
                val prev = last[id].orEmpty()
                repeat(defaultSets(id)) { i ->
                    val p = prev.getOrNull(i)
                    activeSets += ActiveSet(id, p?.reps?.toString() ?: "", p?.weightKg?.let { if (it > 0) fmt(it) else "" } ?: "")
                }
            }
        }
    }

    fun addSet(exerciseId: String) {
        val idx = activeSets.indexOfLast { it.exerciseId == exerciseId }
        val prev = activeSets.getOrNull(idx)
        activeSets.add(idx + 1, ActiveSet(exerciseId, prev?.reps?.value ?: "", prev?.kg?.value ?: ""))
    }

    fun finishWorkout(onSaved: (Double) -> Unit) {
        val done = activeSets.filter { it.done.value }.map {
            SetDraft(it.exerciseId, it.reps.value.toIntOrNull() ?: 0, it.kg.value.toDoubleOrNull() ?: 0.0)
        }
        val minutes = ((System.currentTimeMillis() - activeStart.value) / 60_000L).toInt().coerceAtLeast(1)
        val title = activeTitle.value
        viewModelScope.launch {
            val kcal = if (done.isEmpty()) 0.0 else repo.saveWorkout(title, minutes, done)
            activeSets.clear()
            activeTitle.value = ""
            onSaved(kcal)
        }
    }

    fun today() = todayEpoch()
}
