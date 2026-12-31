package com.nourgad.sahtein.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.Plan
import com.nourgad.sahtein.domain.fmt1
import com.nourgad.sahtein.domain.Platform
import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

private val monthsAr = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
private val monthsEn = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "in about 11 months (Dec 2027)" style, instead of a bare far-away date. */
private fun span(days: Long, arabic: Boolean): String = when {
    days < 14 -> if (arabic) "حوالي $days يوم" else "about $days days"
    days < 63 -> (days / 7.0).roundToInt().let { if (arabic) "حوالي $it أسابيع" else "about $it weeks" }
    else -> (days / 30.4).roundToInt().let { if (arabic) (if (it == 1) "حوالي شهر" else "حوالي $it شهور") else "about $it months" }
}

/** "about 11 months (Dec 2027)" for a future date. */
fun etaLabel(target: LocalDate, arabic: Boolean): String {
    val days = (target.toEpochDays() - Platform.todayEpochDay()).coerceAtLeast(1)
    val m = if (arabic) monthsAr[target.monthNumber - 1] else monthsEn[target.monthNumber - 1]
    return "${span(days, arabic)} ($m ${target.year})"
}

/** Goal timeline explained in plain words: pace per week and month, time to goal, and a nearer first milestone. */
@Composable
fun GoalEtaSection(plan: Plan, currentKg: Double, goalKg: Double) {
    val l = LocalLang.current
    if (plan.maintenance || plan.paceKgWeek <= 0 || plan.goalDate == null) return
    val today = Platform.todayEpochDay()
    fun at(daysAhead: Long): String {
        val d = LocalDate.fromEpochDays((today + daysAhead).toInt())
        return if (l.arabic) "${monthsAr[d.monthNumber - 1]} ${d.year}" else "${monthsEn[d.monthNumber - 1]} ${d.year}"
    }
    val total = abs(currentKg - goalKg)
    val losing = goalKg < currentKg
    val daysToGoal = (plan.goalDate.toEpochDays() - today).coerceAtLeast(1)
    val perMonth = plan.paceKgWeek * 4.35
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(l.pick("Your timeline", "هتوصل إمتى؟"), fontWeight = FontWeight.SemiBold)
        Text(l.pick(
            "${if (losing) "Losing" else "Gaining"} about ${fmt1(plan.paceKgWeek)} kg a week (≈ ${fmt1(perMonth)} kg a month).",
            "${if (losing) "هتخس" else "هتزيد"} حوالي ${fmt1(plan.paceKgWeek)} كجم في الأسبوع (يعني ≈ ${fmt1(perMonth)} كجم في الشهر)."),
            style = MaterialTheme.typography.bodyMedium)
        if (total > 5.5) {
            val stepDays = ceil(5.0 / plan.paceKgWeek * 7).toLong()
            Text(l.pick("🎯 First 5 kg: ${span(stepDays, false)} (${at(stepDays)})", "🎯 أول ٥ كيلو: ${span(stepDays, true)} (${at(stepDays)})"), style = MaterialTheme.typography.bodyMedium)
        }
        Text(l.pick("🏁 Goal ${fmt1(goalKg)} kg: ${span(daysToGoal, false)} (${at(daysToGoal)})", "🏁 هدفك ${fmt1(goalKg)} كجم: ${span(daysToGoal, true)} (${at(daysToGoal)})"),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(l.pick("A steady pace you can keep is what lasts. This estimate updates every time you log your weight.",
            "الوتيرة الهادية اللي تقدر تكمّل عليها هي اللي بتدوم. التقدير ده بيتحدث كل ما تسجّل وزنك."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
