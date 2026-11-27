package com.nourgad.sahtein.ui

import com.nourgad.sahtein.data.AppSettings
import com.nourgad.sahtein.data.FoodLog
import com.nourgad.sahtein.data.MealSlot
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.data.Stats
import com.nourgad.sahtein.data.WaterLog
import com.nourgad.sahtein.data.Weekly
import com.nourgad.sahtein.data.WorkoutSession
import com.nourgad.sahtein.data.waterTarget
import com.nourgad.sahtein.domain.ChallengeProgress
import com.nourgad.sahtein.domain.Challenges
import com.nourgad.sahtein.domain.DayFacts
import java.time.LocalDate

/** Weekly challenge progress and the XP earned from completed challenges. */
object ChallengeCalc {
    private fun facts(
        day: Long, logs: List<FoodLog>, slots: List<MealSlot>, profile: Profile, sessions: List<WorkoutSession>,
        water: List<WaterLog>, s: AppSettings,
    ): DayFacts {
        val st = Stats.day(day, logs, slots, profile.plan(), profile, sessions)
        val drunk = water.filter { it.epochDay == day }.sumOf { it.ml }
        return DayFacts(day, st.proteinHit, st.fullDay, st.onTarget, drunk >= waterTarget(s, profile.currentWeight), st.workouts, st.slotsLogged > 0)
    }

    fun week(
        start: LocalDate, logs: List<FoodLog>, slots: List<MealSlot>, profile: Profile, sessions: List<WorkoutSession>,
        water: List<WaterLog>, s: AppSettings,
    ): List<ChallengeProgress> {
        val from = start.toEpochDay()
        val days = (from..from + 6).map { facts(it, logs, slots, profile, sessions, water, s) }
        return Challenges.progress(days, s.waterOn)
    }

    /** This week's leaderboard points (only days up to today). */
    fun weekPoints(
        logs: List<FoodLog>, slots: List<MealSlot>, profile: Profile, sessions: List<WorkoutSession>,
        water: List<WaterLog>, s: AppSettings,
    ): Int {
        val from = Weekly.weekStart(LocalDate.now()).toEpochDay()
        val to = LocalDate.now().toEpochDay()
        return com.nourgad.sahtein.domain.FriendPoints.week((from..to).map { facts(it, logs, slots, profile, sessions, water, s) }, s.waterOn)
    }

    fun currentWeek(
        logs: List<FoodLog>, slots: List<MealSlot>, profile: Profile, sessions: List<WorkoutSession>,
        water: List<WaterLog>, s: AppSettings,
    ) = week(Weekly.weekStart(LocalDate.now()), logs, slots, profile, sessions, water, s)

    /** Total bonus XP from every completed challenge since the user started. */
    fun totalXp(
        logs: List<FoodLog>, slots: List<MealSlot>, profile: Profile, sessions: List<WorkoutSession>,
        water: List<WaterLog>, s: AppSettings,
    ): Int {
        if (!s.challengesOn) return 0
        var start = Weekly.weekStart(LocalDate.ofEpochDay(profile.startEpochDay))
        val end = LocalDate.now()
        var xp = 0
        var guard = 0
        while (!start.isAfter(end) && guard++ < 260) {
            xp += week(start, logs, slots, profile, sessions, water, s).filter { it.complete }.sumOf { it.def.xp }
            start = start.plusDays(7)
        }
        return xp
    }
}
