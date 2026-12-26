package com.nourgad.sahtein.domain

actual object Platform {
    actual fun todayEpochDay(): Long = java.time.LocalDate.now().toEpochDay()
    actual fun language(): String = java.util.Locale.getDefault().language
    actual fun hourNow(): Int = java.time.LocalTime.now().hour
}
