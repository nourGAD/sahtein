package com.nourgad.sahtein.domain

import kotlin.math.roundToInt

/** One logged set. For dumbbell exercises [weightKg] is the weight in each hand. */
data class SetEntry(val reps: Int, val weightKg: Double)

data class SessionCompare(
    val volumeNow: Double, val volumeLast: Double,
    val topNow: Double, val topLast: Double,
    val repsNow: Int, val repsLast: Int,
) {
    val volumeDiffPct: Int? get() = if (volumeLast > 0) ((volumeNow - volumeLast) / volumeLast * 100).roundToInt() else null
    val topDiff: Double get() = topNow - topLast
}

data class Suggestion(val weightKg: Double, val repsTarget: Int, val why: Tx)

object Progression {
    /** "10–12" → 10..12, "8" → 8..8, "30 sec" → null. */
    fun repRange(reps: String): IntRange? {
        val nums = Regex("\\d+").findAll(reps).map { it.value.toInt() }.toList()
        if (reps.contains("sec") || reps.contains("ث") || nums.isEmpty()) return null
        return nums.first()..(nums.getOrNull(1) ?: nums.first())
    }

    fun isDumbbell(e: Exercise) = e.equipment.en.contains("dumbbell", ignoreCase = true)

    /** Dumbbells count both hands in volume. */
    fun volume(sets: List<SetEntry>, perHand: Boolean) = sets.sumOf { it.reps * it.weightKg * if (perHand) 2 else 1 }

    fun compare(now: List<SetEntry>, last: List<SetEntry>, perHand: Boolean) = SessionCompare(
        volume(now, perHand), volume(last, perHand),
        now.maxOfOrNull { it.weightKg } ?: 0.0, last.maxOfOrNull { it.weightKg } ?: 0.0,
        now.sumOf { it.reps }, last.sumOf { it.reps },
    )

    /**
     * Double progression: add reps until every set reaches the top of the range, then add weight
     * (2.5 kg, or 1 kg for light dumbbells) and start again at the bottom of the range.
     */
    fun suggest(last: List<SetEntry>, range: IntRange?, perHand: Boolean): Suggestion? {
        val work = last.filter { it.reps > 0 }
        if (work.isEmpty() || range == null) return null
        val top = work.maxOf { it.weightKg }
        val atTop = work.filter { it.weightKg == top }
        val step = when { top <= 0.0 -> 0.0; perHand && top < 12.5 -> 1.0; top < 20 -> 1.25; else -> 2.5 }
        return when {
            top <= 0.0 -> Suggestion(0.0, (atTop.minOf { it.reps } + 1).coerceAtMost(range.last + 5),
                Tx("Bodyweight: add one rep per set.", "وزن الجسم: زوّد عدة في كل مجموعة."))
            atTop.all { it.reps >= range.last } -> Suggestion(top + step, range.first,
                Tx("You hit ${range.last} reps on every set — add weight.", "وصلت ${range.last} عدة في كل المجموعات — زوّد الوزن."))
            atTop.any { it.reps < range.first } -> Suggestion(top, range.first,
                Tx("Some sets were under ${range.first} reps — keep the weight and focus on form.", "في مجموعات أقل من ${range.first} عدة — ثبّت الوزن وركّز على التكنيك."))
            else -> Suggestion(top, (atTop.minOf { it.reps } + 1).coerceAtMost(range.last),
                Tx("Same weight, aim for one more rep.", "نفس الوزن، وحاول تزوّد عدة."))
        }
    }

    /** Sets per muscle for a session: exercise id → number of sets. */
    fun muscleLoad(setsByExercise: Map<String, Int>): List<Pair<Muscle, Int>> =
        setsByExercise.mapNotNull { (id, n) -> ExerciseDb.byId[id]?.muscle?.let { it to n } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
            .toList().sortedByDescending { it.second }

    /** Other exercises for the same muscle and place, easiest first. */
    fun alternatives(e: Exercise, limit: Int = 3): List<Exercise> =
        ExerciseDb.all.filter { it.muscle == e.muscle && it.place == e.place && it.id != e.id }.sortedBy { it.level }.take(limit)
}
