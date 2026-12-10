package com.nourgad.sahtein.domain

// Approximate recipe averages, not verified restaurant or clinical nutrition labels.
internal object FoodDbRegional {
    val items = listOf(
        Food("levant_tabbouleh", "Tabbouleh (est.)", "تبولة (تقديري)", 125.0, 2.0, 12.0, 8.0, u("serving" to 150.0), listOf("tabouleh", "تبوله")),
        Food("levant_fattoush", "Fattoush (est.)", "فتوش (تقديري)", 110.0, 2.0, 12.0, 6.0, u("serving" to 150.0), listOf("fattoosh", "فتّوش")),
        Food("levant_mujaddara", "Mujaddara (est.)", "مجدرة (تقديري)", 145.0, 6.0, 24.0, 3.0, u("serving" to 150.0), listOf("mujadara", "مجدّرة")),
        Food("levant_baba_ghanouj", "Baba ghanouj (est.)", "بابا غنوج (تقديري)", 115.0, 3.0, 8.0, 8.0, u("serving" to 150.0), listOf("baba ganoush", "بابا غنوج")),
        Food("levant_labneh", "Labneh (est.)", "لبنة (تقديري)", 175.0, 8.0, 6.0, 13.0, u("serving" to 150.0), listOf("labne", "لبنه")),
        Food("levant_manakish_zaatar", "Manakish zaatar (est.)", "مناقيش زعتر (تقديري)", 290.0, 7.0, 39.0, 12.0, u("serving" to 150.0), listOf("manoushe", "منقوشة زعتر")),
        Food("levant_kibbeh", "Baked kibbeh (est.)", "كبة بالفرن (تقديري)", 205.0, 13.0, 17.0, 9.0, u("serving" to 150.0), listOf("kibbe", "كبة")),
        Food("levant_fatteh_yogurt", "Yogurt fatteh (est.)", "فتة حمص ولبن (تقديري)", 155.0, 7.0, 18.0, 6.0, u("serving" to 150.0), listOf("fatteh", "فتة حمص")),
        Food("gulf_harees", "Harees (est.)", "هريس (تقديري)", 140.0, 9.0, 18.0, 3.5, u("serving" to 150.0), listOf("haris", "هريسة")),
        Food("gulf_jareesh", "Jareesh (est.)", "جريش (تقديري)", 130.0, 5.0, 19.0, 4.0, u("serving" to 150.0), listOf("jareesh", "جريش")),
        Food("gulf_machboos", "Chicken machboos (est.)", "مجبوس دجاج (تقديري)", 170.0, 11.0, 20.0, 5.0, u("serving" to 150.0), listOf("machbous", "مكبوس")),
        Food("gulf_margoog", "Margoog stew (est.)", "مرقوق (تقديري)", 120.0, 6.0, 16.0, 4.0, u("serving" to 150.0), listOf("margoug", "مرقوق")),
        Food("gulf_saleeg", "Saleeg rice with chicken (est.)", "سليق دجاج (تقديري)", 160.0, 9.0, 21.0, 5.0, u("serving" to 150.0), listOf("saleeq", "سليق")),
        Food("gulf_thareed", "Thareed stew (est.)", "ثريد (تقديري)", 140.0, 7.0, 17.0, 5.0, u("serving" to 150.0), listOf("tharid", "ثريد")),
        Food("gulf_balalaeet", "Balaleet (est.)", "بلاليط (تقديري)", 210.0, 6.0, 31.0, 7.0, u("serving" to 150.0), listOf("balaleet", "بلاليط")),
        Food("egy_sayadieh", "Sayadieh rice (est.)", "رز صيادية (تقديري)", 160.0, 3.0, 29.0, 4.0, u("serving" to 150.0), listOf("sayadieh", "صيادية")),
        Food("egy_feseekh", "Feseekh fish (est.)", "فسيخ (تقديري)", 190.0, 24.0, 0.0, 10.0, u("serving" to 150.0), listOf("feseekh", "فسيخ")),
        Food("egy_roz_b_laban", "Rice pudding (est.)", "أرز باللبن (تقديري)", 140.0, 4.0, 23.0, 4.0, u("serving" to 150.0), listOf("roz bel laban", "رز بلبن")),
        Food("egy_kishk", "Egyptian kishk (est.)", "كشك مصري (تقديري)", 110.0, 4.0, 16.0, 3.0, u("serving" to 150.0), listOf("kishk", "كشك")),
        Food("egy_batates_stew", "Potato tomato stew (est.)", "بطاطس بالصلصة (تقديري)", 95.0, 2.0, 15.0, 3.0, u("serving" to 150.0), listOf("batates", "بطاطس بالصلصة")),
        Food("arab_freekeh", "Cooked freekeh (est.)", "فريكة مطبوخة (تقديري)", 125.0, 5.0, 24.0, 1.0, u("serving" to 150.0), listOf("freekeh", "فريك")),
        Food("arab_bulgur", "Cooked bulgur (est.)", "برغل مطبوخ (تقديري)", 83.0, 3.0, 19.0, 0.2, u("serving" to 150.0), listOf("bulgur", "برغل")),
        Food("arab_tahini_sauce", "Tahini sauce (est.)", "سلطة طحينة (تقديري)", 210.0, 5.0, 8.0, 18.0, u("serving" to 150.0), listOf("tahina", "طحينة بالليمون")),
        Food("arab_dates_stuffed", "Dates with nuts (est.)", "تمر محشي بالمكسرات (تقديري)", 340.0, 5.0, 56.0, 11.0, u("serving" to 150.0), listOf("stuffed dates", "تمر محشي")),
    )
}
