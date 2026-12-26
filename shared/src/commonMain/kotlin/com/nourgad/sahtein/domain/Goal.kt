package com.nourgad.sahtein.domain

import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.math.roundToLong

/** One weigh-in. */
data class WeighIn(val epochDay: Long, val kg: Double)

data class GoalForecast(
    /** 0..1 how far from the start weight to the goal. */
    val progress: Double,
    /** kg still to go (always positive). */
    val remainingKg: Double,
    /** Measured trend in kg per week (negative = losing), or null if not enough weigh-ins. */
    val trendKgWeek: Double?,
    /** Expected date from the measured trend (or from the plan when there is no trend). */
    val eta: LocalDate?,
    /** True when the ETA comes from the measured trend, false when it comes from the plan. */
    val etaFromTrend: Boolean,
    val reached: Boolean,
    val plateau: Boolean,
    /** Moving the wrong way for 3+ weeks. */
    val wrongWay: Boolean,
)

object Goal {
    /** Least-squares slope (kg per day) of the weigh-ins in the last [days] days. */
    fun slopePerDay(points: List<WeighIn>, today: Long, days: Int = 28): Double? {
        val pts = points.filter { it.epochDay in (today - days + 1)..today && it.kg.isFinite() && it.kg > 0 }.sortedBy { it.epochDay }
        if (pts.size < 3) return null
        if (pts.last().epochDay - pts.first().epochDay < 10) return null
        val mx = pts.map { it.epochDay.toDouble() }.average()
        val my = pts.map { it.kg }.average()
        var num = 0.0
        var den = 0.0
        for (p in pts) {
            num += (p.epochDay - mx) * (p.kg - my)
            den += (p.epochDay - mx) * (p.epochDay - mx)
        }
        return if (den == 0.0) null else num / den
    }

    /**
     * Forecast for the goal.
     * Plateau = losing (or gaining) goal, 3+ weigh-ins spread over 14+ days, and less than 0.25 kg change in the last 2 weeks.
     */
    fun forecast(
        startKg: Double, currentKg: Double, goalKg: Double, points: List<WeighIn>, today: Long, planPaceKgWeek: Double,
    ): GoalForecast {
        val losing = goalKg < startKg
        val totalNeeded = abs(startKg - goalKg).coerceAtLeast(0.1)
        val done = if (losing) startKg - currentKg else currentKg - startKg
        val reached = if (losing) currentKg <= goalKg + 0.05 else currentKg >= goalKg - 0.05
        val progress = (done / totalNeeded).coerceIn(0.0, 1.0)
        val remaining = abs(currentKg - goalKg)

        val slope = slopePerDay(points, today)
        val trendWeek = slope?.let { it * 7 }
        val towardGoal = slope != null && ((losing && slope < -0.005) || (!losing && slope > 0.005))
        val eta: LocalDate?
        val fromTrend: Boolean
        when {
            reached || (losing && trendWeek != null && trendWeek < -0.9) -> { eta = null; fromTrend = false }
            towardGoal -> {
                val daysLeft = (remaining / abs(slope)).roundToLong().coerceAtMost(3650)
                eta = LocalDate.fromEpochDays((today + daysLeft).toInt()); fromTrend = true
            }
            planPaceKgWeek > 0.01 && losing -> {
                val daysLeft = (remaining / planPaceKgWeek.coerceAtMost(0.9) * 7).roundToLong().coerceAtMost(3650)
                eta = LocalDate.fromEpochDays((today + daysLeft).toInt()); fromTrend = false
            }
            else -> { eta = null; fromTrend = false }
        }

        val recent = points.filter { it.epochDay in (today - 14)..today }.sortedBy { it.epochDay }
        val plateau = !reached && goalKg != startKg && recent.size >= 3 &&
            recent.last().epochDay - recent.first().epochDay >= 12 &&
            abs(recent.last().kg - recent.first().kg) < 0.25 &&
            (slope == null || abs(slope * 14) < 0.3)
        val wrongWay = !reached && slope != null && points.count { it.epochDay in (today - 27)..today } >= 3 &&
            ((losing && slope > 0.02) || (!losing && slope < -0.02))
        return GoalForecast(progress, remaining, trendWeek, eta, fromTrend, reached, plateau && !wrongWay, wrongWay)
    }

    /** Practical ways to break a plateau (shown as a list). */
    val plateauTips: List<Tx> = listOf(
        Tx("Weigh your food for 3 days: hidden oil and sauces are the usual cause.",
            "اوزن أكلك ٣ أيام: الزيت والصوصات المخفية هي السبب في الغالب.", "اوزني أكلك ٣ أيام: الزيت والصوصات المخفية هي السبب في الغالب."),
        Tx("Add 2,000–3,000 steps a day before cutting more food.",
            "زوّد ٢٠٠٠–٣٠٠٠ خطوة في اليوم قبل ما تقلل أكل أكتر.", "زوّدي ٢٠٠٠–٣٠٠٠ خطوة في اليوم قبل ما تقللي أكل أكتر."),
        Tx("Keep protein high and lift weights: you may be losing fat while gaining muscle.",
            "خلي البروتين عالي والعب حديد: ممكن تكون بتخس دهون وبتبني عضل في نفس الوقت.",
            "خلي البروتين عالي والعبي حديد: ممكن تكوني بتخسي دهون وبتبني عضل في نفس الوقت."),
        Tx("Sleep 7+ hours and watch salt: water retention can hide fat loss for 1–2 weeks.",
            "نام ٧ ساعات أو أكتر وخد بالك من الملح: احتباس الماية ممكن يخبي نزول الدهون أسبوع أو اتنين.",
            "نامي ٧ ساعات أو أكتر وخدي بالك من الملح: احتباس الماية ممكن يخبي نزول الدهون أسبوع أو اتنين."),
        Tx("If progress is concerning, review your goals with a qualified clinician or dietitian rather than cutting more food.",
            "لو التقدم مقلق، راجع أهدافك مع طبيب أو أخصائي تغذية بدل ما تقلل أكلك أكتر.",
            "لو التقدم مقلق، راجعي أهدافك مع طبيب أو أخصائي تغذية بدل ما تقللي أكلك أكتر."),
    )
}
