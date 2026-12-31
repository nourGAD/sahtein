package com.nourgad.sahtein.domain

/**
 * Popular restaurant items in Egypt. Values are estimates for a standard portion (not supplied by the restaurants):
 * international chains use their published global values, local shops a typical portion.
 */
data class Restaurant(val id: String, val en: String, val ar: String, val emoji: String, val items: List<Food>)

object Restaurants {
    private fun r(id: String, en: String, ar: String, emoji: String, vararg items: Item) =
        Restaurant(id, en, ar, emoji, items.map { it.toFood(id, en, ar) })

    /** kcal and macros are for the whole portion; unit is how it is ordered. */
    class Item(val id: String, val en: String, val ar: String, val grams: Double, val kcal: Double, val p: Double, val c: Double, val f: Double, val unit: String = "sandwich") {
        fun toFood(rid: String, ren: String, rar: String): Food {
            val k = 100.0 / grams
            return Food("r_${rid}_$id", "$en ($ren)", "$ar ($rar)", kcal * k, p * k, c * k, f * k, u(unit to grams),
                listOf(ren, rar, en, ar, "$rar $ar"))
        }
    }

    val all: List<Restaurant> = listOf(
        r("mcd", "McDonald's", "ماكدونالدز", "🍔",
            Item("bigmac", "Big Mac", "بيج ماك", 215.0, 550.0, 25.0, 45.0, 30.0),
            Item("mcroyale", "McRoyale", "ماك رويال", 220.0, 520.0, 30.0, 42.0, 26.0),
            Item("mcchicken", "McChicken", "ماك تشيكن", 170.0, 400.0, 14.0, 40.0, 21.0),
            Item("mcarabia", "McArabia chicken", "ماك عربية فراخ", 210.0, 495.0, 30.0, 55.0, 17.0),
            Item("cheese", "Cheeseburger", "تشيز برجر", 115.0, 300.0, 15.0, 32.0, 13.0),
            Item("fof", "Filet-O-Fish", "فيليه أو فيش", 140.0, 390.0, 16.0, 39.0, 19.0),
            Item("nuggets6", "Chicken McNuggets (6)", "ماك ناجتس ٦ قطع", 96.0, 250.0, 14.0, 15.0, 15.0, "serving"),
            Item("fries_m", "Fries (medium)", "بطاطس وسط", 117.0, 330.0, 4.0, 43.0, 16.0, "serving"),
            Item("fries_l", "Fries (large)", "بطاطس كبير", 150.0, 435.0, 5.0, 57.0, 21.0, "serving"),
            Item("mcflurry", "McFlurry Oreo", "ماك فلوري أوريو", 200.0, 340.0, 8.0, 55.0, 10.0, "serving"),
            Item("cola_m", "Cola (medium)", "كولا وسط", 500.0, 210.0, 0.0, 53.0, 0.0, "glass"),
        ),
        r("kfc", "KFC", "كنتاكي", "🍗",
            Item("breast", "Chicken breast piece", "قطعة صدر", 160.0, 390.0, 39.0, 11.0, 21.0, "piece"),
            Item("thigh", "Chicken thigh piece", "قطعة ورك", 120.0, 280.0, 19.0, 8.0, 19.0, "piece"),
            Item("drum", "Drumstick", "قطعة دبوس", 60.0, 135.0, 12.0, 4.0, 8.0, "piece"),
            Item("wing", "Wing", "جناح", 50.0, 130.0, 10.0, 4.0, 8.0, "piece"),
            Item("zinger", "Zinger sandwich", "ساندوتش زينجر", 200.0, 500.0, 26.0, 45.0, 24.0),
            Item("twister", "Twister", "تويستر", 230.0, 490.0, 22.0, 50.0, 22.0),
            Item("fries", "Fries (regular)", "بطاطس عادي", 100.0, 300.0, 3.0, 38.0, 15.0, "serving"),
            Item("coleslaw", "Coleslaw", "كول سلو", 100.0, 150.0, 1.0, 14.0, 10.0, "serving"),
        ),
        r("buffalo", "Buffalo Burger", "بافلو برجر", "🍔",
            Item("classic", "Classic burger (single)", "برجر كلاسيك سينجل", 250.0, 640.0, 32.0, 42.0, 38.0),
            Item("double", "Burger (double)", "برجر دبل", 360.0, 900.0, 52.0, 43.0, 58.0),
            Item("chicken", "Crispy chicken burger", "برجر فراخ كريسبي", 260.0, 620.0, 30.0, 55.0, 30.0),
            Item("fries", "Fries", "بطاطس", 150.0, 415.0, 4.0, 52.0, 21.0, "serving"),
        ),
        r("momen", "Mo'men", "مؤمن", "🥪",
            Item("pane", "Chicken pané sandwich", "ساندوتش بانيه", 230.0, 560.0, 28.0, 55.0, 25.0),
            Item("burger", "Beef burger sandwich", "ساندوتش برجر لحمة", 200.0, 510.0, 25.0, 40.0, 28.0),
            Item("shawerma", "Chicken shawerma sandwich", "ساندوتش شاورما فراخ", 200.0, 445.0, 25.0, 45.0, 18.0),
        ),
        r("pizzahut", "Pizza Hut", "بيتزا هت", "🍕",
            Item("marg", "Margherita slice (medium pan)", "شريحة مارجريتا (وسط)", 100.0, 235.0, 10.0, 26.0, 10.0, "slice"),
            Item("pep", "Pepperoni slice (medium pan)", "شريحة بيبروني (وسط)", 105.0, 270.0, 12.0, 26.0, 13.0, "slice"),
            Item("ranch", "Chicken ranch slice (medium pan)", "شريحة تشيكن رانش (وسط)", 105.0, 255.0, 13.0, 26.0, 11.0, "slice"),
        ),
        r("hardees", "Hardee's", "هارديز", "🍔",
            Item("famous_star", "Famous Star with cheese", "فيمس ستار بالجبنة", 254.0, 665.0, 27.0, 53.0, 38.0),
            Item("mushroom", "Mushroom & Swiss", "ماشروم سويس", 230.0, 595.0, 30.0, 42.0, 34.0),
            Item("chicken", "Chicken fillet sandwich", "ساندوتش فيليه فراخ", 230.0, 580.0, 28.0, 58.0, 26.0),
            Item("curly", "Curly fries (medium)", "بطاطس كيرلي وسط", 140.0, 415.0, 5.0, 49.0, 22.0, "serving"),
        ),
        r("bk", "Burger King", "برجر كينج", "🍔",
            Item("whopper", "Whopper", "وابر", 270.0, 665.0, 28.0, 49.0, 40.0),
            Item("whopper_jr", "Whopper Jr.", "وابر جونيور", 150.0, 325.0, 14.0, 27.0, 18.0),
            Item("royale", "Chicken Royale", "تشيكن رويال", 210.0, 600.0, 25.0, 53.0, 32.0),
            Item("fries", "Fries (medium)", "بطاطس وسط", 116.0, 345.0, 4.0, 44.0, 17.0, "serving"),
        ),
        r("dominos", "Domino's", "دومينوز", "🍕",
            Item("marg", "Margherita slice (medium)", "شريحة مارجريتا (وسط)", 95.0, 195.0, 8.0, 25.0, 7.0, "slice"),
            Item("pep", "Pepperoni slice (medium)", "شريحة بيبروني (وسط)", 100.0, 230.0, 10.0, 25.0, 10.0, "slice"),
            Item("bbq", "BBQ chicken slice (medium)", "شريحة فراخ باربكيو (وسط)", 105.0, 225.0, 11.0, 27.0, 8.0, "slice"),
        ),
        r("starbucks", "Starbucks", "ستاربكس", "☕",
            Item("latte", "Caffè latte (grande)", "لاتيه (جراندي)", 473.0, 190.0, 13.0, 19.0, 7.0, "glass"),
            Item("cappuccino", "Cappuccino (grande)", "كابتشينو (جراندي)", 473.0, 130.0, 9.0, 12.0, 5.0, "glass"),
            Item("mocha", "Caffè mocha with cream (grande)", "موكا بالكريمة (جراندي)", 473.0, 400.0, 14.0, 44.0, 19.0, "glass"),
            Item("caramel_frapp", "Caramel Frappuccino (grande)", "فرابتشينو كراميل (جراندي)", 473.0, 380.0, 5.0, 54.0, 16.0, "glass"),
            Item("choc_croissant", "Chocolate croissant", "كرواسون شوكولاتة", 85.0, 340.0, 6.0, 38.0, 18.0, "piece"),
        ),
        r("cinnabon", "Cinnabon", "سينابون", "🥐",
            Item("classic", "Classic roll", "رول كلاسيك", 250.0, 885.0, 13.0, 127.0, 36.0, "piece"),
            Item("minibon", "MiniBon", "ميني بون", 85.0, 345.0, 5.0, 50.0, 14.0, "piece"),
        ),
        r("dunkin", "Dunkin'", "دانكن", "🍩",
            Item("glazed", "Glazed donut", "دونات جليزد", 60.0, 245.0, 4.0, 33.0, 11.0, "piece"),
            Item("choc", "Chocolate frosted donut", "دونات شوكولاتة", 70.0, 275.0, 4.0, 35.0, 13.0, "piece"),
            Item("boston", "Boston Kreme donut", "دونات بوسطن كريم", 85.0, 300.0, 4.0, 40.0, 14.0, "piece"),
            Item("iced_latte", "Iced latte (medium)", "آيس لاتيه (وسط)", 470.0, 120.0, 7.0, 12.0, 5.0, "glass"),
        ),
        r("sweets", "Oriental sweets (El Abd & others)", "حلويات شرقي (العبد وغيره)", "🍰",
            Item("konafa", "Konafa with nuts", "كنافة بالمكسرات", 100.0, 430.0, 5.0, 50.0, 23.0, "piece"),
            Item("konafa_cream", "Konafa with cream", "كنافة بالقشطة", 150.0, 515.0, 8.0, 60.0, 27.0, "piece"),
            Item("basbousa", "Basbousa", "بسبوسة", 80.0, 300.0, 3.0, 45.0, 12.0, "piece"),
            Item("om_ali", "Om Ali", "أم علي", 250.0, 550.0, 12.0, 60.0, 29.0, "plate"),
            Item("roz", "Rice pudding", "رز بلبن", 200.0, 260.0, 7.0, 42.0, 7.0, "plate"),
            Item("petitfour", "Petit four", "بيتي فور", 15.0, 75.0, 1.0, 9.0, 4.0, "piece"),
            Item("ghoriba", "Ghoriba", "غريبة", 25.0, 130.0, 2.0, 14.0, 7.0, "piece"),
            Item("icecream", "Ice cream (1 scoop)", "آيس كريم (بولة)", 70.0, 140.0, 2.0, 17.0, 7.0, "serving"),
        ),
        r("crepe", "Crepe shop", "محل كريب", "🌯",
            Item("chicken", "Chicken crepe", "كريب فراخ", 300.0, 650.0, 30.0, 60.0, 32.0),
            Item("nutella", "Nutella crepe", "كريب نوتيلا", 200.0, 600.0, 9.0, 75.0, 29.0),
        ),
        r("koshary", "Koshary shop", "محل كشري", "🍝",
            Item("small", "Koshary (small)", "كشري صغير", 300.0, 450.0, 15.0, 81.0, 7.5, "plate"),
            Item("medium", "Koshary (medium)", "كشري وسط", 450.0, 675.0, 22.5, 121.0, 11.0, "plate"),
            Item("large", "Koshary (large)", "كشري كبير", 600.0, 900.0, 30.0, 162.0, 15.0, "plate"),
        ),
        r("foul", "Foul & ta'meya shop", "محل فول وطعمية", "🥙",
            Item("foul", "Foul sandwich", "ساندوتش فول", 150.0, 260.0, 9.0, 40.0, 7.0),
            Item("tameya", "Ta'meya sandwich", "ساندوتش طعمية", 150.0, 340.0, 9.0, 42.0, 15.0),
            Item("potato", "Fries sandwich", "ساندوتش بطاطس", 160.0, 375.0, 6.0, 52.0, 16.0),
            Item("eggs", "Egg sandwich", "ساندوتش بيض", 150.0, 330.0, 13.0, 36.0, 15.0),
            Item("liver", "Liver sandwich", "ساندوتش كبدة", 160.0, 340.0, 20.0, 38.0, 12.0),
        ),
        r("shawerma", "Shawerma shop", "محل شاورما", "🌯",
            Item("chicken", "Chicken shawerma (Syrian)", "شاورما فراخ سوري", 200.0, 440.0, 25.0, 45.0, 18.0),
            Item("beef", "Beef shawerma sandwich", "شاورما لحمة", 200.0, 460.0, 24.0, 42.0, 22.0),
            Item("plate", "Chicken shawerma plate", "طبق شاورما فراخ", 450.0, 835.0, 45.0, 85.0, 35.0, "plate"),
        ),
    )

