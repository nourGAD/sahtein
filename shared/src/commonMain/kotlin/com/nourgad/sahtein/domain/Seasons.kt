package com.nourgad.sahtein.domain

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** A dated banner on the home screen. Dates are ISO (yyyy-mm-dd), both inclusive. */
data class Season(
    val id: String, val start: String, val end: String, val emoji: String,
    val title: Tx, val body: Tx, val button: Tx? = null,
    /** "app:<feature id>" (same ids as the Services tab) or an https link. */
    val action: String = "", val off: Boolean = false,
)

data class SocialLinks(val links: Map<String, String>) {
    companion object {
        val keys = listOf("instagram", "facebook", "tiktok", "youtube", "x", "telegram", "whatsapp", "website", "email")
        val defaults = SocialLinks(mapOf("youtube" to "https://www.youtube.com/@PocketAppsHub", "whatsapp" to "https://wa.me/201040056434", "email" to "nour0gad@gmail.com"))
        fun label(k: String) = when (k) {
            "instagram" -> "📸 Instagram"; "facebook" -> "👍 Facebook"; "tiktok" -> "🎵 TikTok"; "youtube" -> "▶️ YouTube"; "x" -> "✖️ X"
            "telegram" -> "✈️ Telegram"; "whatsapp" -> "💬 WhatsApp"; "website" -> "🌐 Website"; "email" -> "✉️ Email"; else -> k
        }
    }
}

data class RemoteConfig(val seasons: List<Season>, val social: SocialLinks, val hideBuiltIn: Boolean) {
    companion object { val empty = RemoteConfig(emptyList(), SocialLinks(emptyMap()), false) }
}

/** Occasions celebrated in Egypt, with a short healthy tip. Remote seasons with the same id replace these. */
object Seasons {
    private fun d(y: Int, m: Int, day: Int) = LocalDate(y, m, day)
    private fun s(id: String, from: LocalDate, to: LocalDate, emoji: String, title: Tx, body: Tx, button: Tx?, action: String) =
        Season("$id-${from.year}", from.toString(), to.toString(), emoji, title, body, button, action)

    val builtIn: List<Season> by lazy {
        val out = mutableListOf<Season>()
        for (y in 2026..2030) {
            out += s("christmas", d(y, 12, 24), d(y, 12, 26), "🎄", Tx("Merry Christmas!", "كريسماس سعيد!"),
                Tx("Enjoy the sweets slowly: a slice of cake is about 350 kcal. Log it and carry on, no guilt.",
                    "استمتع بالحلويات بالراحة: حتة الكيك حوالي ٣٥٠ سعرة. سجّلها وكمّل يومك من غير تأنيب ضمير."),
                Tx("Log it", "سجّلها"), "app:search")
            out += s("newyear", d(y, 12, 31), d(y + 1, 1, 2), "🎆", Tx("Happy New Year!", "سنة جديدة سعيدة!"),
                Tx("Start with one small habit you can keep, like 8 glasses of water a day.",
                    "ابدأ بعادة واحدة صغيرة تقدر تكمّل عليها، زي ٨ كوبايات ماية في اليوم."),
                Tx("Water", "الماية"), "app:water")
            if (y >= 2027) out += s("coptic_christmas", d(y, 1, 6), d(y, 1, 8), "🎄", Tx("Merry Christmas!", "عيد ميلاد مجيد!"),
                Tx("Back from fasting? Go easy on the first heavy meals and keep the salad on the table.",
                    "خلصت الصيام؟ خُد الأكلات التقيلة الأولانية بالراحة، وخلي السلطة على السفرة."),
                Tx("Log a meal", "سجّل وجبة"), "app:search")
            if (y >= 2027) out += s("mothers_day", d(y, 3, 20), d(y, 3, 21), "💐", Tx("Happy Mother's Day", "كل سنة وماما طيبة"),
                Tx("Make it a healthy challenge together: start a friends' group with her.",
                    "اعملوها تحدي صحي سوا: اعمل جروب أصحاب وضيفها فيه."),
                Tx("Friends' challenge", "تحدي الأصحاب"), "app:friends")
        }
        for (start in Ramadan.starts) {
            out += s("ramadan", start.plus(DatePeriod(days = -3)), start.plus(DatePeriod(days = 2)), "🌙", Tx("Ramadan Kareem", "رمضان كريم"),
                Tx("Turn on Ramadan mode for suhoor and iftar targets and reminders at prayer times.",
                    "فعّل وضع رمضان عشان أهداف السحور والفطار والتذكير على مواعيد الأذان."),
                Tx("Ramadan mode", "وضع رمضان"), "app:ramadan")
            val fitr = start.plus(DatePeriod(days = 29))
            out += s("eid_fitr", fitr, fitr.plus(DatePeriod(days = 3)), "🎉", Tx("Eid Mubarak!", "عيد فطر مبارك!"),
                Tx("One kahk is about 165 kcal. Two or three with tea is plenty, and drink water between visits.",
                    "الكحكة حوالي ١٦٥ سعرة. ٢ أو ٣ مع الشاي كفاية، واشرب ماية بين الزيارات."),
                Tx("Log kahk", "سجّل الكحك"), "app:search")
            val adha = fitr.plus(DatePeriod(days = 69))
            out += s("eid_adha", adha.plus(DatePeriod(days = -1)), adha.plus(DatePeriod(days = 3)), "🐑", Tx("Eid al-Adha Mubarak!", "عيد أضحى مبارك!"),
                Tx("A 150 g plate of meat is about 375 kcal. Trim the fat, grill or boil it, and fill half the plate with salad.",
                    "طبق لحمة ١٥٠ جم حوالي ٣٧٥ سعرة. شيل الدهن، اشويها أو اسلقها، وخلي نص الطبق سلطة."),
                Tx("Log a meal", "سجّل وجبة"), "app:search")
        }
        listOf(d(2027, 5, 3), d(2028, 4, 17), d(2029, 4, 9), d(2030, 4, 29)).forEach { day ->
            out += s("sham_el_nessim", day.plus(DatePeriod(days = -1)), day, "🌸", Tx("Happy Sham El-Nessim", "شم نسيم سعيد"),
                Tx("Feseekh and herring are very salty: drink plenty of water. If you have high blood pressure or kidney problems, ask your doctor first.",
                    "الفسيخ والرنجة ملحهم عالي جدًا: اشرب ماية كتير. ولو عندك ضغط عالي أو مشاكل في الكلى، اسأل دكتورك الأول."),
                Tx("Water", "الماية"), "app:water")
        }
        out
    }

    /** The banner to show today: remote seasons first (they can switch a built-in one off), then built-in ones. */
    fun active(todayIso: String, remote: RemoteConfig): Season? {
        val remoteIds = remote.seasons.map { it.id }.toSet()
        val candidates = remote.seasons + if (remote.hideBuiltIn) emptyList() else builtIn.filter { b -> b.id !in remoteIds && b.id.substringBeforeLast('-') !in remoteIds }
        return candidates.firstOrNull { !it.off && todayIso >= it.start && todayIso <= it.end }
    }
}

/** Store links used in every share text. */
object StoreLinks {
    const val PLAY = "https://play.google.com/store/apps/details?id=com.nourgad.sahtein"
    const val APPLE = "https://apps.apple.com/app/id6852425774"
    fun text(arabic: Boolean) = if (arabic) "أندرويد: $PLAY\nآيفون: $APPLE" else "Android: $PLAY\niPhone: $APPLE"
}
