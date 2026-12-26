package com.nourgad.sahtein.domain

/**
 * More foods (v0.4): Egyptian home dishes, street food, sweets and popular restaurant meals.
 * Values per 100 g / 100 ml. Restaurant items use the chains' published nutrition where available,
 * home dishes use typical Egyptian recipes. To be reviewed by a nutritionist.
 */
internal object FoodDbV4 {
    private fun f(
        id: String, en: String, ar: String, kcal: Double, p: Double, c: Double, fat: Double,
        units: List<Pair<String, Double>>, vararg syn: String,
    ) = Food(id, en, ar, kcal, p, c, fat, units, syn.toList())

    val items: List<Food> = listOf(
        // ---------- Egyptian home cooking ----------
        f("eggah", "Eggah (herb omelette)", "عجة", 200.0, 11.0, 6.0, 15.0, u("piece" to 120.0), "عجة", "عجه", "eggah"),
        f("foul_eskandarani", "Foul Eskandarani", "فول إسكندراني", 140.0, 7.0, 15.0, 6.0, u("plate" to 250.0, "sandwich" to 120.0), "فول اسكندراني", "فول إسكندراني"),
        f("torly", "Torly (mixed vegetable stew)", "تورلي", 95.0, 2.5, 10.0, 5.0, u("plate" to 300.0), "تورلي", "torly"),
        f("kosa_bechamel", "Zucchini with béchamel", "كوسة بالبشاميل", 140.0, 6.0, 9.0, 9.0, u("plate" to 300.0), "كوسه بالبشاميل", "كوسة بشاميل"),
        f("roz_meammar", "Roz meammar (baked rice)", "رز معمر", 210.0, 5.0, 24.0, 10.5, u("plate" to 250.0), "رز معمر", "أرز معمر"),
        f("goulash_meat", "Goulash with meat (filo)", "جلاش باللحمة", 300.0, 12.0, 25.0, 17.0, u("piece" to 120.0), "جلاش لحمة", "جلاش"),
        f("goulash_cheese", "Goulash with cheese (filo)", "جلاش بالجبنة", 310.0, 10.0, 26.0, 18.0, u("piece" to 120.0), "جلاش جبنة"),
        f("kebab", "Kebab (grilled lamb)", "كباب", 250.0, 25.0, 1.0, 16.0, u("serving" to 200.0, "piece" to 30.0), "كباب", "kebab"),
        f("lamb_chops", "Lamb chops (rish)", "ريش ضاني", 280.0, 25.0, 0.0, 20.0, u("piece" to 60.0), "ريش", "ريش ضاني", "lamb chops"),
        f("moza", "Lamb shank (moza)", "موزة ضاني", 230.0, 26.0, 0.0, 14.0, u("piece" to 250.0), "موزة", "موزه"),
        f("kofta_tray", "Kofta tray with potatoes", "صينية كفتة بالبطاطس", 170.0, 9.0, 10.0, 10.5, u("plate" to 300.0), "صينية كفتة", "كفتة بالبطاطس"),
        f("cabbage_mahshi", "Stuffed cabbage", "محشي كرنب", 160.0, 3.0, 24.0, 6.0, u("piece" to 30.0, "plate" to 300.0), "محشي كرنب", "كرنب"),
        f("macarona_white", "Pasta with white sauce (Alfredo)", "مكرونة وايت صوص", 190.0, 7.0, 22.0, 8.5, u("plate" to 300.0), "وايت صوص", "الفريدو", "alfredo"),
        f("negresco", "Pasta negresco", "مكرونة نجرسكو", 185.0, 9.0, 19.0, 8.0, u("plate" to 300.0), "نجرسكو", "negresco"),
        f("mac_cheese", "Mac and cheese", "ماك اند تشيز", 165.0, 7.0, 20.0, 6.5, u("plate" to 250.0), "ماك اند تشيز", "mac and cheese"),
        f("kabsa", "Chicken kabsa", "كبسة فراخ", 165.0, 10.0, 18.0, 6.0, u("plate" to 400.0), "كبسة", "kabsa"),
        f("mandi", "Chicken mandi", "مندي فراخ", 170.0, 11.0, 17.0, 6.5, u("plate" to 400.0), "مندي", "mandi"),
        f("chicken_rice_plate", "Grilled chicken with rice", "فراخ مشوية برز", 160.0, 13.0, 15.0, 5.5, u("plate" to 450.0), "فراخ برز", "وجبة فراخ مشوية"),
        f("sogo2", "Egyptian sausage (sogo')", "سجق", 290.0, 15.0, 4.0, 24.0, u("serving" to 150.0), "سجق", "سجق اسكندراني", "sogo2"),

        // ---------- Street food sandwiches ----------
        f("foul_sandwich", "Foul sandwich", "ساندوتش فول", 200.0, 7.0, 30.0, 6.0, u("sandwich" to 130.0), "ساندويتش فول", "ساندوتش فول"),
        f("tameya_sandwich", "Taameya sandwich", "ساندوتش طعمية", 260.0, 8.0, 33.0, 11.0, u("sandwich" to 130.0), "ساندويتش طعمية", "ساندوتش فلافل"),
        f("fries_sandwich", "Fries sandwich", "ساندوتش بطاطس", 270.0, 5.0, 38.0, 11.0, u("sandwich" to 140.0), "ساندويتش بطاطس", "ساندوتش بطاطس"),
        f("egg_sandwich", "Egg sandwich", "ساندوتش بيض", 230.0, 9.0, 26.0, 10.0, u("sandwich" to 130.0), "ساندويتش بيض", "ساندوتش بيض بسطرمة"),
        f("kebda_sandwich", "Alexandrian liver sandwich", "ساندوتش كبدة", 230.0, 12.0, 24.0, 9.5, u("sandwich" to 150.0), "ساندويتش كبدة", "كبدة اسكندراني ساندوتش"),
        f("sogo2_sandwich", "Sausage sandwich", "ساندوتش سجق", 280.0, 11.0, 25.0, 15.0, u("sandwich" to 150.0), "ساندويتش سجق"),
        f("kofta_sandwich", "Kofta sandwich", "ساندوتش كفتة", 250.0, 13.0, 22.0, 12.0, u("sandwich" to 180.0), "ساندويتش كفتة"),
        f("shawerma_chicken_sandwich", "Chicken shawerma sandwich", "ساندوتش شاورما فراخ", 230.0, 13.0, 23.0, 9.5, u("sandwich" to 220.0), "شاورما فراخ", "شاورما سوري"),
        f("shawerma_meat_sandwich", "Meat shawerma sandwich", "ساندوتش شاورما لحمة", 250.0, 13.0, 22.0, 12.0, u("sandwich" to 220.0), "شاورما لحمة", "شاورما لحم"),
        f("shawerma_arabi", "Shawerma arabi meal", "وجبة شاورما عربي", 200.0, 11.0, 20.0, 8.5, u("plate" to 450.0), "شاورما عربي", "عربي شاورما"),
        f("fajita_sandwich", "Chicken fajita sandwich", "ساندوتش فاهيتا", 210.0, 12.0, 22.0, 8.0, u("sandwich" to 220.0), "فاهيتا", "fajita"),
        f("crispy_sandwich", "Crispy chicken sandwich", "ساندوتش كريسبي", 260.0, 12.0, 26.0, 12.0, u("sandwich" to 200.0), "كريسبي", "crispy"),
        f("chicken_wrap", "Grilled chicken wrap", "راب فراخ مشوية", 190.0, 13.0, 20.0, 6.5, u("piece" to 250.0), "راب فراخ", "wrap"),

        // ---------- Restaurants & fast food ----------
        f("big_mac", "Big Mac (McDonald's)", "بيج ماك (ماكدونالدز)", 251.0, 11.6, 20.0, 13.6, u("piece" to 219.0), "بيج ماك", "big mac", "ماكدونالدز"),
        f("mcchicken", "McChicken (McDonald's)", "ماك تشيكن", 280.0, 10.0, 28.0, 14.7, u("piece" to 143.0), "ماك تشيكن", "mcchicken"),
        f("mc_fries", "Fast-food fries (medium)", "بطاطس فاست فود وسط", 288.0, 3.4, 38.0, 13.5, u("serving" to 111.0), "بطاطس ماكدونالدز", "فرنش فرايز وسط"),
        f("cheeseburger_ff", "Cheeseburger (fast food)", "تشيز برجر", 263.0, 13.0, 28.0, 11.0, u("piece" to 114.0), "تشيز برجر", "cheeseburger"),
        f("whopper", "Whopper (Burger King)", "وابر (برجر كينج)", 227.0, 9.7, 17.0, 13.5, u("piece" to 290.0), "وابر", "whopper", "برجر كينج"),
        f("zinger", "Zinger sandwich (KFC)", "زنجر (كنتاكي)", 225.0, 12.5, 20.0, 10.5, u("piece" to 200.0), "زنجر", "zinger", "كنتاكي ساندوتش"),
        f("coleslaw", "Coleslaw", "كول سلو", 150.0, 1.0, 13.0, 10.5, u("serving" to 100.0), "كول سلو", "coleslaw"),
        f("restaurant_burger", "Restaurant beef burger", "برجر مطعم", 250.0, 13.0, 19.0, 13.5, u("sandwich" to 280.0), "برجر بفلو", "برجر لحمة مطعم"),
        f("pizza_pepperoni", "Pepperoni pizza", "بيتزا بيبروني", 290.0, 12.0, 32.0, 12.5, u("slice" to 110.0), "بيبروني", "pepperoni"),
        f("pizza_margherita", "Margherita pizza", "بيتزا مارجريتا", 255.0, 11.0, 31.0, 9.5, u("slice" to 100.0), "مارجريتا", "margherita"),
        f("sub_turkey", "Turkey sub (6 inch)", "ساب تركي ٦ إنش", 127.0, 8.2, 20.0, 1.6, u("piece" to 220.0), "صب واي", "subway", "ساب"),
        f("cinnamon_roll", "Cinnamon roll (Cinnabon-style)", "سينابون", 333.0, 5.7, 48.0, 13.6, u("piece" to 264.0), "سينابون", "cinnabon", "cinnamon roll"),
        f("frappuccino", "Iced blended coffee (Frappuccino)", "فرابتشينو", 85.0, 1.5, 15.0, 2.5, u("cup" to 350.0), "فرابتشينو", "frappe", "frappuccino"),
        f("cookie_choc", "Chocolate chip cookie", "كوكيز", 490.0, 5.0, 64.0, 24.0, u("piece" to 40.0), "كوكيز", "cookies"),
        f("waffle", "Waffle with chocolate", "وافل بالشوكولاتة", 330.0, 6.0, 42.0, 15.0, u("piece" to 120.0), "وافل", "waffle"),

        // ---------- Egyptian sweets ----------
        f("kahk", "Kahk (Eid cookies)", "كحك", 470.0, 6.0, 58.0, 24.0, u("piece" to 35.0), "كحك", "كعك", "kahk"),
        f("ghorayeba", "Ghorayeba", "غريبة", 520.0, 5.0, 58.0, 30.0, u("piece" to 25.0), "غريبة", "غريبه"),
        f("biscuit_eid", "Eid biscuits", "بسكويت العيد", 450.0, 7.0, 65.0, 18.0, u("piece" to 20.0), "بسكويت العيد"),
        f("petit_four", "Petit four", "بيتي فور", 500.0, 6.0, 60.0, 26.0, u("piece" to 12.0), "بيتي فور", "petit four"),
        f("balah_elsham", "Balah el sham", "بلح الشام", 400.0, 4.0, 48.0, 21.0, u("piece" to 25.0), "بلح الشام"),
        f("konafa_cream", "Konafa with cream", "كنافة بالقشطة", 330.0, 6.0, 40.0, 16.0, u("piece" to 120.0), "كنافة قشطة"),
        f("konafa_mango", "Konafa with mango", "كنافة بالمانجا", 300.0, 5.0, 42.0, 13.0, u("piece" to 120.0), "كنافة مانجا"),
        f("halawet_moled", "Mawlid sweets (sesame / peanut bar)", "حلاوة المولد", 480.0, 12.0, 55.0, 24.0, u("piece" to 30.0), "حلاوة المولد", "سمسمية", "فولية"),
        f("aish_saraya", "Aish el saraya", "عيش السرايا", 340.0, 4.0, 55.0, 12.0, u("slice" to 100.0), "عيش السرايا"),
        f("feteer_sweet", "Sweet feteer (sugar / honey)", "فطير حلو", 360.0, 6.0, 45.0, 17.0, u("slice" to 100.0), "فطير بالسكر", "فطير بالعسل"),
        f("feteer_meat", "Meat feteer", "فطير لحمة", 300.0, 11.0, 25.0, 17.0, u("slice" to 120.0), "فطير لحمة مفرومة"),

        // ---------- Drinks ----------
        f("iced_tea", "Iced tea (sweetened)", "شاي مثلج", 35.0, 0.0, 9.0, 0.0, u("can" to 330.0, "glass" to 250.0), "ايس تي", "iced tea"),
        f("smoothie", "Fruit smoothie", "سموذي فواكه", 60.0, 1.0, 14.0, 0.3, u("cup" to 350.0), "سموذي", "smoothie"),
        f("strawberry_juice", "Strawberry juice", "عصير فراولة", 55.0, 0.5, 13.0, 0.2, u("glass" to 250.0), "عصير فراوله"),
    )
}
