package com.nourgad.sahtein.data

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import com.nourgad.sahtein.domain.LangCtx
import org.json.JSONArray
import org.json.JSONObject

/** Optional features and their settings. Stored in SharedPreferences (small, no migrations needed). */
data class AppSettings(
    // Water
    val waterOn: Boolean = true,
    val waterTargetMl: Int = 0, // 0 = automatic from body weight
    val cupMl: Int = 250,
    val wakeMinute: Int = 8 * 60,
    val sleepMinute: Int = 23 * 60,
    // Daily tip
    val tipsOn: Boolean = true,
    val tipMinute: Int = 11 * 60,
    // Weekly challenges
    val challengesOn: Boolean = true,
    // Supplements (creatine, protein…)
    val supplementsOn: Boolean = false,
    // Body measurements + weekly reminder (Friday)
    val measurementsOn: Boolean = false,
    val measureMinute: Int = 10 * 60,
    // Ramadan / fasting mode
    val ramadanOn: Boolean = false,
    val iftarMinute: Int = 17 * 60,
    val suhoorMinute: Int = 3 * 60 + 30,
    // Morning motivation
    val motivationOn: Boolean = true,
    val motivationMinute: Int = 8 * 60 + 30,
    // Intermittent fasting
    val fastingOn: Boolean = false,
    val fastHours: Int = 16,
    val fastStartMinute: Int = 20 * 60,
)

