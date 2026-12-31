package com.nourgad.sahtein.domain

import kotlinx.datetime.LocalDate
import kotlin.math.*

/** A city for prayer times. [fajrAngle]: Egypt 19.5°, Umm al-Qura 18.5°, others 18°. */
data class City(val id: String, val en: String, val ar: String, val lat: Double, val lon: Double, val fajrAngle: Double)

/** Fajr (start of the fast) and Maghrib (iftar) as minutes after local midnight. */
data class FastDay(val fajr: Int, val maghrib: Int) {
    /** Suggested suhoor reminder: 45 minutes before Fajr. */
    val suhoorReminder get() = (fajr - 45).mod(1440)
    val fastMinutes get() = (maghrib - fajr).mod(1440)
}

object Ramadan {
    val cities = listOf(
        City("cairo", "Cairo", "القاهرة", 30.0444, 31.2357, 19.5),
        City("giza", "Giza", "الجيزة", 30.0131, 31.2089, 19.5),
        City("alex", "Alexandria", "الإسكندرية", 31.2001, 29.9187, 19.5),
        City("mansoura", "Mansoura", "المنصورة", 31.0409, 31.3785, 19.5),
        City("tanta", "Tanta", "طنطا", 30.7865, 31.0004, 19.5),
        City("zagazig", "Zagazig", "الزقازيق", 30.5877, 31.5020, 19.5),
        City("portsaid", "Port Said", "بورسعيد", 31.2653, 32.3019, 19.5),
        City("ismailia", "Ismailia", "الإسماعيلية", 30.5965, 32.2715, 19.5),
        City("suez", "Suez", "السويس", 29.9668, 32.5498, 19.5),
        City("minya", "Minya", "المنيا", 28.1099, 30.7503, 19.5),
        City("asyut", "Asyut", "أسيوط", 27.1809, 31.1837, 19.5),
        City("sohag", "Sohag", "سوهاج", 26.5591, 31.6957, 19.5),
        City("luxor", "Luxor", "الأقصر", 25.6872, 32.6396, 19.5),
        City("aswan", "Aswan", "أسوان", 24.0889, 32.8998, 19.5),
        City("hurghada", "Hurghada", "الغردقة", 27.2579, 33.8116, 19.5),
        City("riyadh", "Riyadh", "الرياض", 24.7136, 46.6753, 18.5),
        City("jeddah", "Jeddah", "جدة", 21.4858, 39.1925, 18.5),
        City("makkah", "Makkah", "مكة", 21.3891, 39.8579, 18.5),
        City("madinah", "Madinah", "المدينة", 24.5247, 39.5692, 18.5),
        City("dammam", "Dammam", "الدمام", 26.4207, 50.0888, 18.5),
        City("dubai", "Dubai", "دبي", 25.2048, 55.2708, 18.2),
        City("abudhabi", "Abu Dhabi", "أبوظبي", 24.4539, 54.3773, 18.2),
        City("kuwait", "Kuwait", "الكويت", 29.3759, 47.9774, 18.0),
        City("doha", "Doha", "الدوحة", 25.2854, 51.5310, 18.0),
        City("muscat", "Muscat", "مسقط", 23.5880, 58.3829, 18.0),
        City("amman", "Amman", "عمّان", 31.9454, 35.9284, 18.0),
    )

    fun city(id: String?) = cities.firstOrNull { it.id == id } ?: cities.first()

    /** Expected 1 Ramadan (Umm al-Qura / astronomical; the official start may differ by a day). */
    internal val starts = listOf(
        LocalDate(2027, 2, 8), LocalDate(2028, 1, 28), LocalDate(2029, 1, 16), LocalDate(2030, 1, 5),
    )

    /** Expected first day of the Ramadan that contains [day] or comes next. */
    fun expectedStart(day: Long): LocalDate? =
        starts.firstOrNull { it.toEpochDays() + 30 > day }

    /** Day number (1..30) if [day] falls in the expected Ramadan, else null. */
    fun dayOfRamadan(day: Long): Int? {
        val s = expectedStart(day)?.toEpochDays()?.toLong() ?: return null
        return if (day in s..(s + 29)) (day - s + 1).toInt() else null
    }

    /** Days until the expected start (positive), or null if already started / unknown. */
    fun daysUntil(day: Long): Long? {
        val s = expectedStart(day)?.toEpochDays()?.toLong() ?: return null
        return if (day < s) s - day else null
    }

