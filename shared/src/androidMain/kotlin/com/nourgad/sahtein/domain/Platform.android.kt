package com.nourgad.sahtein.domain

actual object Platform {
    actual fun todayEpochDay(): Long = java.time.LocalDate.now().toEpochDay()
    actual fun language(): String = java.util.Locale.getDefault().language
    actual fun hourNow(): Int = java.time.LocalTime.now().hour
    actual fun minuteNow(): Int = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    actual fun utcOffsetMinutes(): Int = java.time.ZonedDateTime.now().offset.totalSeconds / 60
}