/** Features that are off by default; the app suggests them once in a while. */
enum class Extra { SUPPLEMENTS, MEASUREMENTS, RAMADAN, WATER, TIPS, CHALLENGES, FASTING, MOTIVATION }

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("sahtein", Context.MODE_PRIVATE)

    // ---------------- language ----------------
    fun language(c: Context): String? = sp(c).getString("lang", null)

    fun isArabic(c: Context): Boolean = when (language(c)) {
        "ar" -> true
        "en" -> false
        else -> LangCtx.deviceIsArabic()
    }

    fun setLanguage(c: Context, code: String) {
        sp(c).edit().putString("lang", code).apply()
        // Android 13+: also switch the app's system locale (dates, time picker, app name).
        if (Build.VERSION.SDK_INT >= 33) {
            c.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(code)
        }
    }

    // ---------------- settings ----------------
    fun settings(c: Context): AppSettings {
        val p = sp(c)
        val d = AppSettings()
        return AppSettings(
            waterOn = p.getBoolean("waterOn", d.waterOn),
            waterTargetMl = p.getInt("waterTargetMl", d.waterTargetMl),
            cupMl = p.getInt("cupMl", d.cupMl),
            wakeMinute = p.getInt("wakeMinute", d.wakeMinute),
            sleepMinute = p.getInt("sleepMinute", d.sleepMinute),
            tipsOn = p.getBoolean("tipsOn", d.tipsOn),
            tipMinute = p.getInt("tipMinute", d.tipMinute),
            challengesOn = p.getBoolean("challengesOn", d.challengesOn),
            supplementsOn = p.getBoolean("supplementsOn", d.supplementsOn),
            measurementsOn = p.getBoolean("measurementsOn", d.measurementsOn),
            measureMinute = p.getInt("measureMinute", d.measureMinute),
            ramadanOn = p.getBoolean("ramadanOn", d.ramadanOn),
            iftarMinute = p.getInt("iftarMinute", d.iftarMinute),
            suhoorMinute = p.getInt("suhoorMinute", d.suhoorMinute),
            motivationOn = p.getBoolean("motivationOn", d.motivationOn),
            motivationMinute = p.getInt("motivationMinute", d.motivationMinute),
            fastingOn = p.getBoolean("fastingOn", d.fastingOn),
            fastHours = p.getInt("fastHours", d.fastHours),
            fastStartMinute = p.getInt("fastStartMinute", d.fastStartMinute),
        )
    }

    fun saveSettings(c: Context, s: AppSettings) {
        sp(c).edit()
            .putBoolean("waterOn", s.waterOn).putInt("waterTargetMl", s.waterTargetMl).putInt("cupMl", s.cupMl)
            .putInt("wakeMinute", s.wakeMinute).putInt("sleepMinute", s.sleepMinute)
            .putBoolean("tipsOn", s.tipsOn).putInt("tipMinute", s.tipMinute)
            .putBoolean("challengesOn", s.challengesOn)
            .putBoolean("supplementsOn", s.supplementsOn)
            .putBoolean("measurementsOn", s.measurementsOn).putInt("measureMinute", s.measureMinute)
            .putBoolean("ramadanOn", s.ramadanOn).putInt("iftarMinute", s.iftarMinute).putInt("suhoorMinute", s.suhoorMinute)
            .putBoolean("motivationOn", s.motivationOn).putInt("motivationMinute", s.motivationMinute)
            .putBoolean("fastingOn", s.fastingOn).putInt("fastHours", s.fastHours).putInt("fastStartMinute", s.fastStartMinute)
            .apply()
    }

    fun settingsJson(c: Context): JSONObject {
        val s = settings(c)
        return JSONObject()
            .put("waterOn", s.waterOn).put("waterTargetMl", s.waterTargetMl).put("cupMl", s.cupMl)
            .put("wakeMinute", s.wakeMinute).put("sleepMinute", s.sleepMinute)
            .put("tipsOn", s.tipsOn).put("tipMinute", s.tipMinute).put("challengesOn", s.challengesOn)
            .put("supplementsOn", s.supplementsOn).put("measurementsOn", s.measurementsOn).put("measureMinute", s.measureMinute)
            .put("ramadanOn", s.ramadanOn).put("iftarMinute", s.iftarMinute).put("suhoorMinute", s.suhoorMinute)
            .put("motivationOn", s.motivationOn).put("motivationMinute", s.motivationMinute)
            .put("fastingOn", s.fastingOn).put("fastHours", s.fastHours).put("fastStartMinute", s.fastStartMinute)
            .put("nickname", nickname(c))
            .put("lang", language(c) ?: "")
    }

    fun restoreSettingsJson(c: Context, j: JSONObject) {
        val d = AppSettings()
        saveSettings(c, AppSettings(
            waterOn = j.optBoolean("waterOn", d.waterOn), waterTargetMl = j.optInt("waterTargetMl", d.waterTargetMl),
            cupMl = j.optInt("cupMl", d.cupMl), wakeMinute = j.optInt("wakeMinute", d.wakeMinute),
            sleepMinute = j.optInt("sleepMinute", d.sleepMinute), tipsOn = j.optBoolean("tipsOn", d.tipsOn),
            tipMinute = j.optInt("tipMinute", d.tipMinute), challengesOn = j.optBoolean("challengesOn", d.challengesOn),
            supplementsOn = j.optBoolean("supplementsOn", d.supplementsOn),
            measurementsOn = j.optBoolean("measurementsOn", d.measurementsOn), measureMinute = j.optInt("measureMinute", d.measureMinute),
            ramadanOn = j.optBoolean("ramadanOn", d.ramadanOn), iftarMinute = j.optInt("iftarMinute", d.iftarMinute),
            suhoorMinute = j.optInt("suhoorMinute", d.suhoorMinute),
            motivationOn = j.optBoolean("motivationOn", d.motivationOn), motivationMinute = j.optInt("motivationMinute", d.motivationMinute),
            fastingOn = j.optBoolean("fastingOn", d.fastingOn), fastHours = j.optInt("fastHours", d.fastHours),
            fastStartMinute = j.optInt("fastStartMinute", d.fastStartMinute),
        ))
        j.optString("nickname").takeIf { it.isNotBlank() }?.let { setNickname(c, it) }
        j.optString("lang").takeIf { it == "ar" || it == "en" }?.let { setLanguage(c, it) }
    }

    // ---------------- "try this feature" suggestions ----------------
    /** Day until which a suggestion is hidden after "Not now". */
    fun suggestionHiddenUntil(c: Context, e: Extra): Long = sp(c).getLong("hide_${e.name}", 0)

    fun hideSuggestion(c: Context, e: Extra, untilEpochDay: Long) {
        sp(c).edit().putLong("hide_${e.name}", untilEpochDay).apply()
    }

    // ---------------- Ramadan: remember the normal meal plan ----------------
    fun saveNormalSlots(c: Context, slots: List<MealSlot>) {
        val arr = JSONArray(slots.map {
            JSONObject().put("id", it.id).put("name", it.name).put("minute", it.minuteOfDay).put("pct", it.pct)
                .put("on", it.reminderOn).put("order", it.sortOrder).put("before", it.remindBefore)
        })
        sp(c).edit().putString("normalSlots", arr.toString()).apply()
    }

    fun normalSlots(c: Context): List<MealSlot> {
        val raw = sp(c).getString("normalSlots", null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            MealSlot(o.getLong("id"), o.getString("name"), o.getInt("minute"), o.getInt("pct"),
                o.getBoolean("on"), o.getInt("order"), o.optInt("before", 0))
        }
    }

    // ---------------- Ramadan mode ----------------
    fun ramadanOn(c: Context): Boolean = sp(c).getBoolean("ramadanOn", false)
    fun ramadanCity(c: Context): String = sp(c).getString("ramadanCity", "cairo") ?: "cairo"
    fun setRamadan(c: Context, on: Boolean, city: String) = sp(c).edit().putBoolean("ramadanOn", on).putString("ramadanCity", city).apply()

    // ---------------- intermittent fasting ----------------
    /** When the current fast started (millis), or 0 when not fasting. */
    fun fastStartedAt(c: Context): Long = sp(c).getLong("fastStartedAt", 0)
    fun setFastStartedAt(c: Context, millis: Long) = sp(c).edit().putLong("fastStartedAt", millis).apply()

    /** Finished fasts, newest first: (end millis, hours fasted). Keeps the last 30. */
    fun fastHistory(c: Context): List<Pair<Long, Double>> {
        val raw = sp(c).getString("fastHistory", null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { arr.getJSONObject(it).let { o -> o.getLong("end") to o.getDouble("h") } }
    }

    fun addFast(c: Context, endMillis: Long, hours: Double) {
        val list = (listOf(endMillis to hours) + fastHistory(c)).take(30)
        val arr = JSONArray(list.map { JSONObject().put("end", it.first).put("h", it.second) })
        sp(c).edit().putString("fastHistory", arr.toString()).apply()
    }

    // ---------------- rating prompt ----------------
    fun rated(c: Context): Boolean = sp(c).getBoolean("rated", false)
    fun setRated(c: Context) = sp(c).edit().putBoolean("rated", true).apply()
    fun rateHiddenUntil(c: Context): Long = sp(c).getLong("rateHiddenUntil", 0)
    fun hideRate(c: Context, untilEpochDay: Long) = sp(c).edit().putLong("rateHiddenUntil", untilEpochDay).apply()
    fun lastReviewAsk(c: Context): Long = sp(c).getLong("lastReviewAsk", 0)
    fun setLastReviewAsk(c: Context, day: Long) = sp(c).edit().putLong("lastReviewAsk", day).apply()

    // ---------------- sharing (opt-in) ----------------
    fun shareAdmin(c: Context): Boolean = sp(c).getBoolean("shareAdmin", false)
    fun shareMeals(c: Context): Boolean = sp(c).getBoolean("shareMeals", false)
    fun setSharing(c: Context, admin: Boolean, meals: Boolean) =
        sp(c).edit().putBoolean("shareAdmin", admin).putBoolean("shareMeals", meals).apply()
    fun coachLinked(c: Context): Boolean = sp(c).getBoolean("coachLinked", false)
    fun setCoachLinked(c: Context, on: Boolean) = sp(c).edit().putBoolean("coachLinked", on).apply()
    fun guideSeen(c: Context): String = sp(c).getString("guideSeen", "") ?: ""
    fun setGuideSeen(c: Context, v: String) = sp(c).edit().putString("guideSeen", v).apply()
    fun seenAnnouncement(c: Context): String = sp(c).getString("seenAnnouncement", "") ?: ""
    fun setSeenAnnouncement(c: Context, id: String) = sp(c).edit().putString("seenAnnouncement", id).apply()

    // ---------------- friends' challenge groups ----------------
    fun nickname(c: Context): String = sp(c).getString("nickname", "") ?: ""
    fun setNickname(c: Context, name: String) = sp(c).edit().putString("nickname", name.trim().take(20)).apply()
    fun groups(c: Context): List<String> = (sp(c).getString("groups", "") ?: "").split(",").filter { it.isNotBlank() }
    fun setGroups(c: Context, codes: List<String>) = sp(c).edit().putString("groups", codes.distinct().joinToString(",")).apply()

    // ---------------- daily tip "seen" marker ----------------
    fun lastTipDay(c: Context): Long = sp(c).getLong("lastTipDay", 0)
    fun setLastTipDay(c: Context, day: Long) = sp(c).edit().putLong("lastTipDay", day).apply()
}

/** Daily water goal: 35 ml per kg, rounded to a full cup, between 1.5 and 4.5 litres. */
fun waterTarget(s: AppSettings, weightKg: Double): Int {
    if (s.waterTargetMl > 0) return s.waterTargetMl
    val raw = (weightKg * 35).coerceIn(1500.0, 4500.0)
    val cup = s.cupMl.coerceAtLeast(100)
    return ((raw / cup).toInt().coerceAtLeast(1)) * cup
}

/** Reminder times (minute of day) spread evenly between wake and sleep, one per cup. */
fun waterSchedule(s: AppSettings, targetMl: Int): List<Int> {
    val start = if (s.ramadanOn) s.iftarMinute else s.wakeMinute
    val end = if (s.ramadanOn) s.suhoorMinute else s.sleepMinute
    val window = ((end - start + 1440) % 1440).let { if (it == 0) 1440 else it }
    val cups = (targetMl / s.cupMl.coerceAtLeast(100)).coerceIn(1, 20)
    val step = window / cups
    // First reminder 30 min after waking (or after iftar), then evenly spaced.
    return (0 until cups).map { i -> (start + 30 + i * step).coerceAtMost(start + window) % 1440 }.distinct()
}
