package com.nourgad.sahtein.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.nourgad.sahtein.data.AppSettings
import com.nourgad.sahtein.data.FoodLog
import com.nourgad.sahtein.data.MealSlot
import com.nourgad.sahtein.data.Measurement
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.data.Stats
import com.nourgad.sahtein.data.WaterLog
import com.nourgad.sahtein.data.WeightEntry
import com.nourgad.sahtein.data.WorkoutSession
import com.nourgad.sahtein.data.displayName
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.S
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** One-page monthly summary as a PDF the user can send to a nutritionist or coach. */
object MonthlyReport {
    suspend fun write(
        context: Context, uri: Uri, month: YearMonth, lang: LangCtx, profile: Profile, slots: List<MealSlot>,
        logs: List<FoodLog>, sessions: List<WorkoutSession>, weights: List<WeightEntry>, water: List<WaterLog>,
        measurements: List<Measurement>, settings: AppSettings,
    ) = withContext(Dispatchers.IO) {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        val plan = profile.plan()
        val mLogs = logs.filter { it.epochDay in from..to }
        val mSessions = sessions.filter { it.epochDay in from..to }
        val days = (from..to).map { Stats.day(it, mLogs, slots, plan, profile, mSessions) }.filter { it.kcal > 0 }
        val mWeights = weights.filter { it.epochDay in from..to }.sortedBy { it.epochDay }
        val mWater = water.filter { it.epochDay in from..to }
        val waterDays = mWater.map { it.epochDay }.distinct().size
        val mMeasure = measurements.filter { it.epochDay in from..to }.sortedBy { it.epochDay }
        val top = mLogs.groupBy { it.displayName(lang.arabic) }.map { it.key to it.value.size }.sortedByDescending { it.second }.take(5)

        val lines = mutableListOf<Pair<String, String>>()
        fun add(label: String, value: String) { lines += label to value }
        add(lang.pick("Days logged", "أيام التسجيل"), "${days.size}")
        add(lang.t(S.dailyTarget), "${plan.targetKcal} ${lang.t(S.kcal)}")
        add(lang.t(S.avgPerDay), if (days.isEmpty()) "-" else "${(days.sumOf { it.kcal } / days.size).roundToInt()} ${lang.t(S.kcal)}")
        add(lang.t(S.daysOnTarget), "${days.count { it.onTarget }}")
        add(lang.t(S.avgProtein), if (days.isEmpty()) "-" else "${(days.sumOf { it.protein } / days.size).roundToInt()} / ${plan.proteinG} ${lang.t(S.g)}")
        if (mWeights.isNotEmpty()) add(lang.t(S.weight), "${fmt(mWeights.first().kg)} → ${fmt(mWeights.last().kg)} ${lang.t(S.kg)}")
        add(lang.t(S.workoutsDone), "${mSessions.size} (${mSessions.sumOf { it.minutes }} min)")
        if (settings.waterOn && waterDays > 0) add(lang.t(S.water), "${mWater.sumOf { it.ml } / waterDays} ${lang.t(S.ml)} / ${lang.pick("day", "يوم")}")
        if (mMeasure.size >= 2) {
            val a = mMeasure.first().waistCm; val b = mMeasure.last().waistCm
            if (a != null && b != null) add(lang.t(S.waist), "${fmt(a)} → ${fmt(b)} cm")
        }

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create()) // A4
        val c = page.canvas
        val rtl = lang.arabic
        val left = 48f; val right = 547f
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 24f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(31, 122, 90) }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; color = Color.rgb(27, 31, 29) }
        val muted = Paint(text).apply { color = Color.rgb(95, 107, 102); textSize = 12f }
        val bold = Paint(text).apply { typeface = Typeface.DEFAULT_BOLD }
        fun at(p: Paint, s: String, y: Float, start: Boolean = true) {
            val alignStart = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
            val alignEnd = if (rtl) Paint.Align.LEFT else Paint.Align.RIGHT
            p.textAlign = if (start) alignStart else alignEnd
            c.drawText(s, if (start == !rtl) left else right, y, p)
        }
        var y = 70f
        at(title, "${lang.t(S.appName)} · ${month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))}", y); y += 22f
        at(muted, lang.t(S.monthlyReport), y); y += 30f
        lines.forEach { (l, v) ->
            at(text, l, y); at(bold, v, y, start = false); y += 24f
        }
        if (top.isNotEmpty()) {
            y += 16f; at(bold, lang.t(S.topFoods), y); y += 22f
            top.forEach { (n, k) -> at(text, n, y); at(text, "×$k", y, start = false); y += 20f }
        }
        y += 24f
        at(muted, lang.t(S.disclaimer), y)
        doc.finishPage(page)
        context.contentResolver.openOutputStream(uri, "wt")?.use { doc.writeTo(it) }
        doc.close()
    }
}
