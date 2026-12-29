package com.nourgad.sahtein.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.nourgad.sahtein.notify.Alarms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup to / restore from one JSON file the user saves wherever they like (Drive, Downloads, WhatsApp…).
 * Progress photos are not included (they stay on the phone).
 */
object Backup {
    private const val VERSION = 2

    private fun JSONObject.dOrNull(k: String): Double? = if (isNull(k) || !has(k)) null else optDouble(k)
    private fun <T> arr(list: List<T>, f: (T) -> JSONObject) = JSONArray(list.map(f))
    private fun objs(j: JSONObject, k: String): List<JSONObject> =
        j.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()

    suspend fun export(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val text = exportJson(context)
        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            ?: error("cannot open file")
    }

    /** The whole backup as JSON text (also used for the cloud backup of signed-in users). */
    suspend fun exportJson(context: Context): String = withContext(Dispatchers.IO) {
        val dao = AppDb.get(context).dao()
        val root = JSONObject().put("app", "sahtein").put("version", VERSION).put("exportedAt", System.currentTimeMillis())
        dao.profileNow()?.let { p ->
            root.put("profile", JSONObject().put("female", p.female).put("birthYear", p.birthYear).put("heightCm", p.heightCm)
                .put("startWeight", p.startWeight).put("currentWeight", p.currentWeight).put("goalWeight", p.goalWeight)
                .put("activity", p.activity).put("paceKgWeek", p.paceKgWeek).put("summaryMinute", p.summaryMinute)
                .put("workoutAddBackPct", p.workoutAddBackPct).put("startEpochDay", p.startEpochDay))
        }
        root.put("settings", Prefs.settingsJson(context))
        root.put("slots", arr(dao.allSlots()) {
            JSONObject().put("id", it.id).put("name", it.name).put("minuteOfDay", it.minuteOfDay).put("pct", it.pct)
                .put("reminderOn", it.reminderOn).put("sortOrder", it.sortOrder).put("remindBefore", it.remindBefore)
        })
        root.put("logs", arr(dao.allLogs()) {
            JSONObject().put("id", it.id).put("epochDay", it.epochDay).put("slotId", it.slotId).put("foodId", it.foodId)
                .put("name", it.name).put("qty", it.qty).put("unit", it.unit).put("grams", it.grams).put("kcal", it.kcal)
                .put("protein", it.protein).put("carbs", it.carbs).put("fat", it.fat).put("method", it.method).put("createdAt", it.createdAt)
        })
        root.put("weights", arr(dao.allWeights()) { JSONObject().put("epochDay", it.epochDay).put("kg", it.kg) })
        root.put("sessions", arr(dao.allSessions()) {
            JSONObject().put("id", it.id).put("epochDay", it.epochDay).put("title", it.title).put("minutes", it.minutes).put("kcal", it.kcal)
        })
        root.put("sets", arr(dao.allSetsNow()) {
            JSONObject().put("id", it.id).put("sessionId", it.sessionId).put("epochDay", it.epochDay).put("exerciseId", it.exerciseId)
                .put("setNo", it.setNo).put("reps", it.reps).put("weightKg", it.weightKg)
        })
        root.put("water", arr(dao.allWater()) {
            JSONObject().put("id", it.id).put("epochDay", it.epochDay).put("ml", it.ml).put("createdAt", it.createdAt)
        })
        root.put("supplements", arr(dao.allSupplements()) {
            JSONObject().put("id", it.id).put("name", it.name).put("kind", it.kind).put("dose", it.dose)
                .put("minuteOfDay", it.minuteOfDay).put("enabled", it.enabled).put("foodId", it.foodId).put("qty", it.qty)
        })
        root.put("supplementLogs", arr(dao.allSupplementLogs()) {
            JSONObject().put("id", it.id).put("epochDay", it.epochDay).put("supplementId", it.supplementId).put("createdAt", it.createdAt)
        })
        root.put("measurements", arr(dao.allMeasurements()) {
            JSONObject().put("epochDay", it.epochDay).put("waistCm", it.waistCm ?: JSONObject.NULL).put("chestCm", it.chestCm ?: JSONObject.NULL)
                .put("armCm", it.armCm ?: JSONObject.NULL).put("hipCm", it.hipCm ?: JSONObject.NULL).put("thighCm", it.thighCm ?: JSONObject.NULL)
        })
        root.put("recipes", arr(dao.allRecipes()) {
            JSONObject().put("id", it.id).put("name", it.name).put("servings", it.servings).put("createdAt", it.createdAt)
        })
        root.put("recipeItems", arr(dao.allRecipeItems()) {
            JSONObject().put("id", it.id).put("recipeId", it.recipeId).put("foodId", it.foodId).put("name", it.name).put("qty", it.qty)
                .put("unit", it.unit).put("grams", it.grams).put("kcal", it.kcal).put("protein", it.protein).put("carbs", it.carbs).put("fat", it.fat)
        })
        root.toString()
    }

