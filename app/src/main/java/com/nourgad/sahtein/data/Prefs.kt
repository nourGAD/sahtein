package com.nourgad.sahtein.data

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import com.nourgad.sahtein.domain.LangCtx

/** App language chosen by the user ("ar" / "en"); falls back to the phone language. */
object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("sahtein", Context.MODE_PRIVATE)

    fun language(c: Context): String? = sp(c).getString("lang", null)

    fun isArabic(c: Context): Boolean = when (language(c)) {
        "ar" -> true
        "en" -> false
        else -> LangCtx.deviceIsArabic()
    }

    fun setLanguage(c: Context, code: String) {
        sp(c).edit().putString("lang", code).apply()
        // Android 13+: also switch the app's system locale (dates, time picker, app name).
        if (Build.VERSION.SDK_INT >= 33) {
            c.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(code)
        }
    }
}
