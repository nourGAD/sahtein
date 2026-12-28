package com.nourgad.sahtein.domain

import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.math.roundToLong

/** The few things the shared logic needs from the phone. */
expect object Platform {
    /** Days since 1970-01-01 in the phone's time zone. */
    fun todayEpochDay(): Long
    /** Two-letter language code of the phone, e.g. "ar" or "en". */
    fun language(): String
    /** Hour of the day (0-23) in the phone's time zone. */
    fun hourNow(): Int
    /** Minutes after local midnight right now. */
    fun minuteNow(): Int
    /** The phone's current UTC offset in minutes (e.g. 120 for Cairo in winter). */
    fun utcOffsetMinutes(): Int
}

fun Platform.today(): LocalDate = LocalDate.fromEpochDays(todayEpochDay().toInt())

/** One decimal place, e.g. 2.0 -> "2.0", 1.26 -> "1.3". */
fun fmt1(d: Double): String {
    val tenths = (abs(d) * 10).roundToLong()
    return (if (d < 0 && tenths != 0L) "-" else "") + "${tenths / 10}.${tenths % 10}"
}

/** Percent-encodes text for a URL query (UTF-8, spaces as +). */
fun urlEncode(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
        val c = b.toInt() and 0xFF
        when {
            c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code || c in "-_.*".map { it.code } -> append(c.toChar())
            c == ' '.code -> append('+')
            else -> append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 15])
        }
    }
}
