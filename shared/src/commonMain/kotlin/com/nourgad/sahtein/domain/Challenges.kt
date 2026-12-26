package com.nourgad.sahtein.domain

/** Weekly challenges. Progress is computed from the week's data (week starts Saturday). */
data class ChallengeDef(val id: String, val emoji: String, val name: Tx, val goal: Int, val xp: Int)

data class ChallengeProgress(val def: ChallengeDef, val done: Int) {
    val complete: Boolean get() = done >= def.goal
}

/** What happened on one day, as far as challenges care. */
data class DayFacts(
    val day: Long,
    val proteinHit: Boolean,
    val allMealsLogged: Boolean,
    val onTarget: Boolean,
    val waterHit: Boolean,
    val workouts: Int,
    val anyLogged: Boolean = allMealsLogged,
)

object Challenges {
    val all = listOf(
        ChallengeDef("protein5", "💪", Tx("Hit your protein 5 days", "حقق هدف البروتين ٥ أيام"), 5, 60),
        ChallengeDef("log6", "📝", Tx("Log every meal 6 days", "سجّل كل وجباتك ٦ أيام", "سجّلي كل وجباتك ٦ أيام"), 6, 60),
        ChallengeDef("target4", "🎯", Tx("Stay on target 4 days", "خليك في الهدف ٤ أيام", "خليكي في الهدف ٤ أيام"), 4, 60),
        ChallengeDef("water5", "💧", Tx("Reach your water goal 5 days", "اشرب هدف الماية ٥ أيام", "اشربي هدف الماية ٥ أيام"), 5, 50),
        ChallengeDef("workout3", "🏋️", Tx("Do 3 workouts", "اعمل ٣ تمارين", "اعملي ٣ تمارين"), 3, 60),
    )

    fun progress(week: List<DayFacts>, waterOn: Boolean): List<ChallengeProgress> =
        all.filter { waterOn || it.id != "water5" }.map { def ->
            val done = when (def.id) {
                "protein5" -> week.count { it.proteinHit }
                "log6" -> week.count { it.allMealsLogged }
                "target4" -> week.count { it.onTarget }
                "water5" -> week.count { it.waterHit }
                "workout3" -> week.sumOf { it.workouts }
                else -> 0
            }
            ChallengeProgress(def, done.coerceAtMost(def.goal))
        }
}

/** Points for the friends' leaderboard (max 50 a day, 350 a week). Everyone can score, whatever their goal. */
object FriendPoints {
    fun day(d: DayFacts, waterOn: Boolean): Int =
        (if (d.anyLogged) 5 else 0) + (if (d.allMealsLogged) 5 else 0) + (if (d.onTarget) 10 else 0) +
            (if (d.proteinHit) 5 else 0) + (if (waterOn && d.waterHit) 5 else 0) + 10 * d.workouts.coerceAtMost(2)

    fun week(days: List<DayFacts>, waterOn: Boolean): Int = days.sumOf { day(it, waterOn) }
}
