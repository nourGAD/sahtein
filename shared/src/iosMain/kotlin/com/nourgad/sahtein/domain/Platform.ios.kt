package com.nourgad.sahtein.domain

import platform.Foundation.NSDate
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.Foundation.localTimeZone
import platform.Foundation.preferredLanguages
import platform.Foundation.secondsFromGMTForDate
import platform.Foundation.timeIntervalSince1970

actual object Platform {
    actual fun todayEpochDay(): Long {
        val now = NSDate()
        val local = now.timeIntervalSince1970 + NSTimeZone.localTimeZone.secondsFromGMTForDate(now)
        return kotlin.math.floor(local / 86400.0).toLong()
    }

    actual fun language(): String =
        (NSLocale.preferredLanguages.firstOrNull() as? String)?.substringBefore('-')
            ?: NSLocale.currentLocale.languageCode
}
