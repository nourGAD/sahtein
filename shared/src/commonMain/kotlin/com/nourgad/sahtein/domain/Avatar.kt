package com.nourgad.sahtein.domain

import kotlin.math.roundToInt

/**
 * The user's character grows with commitment over the last 14 days:
 * stage 1 sleepy and out of shape → stage 5 fit champion. Gender only changes the look.
 */
data class AvatarState(val stage: Int, val score: Int, val nextHint: Tx?) {
    val title: Tx get() = when (stage) {
        1 -> Tx("Couch mode", "وضع الكنبة")
        2 -> Tx("Warming up", "بيسخّن")
        3 -> Tx("On track", "ماشي صح")
        4 -> Tx("Strong", "قوي")
        else -> Tx("Champion", "بطل")
    }
}

object Avatar {
    /** onTarget, logged and workouts are counts of days (workouts: sessions) in the last 14 days. */
    fun compute(onTargetDays: Int, loggedDays: Int, workouts: Int): AvatarState {
        val score = (onTargetDays.coerceIn(0, 14) * 4 + loggedDays.coerceIn(0, 14) * 1.5 + workouts.coerceIn(0, 8) * 2.5).roundToInt().coerceIn(0, 100)
        val stage = when { score < 20 -> 1; score < 40 -> 2; score < 60 -> 3; score < 80 -> 4; else -> 5 }
        val next = if (stage == 5) null else {
            val need = (stage * 20 - score).coerceAtLeast(1)
            val days = (need + 3) / 4
            Tx("About $days more days on target (or workouts) to reach the next level.",
                "حوالي $days أيام كمان في الهدف (أو تمارين) وتوصل للمستوى اللي بعده.")
        }
        return AvatarState(stage, score, next)
    }
}
