package com.nourgad.sahtein.domain

// Values per 100 g from common nutrition tables and typical Egyptian home recipes (estimates).
object FoodDbExtra {
    private fun f(id: String, en: String, ar: String, kcal: Double, p: Double, c: Double, fat: Double, units: List<Pair<String, Double>>, vararg syn: String) =
        Food(id, en, ar, kcal, p, c, fat, units, syn.toList())

    val items = listOf(
        // ---- Ramadan ----
        f("kharoub", "Carob drink (kharoub)", "خروب", 65.0, 0.3, 16.0, 0.0, u("glass" to 250.0), "kharoub", "خرّوب", "عصير خروب"),
        f("khoshaf", "Khoshaf (dried fruit in syrup)", "خشاف", 120.0, 1.2, 28.0, 1.0, u("bowl" to 200.0), "khoshaf", "خشاف ياميش"),
        f("yamish_mix", "Yamish mix (dried fruits & nuts)", "ياميش مشكل", 420.0, 8.0, 52.0, 20.0, u("handful" to 30.0), "yamish", "ياميش", "مكسرات وزبيب"),
        f("lisan_asfour", "Orzo soup (lisan asfour)", "شوربة لسان عصفور", 70.0, 3.5, 10.0, 1.8, u("bowl" to 250.0), "lisan asfour", "شوربة لسان العصفور", "شوربة"),
        f("lentil_soup_r", "Lentil soup (Ramadan style)", "شوربة عدس", 95.0, 5.5, 14.0, 2.0, u("bowl" to 250.0), "adas", "عدس أصفر"),
        f("qatayef_nuts", "Qatayef with nuts (fried, syrup)", "قطايف بالمكسرات", 390.0, 6.0, 48.0, 19.0, u("piece" to 55.0), "atayef nuts", "قطايف مكسرات"),
        f("qatayef_cream", "Qatayef with cream (baked)", "قطايف بالقشطة", 300.0, 6.0, 40.0, 13.0, u("piece" to 60.0), "atayef cream", "قطايف قشطة"),
        f("basbousa_nuts", "Basbousa with nuts", "بسبوسة بالمكسرات", 400.0, 6.0, 58.0, 16.0, u("piece" to 70.0), "basbousa", "بسبوسة"),
        f("mahshi_mix", "Mahshi mix (stuffed vegetables)", "محشي مشكل", 140.0, 2.5, 22.0, 5.0, u("piece" to 45.0, "plate" to 300.0), "mahshi", "محشي", "محشي كرنب", "محشي ورق عنب"),
        f("sambousek_meat", "Meat sambousek (fried)", "سمبوسك لحمة", 300.0, 11.0, 26.0, 17.0, u("piece" to 35.0), "sambousek meat", "سمبوسك باللحمة"),
        f("sambousek_cheese", "Cheese sambousek (fried)", "سمبوسك جبنة", 310.0, 9.0, 27.0, 18.0, u("piece" to 30.0), "sambousek cheese", "سمبوسك بالجبنة"),
        f("mehalabia", "Mehalabia (milk pudding)", "مهلبية", 125.0, 3.5, 20.0, 3.5, u("bowl" to 150.0), "muhallabia", "مهلبيه"),
        f("ruz_meammar", "Roz meammar (baked rice with cream)", "رز معمر", 210.0, 5.0, 24.0, 10.0, u("plate" to 250.0), "meammar", "أرز معمر"),
        f("fattah_meat", "Fatta with meat", "فتة باللحمة", 210.0, 10.0, 20.0, 10.0, u("plate" to 350.0), "fatteh", "فته"),

        // ---- Keto friendly (net carbs ≤ 5 g per 100 g) ----
        f("salmon_grilled", "Grilled salmon", "سلمون مشوي", 206.0, 22.0, 0.0, 13.0, u("piece" to 150.0), "salmon", "سالمون"),
        f("halloumi_grilled", "Grilled halloumi", "حلوم مشوي", 320.0, 21.0, 2.0, 25.0, u("slice" to 30.0), "halloumi", "جبنة حلومي"),
        f("beef_bacon", "Beef bacon", "بيكون لحم بقري", 400.0, 30.0, 1.0, 31.0, u("slice" to 12.0), "bacon", "بيكون"),
        f("turkey_bacon", "Turkey bacon", "بيكون رومي", 220.0, 25.0, 2.0, 13.0, u("slice" to 15.0), "turkey bacon", "بيكون فراخ"),
        f("chicken_wings", "Grilled chicken wings", "أجنحة فراخ مشوية", 240.0, 24.0, 0.0, 16.0, u("piece" to 35.0), "wings", "جوانح", "اجنحة"),
        f("chicken_thigh_skin", "Chicken thigh with skin (grilled)", "ورك فراخ بالجلد مشوي", 230.0, 24.0, 0.0, 15.0, u("piece" to 130.0), "chicken thigh", "وراك"),
        f("ribeye_steak", "Ribeye steak (grilled)", "ستيك ريب آي", 290.0, 24.0, 0.0, 22.0, u("piece" to 200.0), "ribeye", "ستيك"),
        f("liver_beef", "Beef liver (fried, little oil)", "كبدة بلدي", 190.0, 26.0, 4.0, 8.0, u("sandwich" to 100.0, "plate" to 150.0), "kebda", "كبدة"),
        f("cauli_rice", "Cauliflower rice", "رز قرنبيط", 30.0, 2.0, 3.0, 0.5, u("cup" to 110.0), "cauliflower rice", "رز كيتو"),
        f("zoodles", "Zucchini noodles", "مكرونة كوسة", 20.0, 1.5, 3.0, 0.3, u("cup" to 120.0), "zoodles", "زودلز"),
        f("keto_bread", "Keto bread (almond flour)", "عيش كيتو", 270.0, 12.0, 5.0, 22.0, u("slice" to 35.0), "keto bread", "خبز كيتو"),
        f("fathead_pizza", "Keto pizza (fathead dough)", "بيتزا كيتو", 280.0, 16.0, 5.0, 22.0, u("slice" to 80.0), "keto pizza", "بيتزا بدون عجين"),
        f("bulletproof_coffee", "Coffee with butter & MCT/coconut oil", "قهوة بالزبدة (كيتو)", 90.0, 0.1, 0.0, 10.0, u("cup" to 250.0), "bulletproof", "قهوة كيتو"),
        f("heavy_cream", "Heavy cream", "كريمة لباني", 340.0, 2.1, 2.8, 36.0, u("tbsp" to 15.0), "cream", "كريمة طبخ", "قشطة سايلة"),
        f("coconut_oil", "Coconut oil", "زيت جوز الهند", 892.0, 0.0, 0.0, 99.0, u("tbsp" to 14.0), "coconut oil", "زيت كوكونت"),
        f("chia_seeds", "Chia seeds", "بذور الشيا", 486.0, 17.0, 8.0, 31.0, u("tbsp" to 12.0), "chia", "شيا"),
        f("flax_seeds", "Flax seeds", "بذر الكتان", 534.0, 18.0, 2.0, 42.0, u("tbsp" to 10.0), "flax", "كتان"),
        f("macadamia", "Macadamia nuts", "مكاديميا", 718.0, 8.0, 5.0, 76.0, u("handful" to 28.0), "macadamia", "مكسرات مكاديميا"),
        f("pecans", "Pecans", "بيكان", 691.0, 9.0, 4.0, 72.0, u("handful" to 28.0), "pecan", "بقان"),
        f("almond_flour", "Almond flour", "دقيق لوز", 600.0, 21.0, 10.0, 52.0, u("cup" to 96.0), "almond flour", "دقيق اللوز"),
        f("cheddar_slice", "Cheddar cheese slice", "شريحة شيدر", 400.0, 25.0, 1.3, 33.0, u("slice" to 20.0), "cheddar slice"),
        f("mesh_cheese", "Mesh (aged cheese)", "مش", 220.0, 14.0, 3.0, 17.0, u("tbsp" to 20.0), "mesh", "مش بلدي"),
        f("rumi_cheese", "Roumi cheese", "جبنة رومي", 390.0, 26.0, 2.0, 31.0, u("slice" to 20.0), "roumi", "رومي"),
        f("labneh_full", "Full-fat labneh", "لبنة كاملة الدسم", 230.0, 7.0, 4.0, 20.0, u("tbsp" to 30.0), "labneh full fat"),
        f("greek_yogurt_full", "Full-fat Greek yogurt", "زبادي يوناني كامل الدسم", 97.0, 9.0, 4.0, 5.0, u("cup" to 170.0), "greek yogurt full fat", "زبادي يوناني"),
        f("olives_green", "Green olives", "زيتون أخضر", 145.0, 1.0, 4.0, 15.0, u("piece" to 4.0, "handful" to 30.0), "olives", "زيتون"),
        f("shirataki", "Shirataki noodles", "مكرونة شيراتاكي", 10.0, 0.0, 3.0, 0.0, u("serving" to 200.0), "shirataki", "مكرونة كونجاك"),
        f("egg_omelette_cheese", "Cheese omelette (butter)", "أومليت بالجبنة", 210.0, 13.0, 1.5, 17.0, u("serving" to 150.0), "omelette", "عجة بالجبنة"),
        f("chicken_shish", "Shish tawook (no bread)", "شيش طاووق", 165.0, 25.0, 2.5, 6.0, u("piece" to 30.0, "plate" to 250.0), "shish tawook", "شيش طاووق مشوي"),
        f("kofta_tarb", "Kofta in caul fat (tarb)", "طرب", 330.0, 18.0, 2.0, 28.0, u("piece" to 60.0), "tarb", "كفتة طرب"),
        f("stevia_drink", "Sugar-free soft drink", "مشروب غازي دايت", 1.0, 0.0, 0.0, 0.0, u("can" to 330.0), "diet soda", "دايت", "زيرو"),
    )
}

/** Simple keto check: at most 5 g carbs per 100 g. */
fun Food.ketoFriendly(): Boolean = c <= 5.0