    /** Replaces everything on this phone with the backup. Returns false if the file isn't a Sahtein backup. */
    suspend fun import(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        // Bound imported data before parsing to prevent out-of-memory failures.
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (out.size() + count > 32 * 1024 * 1024) return@withContext false
                out.write(buffer, 0, count)
            }
            out.toString(Charsets.UTF_8.name())
        } ?: return@withContext false
        importJson(context, text)
    }

    /** Replaces everything on this phone with the backup text. */
    suspend fun importJson(context: Context, text: String): Boolean = withContext(Dispatchers.IO) {
        val root = try { JSONObject(text) } catch (_: Exception) { return@withContext false }
        if (root.optString("app") != "sahtein" || root.optInt("version", -1) !in 1..VERSION) return@withContext false
        // Reject incomplete or newer backups before clearing any local data.
        val profile = root.optJSONObject("profile") ?: return@withContext false
        if (profile.optInt("birthYear") !in 1920..(java.time.LocalDate.now().year - 10) ||
            profile.optDouble("heightCm") !in 120.0..230.0 ||
            listOf("startWeight", "currentWeight", "goalWeight").any { profile.optDouble(it) !in 30.0..300.0 }) return@withContext false
        if (listOf("slots", "logs", "weights", "sessions", "sets").any { root.optJSONArray(it) == null } ||
            root.getJSONArray("slots").length() == 0) return@withContext false
        val db = AppDb.get(context)
        val dao = db.dao()
        db.withTransaction {
            dao.clearLogs(); dao.clearWeights(); dao.clearSessions(); dao.clearSets(); dao.clearSlots(); dao.clearProfile()
            dao.clearWater(); dao.clearSupplements(); dao.clearSupplementLogs(); dao.clearMeasurements(); dao.clearRecipes(); dao.clearAllRecipeItems()
            root.optJSONObject("profile")?.let { p ->
                dao.saveProfile(Profile(
                    female = p.getBoolean("female"), birthYear = p.getInt("birthYear"), heightCm = p.getDouble("heightCm"),
                    startWeight = p.getDouble("startWeight"), currentWeight = p.getDouble("currentWeight"), goalWeight = p.getDouble("goalWeight"),
                    activity = p.getInt("activity"), paceKgWeek = p.getDouble("paceKgWeek"), summaryMinute = p.optInt("summaryMinute", 22 * 60),
                    workoutAddBackPct = p.optInt("workoutAddBackPct", 0), startEpochDay = p.getLong("startEpochDay"),
                ))
            }
            dao.putSlots(objs(root, "slots").map {
                MealSlot(it.getLong("id"), it.getString("name"), it.getInt("minuteOfDay"), it.getInt("pct"),
                    it.optBoolean("reminderOn", true), it.getInt("sortOrder"), it.optInt("remindBefore", 0))
            })
            dao.putLogs(objs(root, "logs").map {
                FoodLog(it.getLong("id"), it.getLong("epochDay"), it.getLong("slotId"), it.getString("foodId"), it.getString("name"),
                    it.getDouble("qty"), it.getString("unit"), it.getDouble("grams"), it.getDouble("kcal"), it.getDouble("protein"),
                    it.getDouble("carbs"), it.getDouble("fat"), it.optString("method", "backup"), it.optLong("createdAt"))
            })
            dao.putWeights(objs(root, "weights").map { WeightEntry(it.getLong("epochDay"), it.getDouble("kg")) })
            dao.putSessions(objs(root, "sessions").map {
                WorkoutSession(it.getLong("id"), it.getLong("epochDay"), it.getString("title"), it.getInt("minutes"), it.getDouble("kcal"))
            })
            dao.putSets(objs(root, "sets").map {
                SetLog(it.getLong("id"), it.getLong("sessionId"), it.getLong("epochDay"), it.getString("exerciseId"),
                    it.getInt("setNo"), it.getInt("reps"), it.getDouble("weightKg"))
            })
            dao.putWater(objs(root, "water").map { WaterLog(it.getLong("id"), it.getLong("epochDay"), it.getInt("ml"), it.optLong("createdAt")) })
            dao.putSupplements(objs(root, "supplements").map {
                Supplement(it.getLong("id"), it.getString("name"), it.getString("kind"), it.optString("dose"),
                    it.getInt("minuteOfDay"), it.optBoolean("enabled", true), it.optString("foodId"), it.optDouble("qty", 1.0))
            })
            dao.putSupplementLogs(objs(root, "supplementLogs").map {
                SupplementLog(it.getLong("id"), it.getLong("epochDay"), it.getLong("supplementId"), it.optLong("createdAt"))
            })
            dao.putMeasurements(objs(root, "measurements").map {
                Measurement(it.getLong("epochDay"), it.dOrNull("waistCm"), it.dOrNull("chestCm"), it.dOrNull("armCm"),
                    it.dOrNull("hipCm"), it.dOrNull("thighCm"), null)
            })
            dao.putRecipes(objs(root, "recipes").map { Recipe(it.getLong("id"), it.getString("name"), it.getInt("servings"), it.optLong("createdAt")) })
            dao.putRecipeItems(objs(root, "recipeItems").map {
                RecipeItem(it.getLong("id"), it.getLong("recipeId"), it.getString("foodId"), it.getString("name"), it.getDouble("qty"),
                    it.getString("unit"), it.getDouble("grams"), it.getDouble("kcal"), it.getDouble("protein"), it.getDouble("carbs"), it.getDouble("fat"))
            })
        }
        root.optJSONObject("settings")?.let { Prefs.restoreSettingsJson(context, it) }
        Alarms.scheduleAll(context)
        true
    }
}
