package com.nourgad.sahtein.domain

/** Intermittent fasting protocols (fasting hours : eating hours). */
enum class FastPlan(val fastHours: Int, val label: String) {
    F12(12, "12:12"), F14(14, "14:10"), F16(16, "16:8"), F18(18, "18:6"), F20(20, "20:4");

    companion object {
        fun of(hours: Int) = entries.firstOrNull { it.fastHours == hours } ?: F16
    }
}

data class FastState(
    val fasting: Boolean,
    /** Milliseconds fasted so far (0 when not fasting). */
    val elapsedMs: Long,
    /** Milliseconds left until the goal (0 when reached or not fasting). */
    val remainingMs: Long,
    /** 0..1 progress towards the goal. */
    val progress: Float,
    val goalReached: Boolean,
    /** What the body is roughly doing at this point, for a friendly label. */
    val stage: Tx,
)

object Fasting {
    private const val HOUR = 3_600_000L

    fun state(startedAt: Long, goalHours: Int, now: Long): FastState {
        if (startedAt <= 0 || now < startedAt) {
            return FastState(false, 0, 0, 0f, false, Tx("Eating window", "وقت الأكل"))
        }
        val elapsed = now - startedAt
        val goal = goalHours * HOUR
        return FastState(
            fasting = true,
            elapsedMs = elapsed,
            remainingMs = (goal - elapsed).coerceAtLeast(0),
            progress = (elapsed.toFloat() / goal).coerceIn(0f, 1f),
            goalReached = elapsed >= goal,
            stage = stageFor(elapsed / HOUR),
        )
    }

    /** General, non-medical descriptions of the fasting timeline. */
    fun stageFor(hours: Long): Tx = when {
        hours < 4 -> Tx("Digesting your last meal", "جسمك بيهضم آخر وجبة")
        hours < 10 -> Tx("Blood sugar settling", "السكر في الدم بيستقر")
        hours < 14 -> Tx("Switching to stored energy", "جسمك بيبدأ يستخدم المخزون")
        hours < 18 -> Tx("Fat-burning zone 🔥", "منطقة حرق الدهون 🔥")
        else -> Tx("Deep fast: drink water and listen to your body", "صيام طويل: اشرب ماية واسمع جسمك", "صيام طويل: اشربي ماية واسمعي جسمك")
    }

    fun format(ms: Long): String {
        val totalMin = ms / 60_000
        return "${totalMin / 60}:${(totalMin % 60).toString().padStart(2, '0')}"
    }
}
