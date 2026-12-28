package com.nourgad.sahtein.domain

import platform.Foundation.NSDate
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.Foundation.localTimeZone
import platform.Foundation.preferredLanguages
import platform.Foundation.timeIntervalSince1970

actual object Platform {
    private fun localSeconds(): Double {
        val now = NSDate()
        return now.timeIntervalSince1970 + NSTimeZone.localTimeZone.secondsFromGMTForDate(now).toDouble()
    }

    actual fun todayEpochDay(): Long = kotlin.math.floor(localSeconds() / 86400.0).toLong()

    actual fun hourNow(): Int = (localSeconds().mod(86400.0) / 3600.0).toInt()
    actual fun minuteNow(): Int = (localSeconds().mod(86400.0) / 60.0).toInt()
    actual fun utcOffsetMinutes(): Int = (NSTimeZone.localTimeZone.secondsFromGMTForDate(NSDate()) / 60).toInt()

    actual fun language(): String =
        (NSLocale.preferredLanguages.firstOrNull() as? String)?.substringBefore('-')
            ?: NSLocale.currentLocale.languageCode
}
