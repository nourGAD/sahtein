package com.nourgad.sahtein.domain

import kotlin.math.abs

data class IdeaItem(val foodId: String, val qty: Double, val unit: String)

data class MealIdea(val name: Tx, val emoji: String, val items: List<IdeaItem>) {
    private fun nutr(sel: (Food) -> Double) = items.sumOf { i ->
        val f = FoodDb.byId[i.foodId] ?: return@sumOf 0.0
        sel(f) * f.gramsFor(i.unit, i.qty) / 100.0
    }
    val kcal: Double get() = nutr { it.kcal }
    val protein: Double get() = nutr { it.p }
}

/** Ready meal ideas built from the food database, used to suggest the next meal. */
object MealIdeas {
    private fun i(id: String, q: Double, u: String) = IdeaItem(id, q, u)
    private fun m(en: String, ar: String, emoji: String, vararg items: IdeaItem) = MealIdea(Tx(en, ar), emoji, items.toList())

    val all = listOf(
        m("Eggs, cottage cheese and a loaf", "بيض وجبنة قريش ورغيف", "🍳", i("egg_boiled", 2.0, "piece"), i("areesh", 3.0, "tbsp"), i("baladi", 1.0, "loaf"), i("cucumber", 1.0, "piece")),
        m("Foul sandwich and a boiled egg", "ساندوتش فول وبيضة", "🥙", i("baladi", 1.0, "loaf"), i("foul_plain", 1.0, "cup"), i("egg_boiled", 1.0, "piece"), i("tomato", 1.0, "piece")),
        m("Oats with milk and banana", "شوفان باللبن وموزة", "🥣", i("oats", 0.5, "cup"), i("skim_milk", 1.0, "glass"), i("banana", 1.0, "piece")),
        m("Greek yoghurt with fruit", "زبادي يوناني بالفاكهة", "🍓", i("greek_yoghurt", 1.0, "piece"), i("strawberry", 1.0, "cup"), i("honey", 1.0, "tsp")),
        m("Omelette with toast", "أومليت وتوست", "🍳", i("omelette", 2.0, "piece"), i("toast", 2.0, "slice"), i("salad", 0.5, "plate")),
        m("Grilled chicken, rice and salad", "فراخ مشوية ورز وسلطة", "🍗", i("chicken_breast", 1.5, "piece"), i("rice_white", 1.0, "cup"), i("salad", 1.0, "plate")),
        m("Grilled fish with rice", "سمك مشوي ورز", "🐟", i("fish_grilled", 1.0, "piece"), i("rice_white", 1.0, "cup"), i("salad", 1.0, "plate")),
        m("Kofta with salad and a loaf", "كفتة وسلطة ورغيف", "🥩", i("kofta", 4.0, "piece"), i("salad", 1.0, "plate"), i("baladi", 1.0, "loaf"), i("tahini_salad", 2.0, "tbsp")),
        m("Lentil soup and a loaf", "شوربة عدس ورغيف", "🥣", i("lentil_soup", 1.0, "bowl"), i("baladi", 0.5, "loaf"), i("salad", 1.0, "plate")),
        m("Molokhia, chicken and rice", "ملوخية وفراخ ورز", "🍲", i("molokhia", 1.0, "bowl"), i("chicken_breast", 1.0, "piece"), i("rice_egy", 0.5, "plate")),
        m("Tuna salad", "سلطة تونة", "🥗", i("tuna", 1.0, "can"), i("salad", 1.0, "plate"), i("whole_bread", 1.0, "slice")),
        m("Shish tawook plate", "طبق شيش طاووق", "🍢", i("shish_tawook", 1.0, "plate"), i("salad", 1.0, "plate"), i("shami", 1.0, "loaf")),
        m("Green beans with meat and rice", "فاصوليا خضرا ورز", "🍲", i("fasolia", 1.0, "plate"), i("rice_egy", 0.5, "plate")),
        m("Shrimp with brown rice", "جمبري ورز بني", "🦐", i("shrimp_grilled", 1.0, "plate"), i("brown_rice", 1.0, "cup"), i("salad", 1.0, "plate")),
        m("Light koshary", "كشري خفيف", "🍝", i("koshary", 1.0, "bowl"), i("salad", 1.0, "plate")),
        m("Cottage cheese and cucumber", "جبنة قريش وخيار", "🥒", i("areesh", 4.0, "tbsp"), i("cucumber", 2.0, "piece"), i("rusk", 2.0, "piece")),
        m("Yoghurt and an apple", "زبادي وتفاحة", "🍎", i("yoghurt", 1.0, "piece"), i("apple", 1.0, "piece")),
        m("Protein shake and a banana", "بروتين شيك وموزة", "🥤", i("whey", 1.0, "scoop"), i("skim_milk", 1.0, "glass"), i("banana", 1.0, "piece")),
        m("Lupini beans snack", "ترمس", "🫘", i("termes", 1.0, "cup")),
        m("Dates and milk", "بلح ولبن", "🌴", i("dates", 3.0, "piece"), i("skim_milk", 1.0, "glass")),
        m("Handful of almonds and an orange", "حفنة لوز وبرتقانة", "🍊", i("almonds", 0.7, "handful"), i("orange", 1.0, "piece")),
    )

    /**
     * Ideas that fit a calorie budget (between 60% and 110% of it), best protein-per-calorie first.
     * If the protein left is high, protein-rich ideas are ranked higher.
     */
    fun suggest(kcalBudget: Double, proteinLeft: Double, count: Int = 3): List<MealIdea> {
        if (kcalBudget < 80) return emptyList()
        val fits = all.filter { it.kcal in kcalBudget * 0.6..kcalBudget * 1.1 }
        val pool = fits.ifEmpty { all.filter { it.kcal <= kcalBudget * 1.1 } }
        return pool.sortedWith(
            compareByDescending<MealIdea> { if (proteinLeft > 20) it.protein / it.kcal.coerceAtLeast(1.0) else 0.0 }
                .thenBy { abs(it.kcal - kcalBudget * 0.85) }
        ).take(count)
    }
}
