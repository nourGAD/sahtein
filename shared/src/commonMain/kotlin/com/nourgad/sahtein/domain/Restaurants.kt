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