    /**
     * Fajr and Maghrib for [epochDay] in [city], using the phone's UTC offset [utcOffsetMinutes].
     * Standard solar position formulas (accuracy about ±2 minutes).
     */
    fun times(epochDay: Long, city: City, utcOffsetMinutes: Int): FastDay {
        val jd = epochDay + 2440587.5 - city.lon / 360.0 + 0.5
        val d = jd - 2451545.0
        val g = rad((357.529 + 0.98560028 * d).mod(360.0))
        val q = (280.459 + 0.98564736 * d).mod(360.0)
        val l = rad((q + 1.915 * sin(g) + 0.020 * sin(2 * g)).mod(360.0))
        val e = rad(23.439 - 0.00000036 * d)
        val ra = (deg(atan2(cos(e) * sin(l), cos(l))) / 15.0).mod(24.0)
        val decl = asin(sin(e) * sin(l))
        val eqt = ((q / 15.0 - ra) + 12.0).mod(24.0) - 12.0
        val noon = 12.0 + utcOffsetMinutes / 60.0 - city.lon / 15.0 - eqt
        fun hourAngle(angle: Double): Double {
            val la = rad(city.lat)
            val v = ((-sin(rad(angle)) - sin(la) * sin(decl)) / (cos(la) * cos(decl))).coerceIn(-1.0, 1.0)
            return deg(acos(v)) / 15.0
        }
        val sunset = noon + hourAngle(0.833)
        val fajr = noon - hourAngle(city.fajrAngle)
        // Egyptian calendars add a minute or two of caution to Maghrib.
        return FastDay(fajr = (fajr * 60).roundToInt().mod(1440), maghrib = (sunset * 60 + 2).roundToInt().mod(1440))
    }

    /** How the day's calories are split in Ramadan: iftar, an evening snack, suhoor. */
    val split = listOf(
        Triple("iftar", Tx("Iftar", "الفطار"), 0.45),
        Triple("snack", Tx("Evening snack", "سناك بالليل"), 0.20),
        Triple("suhoor", Tx("Suhoor", "السحور"), 0.35),
    )

    val tips = listOf(
        Tx("Break your fast with water and 2–3 dates, pray, then eat your main meal slowly.",
            "افطر على ماية و٢–٣ تمرات، صلّي، وبعدين كُل الوجبة الأساسية على مهلك."),
        Tx("Spread 8 glasses of water between iftar and suhoor: one every hour is easier than a lot at once.",
            "وزّع ٨ كوبايات ماية بين الفطار والسحور: كوباية كل ساعة أسهل من كتير مرة واحدة."),
        Tx("Suhoor with protein and fibre (foul, eggs, yogurt, oats, whole bread) keeps you full longer.",
            "السحور اللي فيه بروتين وألياف (فول، بيض، زبادي، شوفان، عيش بلدي) بيشبّعك أطول."),
        Tx("Go easy on very salty food at suhoor (pickles, salty cheese): it makes you thirsty all day.",
            "قلّل الأكل المالح أوي في السحور (مخلل، جبنة قديمة): بيعطّشك طول اليوم."),
        Tx("Ramadan desserts add up fast: one piece of kunafa or qatayef a day fits most plans.",
            "حلويات رمضان بتزيد بسرعة: حتة كنافة أو قطايف واحدة في اليوم بتمشي مع معظم الخطط."),
        Tx("Fried food every day is heavy: try grilling or the oven a few times a week.",
            "المقلي كل يوم تقيل: جرّب المشوي أو الفرن كذا مرة في الأسبوع."),
        Tx("Light workouts are best 1–2 hours after iftar, not while fasting.",
            "التمرين الخفيف أحسن بعد الفطار بساعة أو ساعتين، مش وانت صايم."),
        Tx("Fasting isn't safe for everyone. If you have a health condition, are pregnant or take medicine, ask your doctor first.",
            "الصيام مش آمن للكل. لو عندك مشكلة صحية أو حامل أو بتاخد علاج، اسأل دكتورك الأول."),
    )

    fun tipFor(day: Long): Tx = tips[day.mod(tips.size.toLong()).toInt()]

    private fun rad(x: Double) = x * PI / 180.0
    private fun deg(x: Double) = x * 180.0 / PI
}

/** "17:38" style label for a minute of the day. */
fun clockLabel(minuteOfDay: Int): String {
    val m = minuteOfDay.mod(1440)
    return "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}"
}