    val items: List<Food> = all.flatMap { it.items }
}

/** Approximate retail prices in Cairo, EGP per kg of the food as eaten (cooked where it is cooked). */
object PriceDb {
    const val UPDATED = "2026-12"
    private val perKg: Map<String, Double> = mapOf(
        "baladi" to 30.0, "fino" to 60.0, "toast" to 80.0, "foul" to 30.0, "foul_plain" to 25.0, "tameya" to 60.0, "bessara" to 25.0,
        "shakshouka" to 70.0, "egg_boiled" to 70.0, "egg_fried" to 75.0, "omelette" to 75.0, "white_cheese" to 160.0, "roumi" to 400.0,
        "areesh" to 80.0, "halawa" to 200.0, "honey" to 300.0, "jam" to 120.0, "oats" to 120.0, "peanut_butter" to 350.0, "koshary" to 60.0,
        "molokhia" to 50.0, "fasolia" to 120.0, "lentil_soup" to 20.0, "chicken_soup" to 25.0, "kebda" to 300.0, "rice_egy" to 16.0,
        "rice_white" to 15.0, "pasta" to 14.0, "pasta_sauce" to 20.0, "potato_boiled" to 22.0, "sweet_potato" to 25.0, "chicken_breast" to 330.0,
        "chicken_quarter" to 110.0, "pane" to 330.0, "beef" to 600.0, "kofta" to 550.0, "fish_grilled" to 120.0, "fish_fried" to 130.0,
        "tuna" to 450.0, "termes" to 50.0, "milk" to 45.0, "yoghurt" to 90.0, "greek_yoghurt" to 200.0, "tahini_salad" to 120.0, "baba" to 60.0,
        "salad" to 15.0, "cucumber" to 15.0, "tomato" to 10.0, "banana" to 30.0, "apple" to 60.0, "orange" to 15.0, "dates" to 60.0,
        "guava" to 25.0, "mango" to 40.0, "watermelon" to 10.0, "grapes" to 40.0, "strawberry" to 40.0, "peanuts" to 150.0,
        "almonds" to 900.0, "walnuts" to 900.0, "oil" to 110.0, "butter" to 450.0, "sugar" to 34.0, "whole_bread" to 50.0, "salad_oil" to 25.0,
    )
    /** Unknown foods count as a mid-range 150 EGP/kg so the plan never looks cheaper than it is. */
    fun perKg(id: String): Double = perKg[id] ?: 150.0
    fun cost(id: String, grams: Double) = perKg(id) * grams / 1000.0
}
