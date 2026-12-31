package com.nourgad.sahtein.domain

import kotlinx.serialization.json.*
import kotlin.math.roundToInt

data class Ingredient(val foodId: String, val unit: String, val qty: Double) {
    val food: Food? get() = FoodDb.byId[foodId]
    val grams: Double get() = food?.gramsFor(unit, qty) ?: 0.0
}

/** A home recipe: ingredients for the whole pot, split into [servings] plates. */
data class Recipe(val id: String, val name: String, val servings: Int, val ingredients: List<Ingredient>) {
    val totalGrams get() = ingredients.sumOf { it.grams }
    private fun sum(pick: (Food) -> Double) = ingredients.sumOf { i -> (i.food?.let(pick) ?: 0.0) * i.grams / 100 }
    val totalKcal get() = sum { it.kcal }
    val totalP get() = sum { it.p }
    val totalC get() = sum { it.c }
    val totalF get() = sum { it.f }
    val perServingKcal get() = if (servings > 0) totalKcal / servings else 0.0

    /** As a searchable food: values per 100 g, unit "serving" = one plate. */
    fun toFood(): Food? {
        val g = totalGrams
        if (g <= 0 || servings <= 0) return null
        return Food(id, name, name, totalKcal / g * 100, totalP / g * 100, totalC / g * 100, totalF / g * 100,
            listOf("serving" to g / servings, "g" to 1.0), listOf("recipe", "وصفة"))
    }
}

object RecipeBook {
    fun encode(list: List<Recipe>): String = buildJsonArray {
        list.forEach { r ->
            add(buildJsonObject {
                put("id", r.id); put("name", r.name); put("servings", r.servings)
                put("items", buildJsonArray { r.ingredients.forEach { i -> add(buildJsonObject { put("f", i.foodId); put("u", i.unit); put("q", i.qty) }) } })
            })
        }
    }.toString()

    fun decode(text: String?): List<Recipe> = try {
        if (text.isNullOrBlank()) emptyList() else Json.parseToJsonElement(text).jsonArray.mapNotNull { e ->
            val o = e.jsonObject
            Recipe(
                o["id"]!!.jsonPrimitive.content, o["name"]!!.jsonPrimitive.content, o["servings"]!!.jsonPrimitive.int,
                o["items"]!!.jsonArray.map { it.jsonObject }.map { Ingredient(it["f"]!!.jsonPrimitive.content, it["u"]!!.jsonPrimitive.content, it["q"]!!.jsonPrimitive.double) },
            )
        }
    } catch (_: Exception) { emptyList() }

    fun newId(existing: List<Recipe>): String = "recipe_" + ((existing.mapNotNull { it.id.removePrefix("recipe_").toIntOrNull() }.maxOrNull() ?: 0) + 1)

    /** Makes the saved recipes searchable everywhere food is searched. */
    fun publish(list: List<Recipe>) { FoodDb.custom = list.mapNotNull { it.toFood() } }
}

// ---------------- weekly meal plan ----------------

data class MealPlanItem(val food: Food, val unit: String, val qty: Double) {
    val grams get() = food.gramsFor(unit, qty)
    val kcal get() = food.kcal * grams / 100
    val p get() = food.p * grams / 100
    val c get() = food.c * grams / 100
    val f get() = food.f * grams / 100
}
data class MealPlanMeal(val name: Tx, val items: List<MealPlanItem>) {
    val kcal get() = items.sumOf { it.kcal }
    /** Approximate cost in EGP. */
    val cost get() = items.sumOf { PriceDb.cost(it.food.id, it.grams) }
}
data class MealPlanDay(val meals: List<MealPlanMeal>) {
    val kcal get() = meals.sumOf { it.kcal }
    val cost get() = meals.sumOf { it.cost }
}

/**
 * Builds a simple 7-day Egyptian meal plan around the daily target: each meal comes from a set of
 * everyday templates and the portions are scaled to the meal's share of the calories.
 */
object MealPlanner {
    private val mealNames = listOf(Tx("Breakfast", "الفطار"), Tx("Lunch", "الغدا"), Tx("Snack", "سناك"), Tx("Dinner", "العشا"))
    private val shares = listOf(0.25, 0.40, 0.10, 0.25)

    private fun t(vararg items: Pair<String, Double>) = items.toList() // food id to grams (before scaling)

    private val normal = listOf(
        listOf( // breakfast
            t("foul" to 150.0, "baladi" to 100.0, "salad" to 100.0),
            t("egg_boiled" to 100.0, "white_cheese" to 50.0, "baladi" to 90.0, "cucumber" to 100.0),
            t("oats" to 50.0, "milk" to 200.0, "banana" to 120.0),
            t("tameya" to 90.0, "baladi" to 90.0, "tahini_salad" to 30.0, "tomato" to 100.0),
            t("greek_yoghurt" to 170.0, "granola" to 40.0, "strawberry" to 100.0),
            t("omelette" to 120.0, "whole_bread" to 60.0, "areesh" to 60.0),
            t("foul_egg" to 200.0, "baladi" to 90.0),
        ),
        listOf( // lunch
            t("chicken_breast" to 150.0, "rice_egy" to 150.0, "salad" to 150.0),
            t("fish_grilled" to 200.0, "rice_white" to 150.0, "tahini_salad" to 30.0),
            t("kofta" to 120.0, "potato_boiled" to 200.0, "salad" to 150.0),
            t("molokhia" to 250.0, "rice_egy" to 150.0, "chicken_breast" to 120.0),
            t("fasolia" to 250.0, "rice_egy" to 150.0),
            t("beef" to 120.0, "pasta_sauce" to 200.0, "salad" to 100.0),
            t("chicken_quarter" to 200.0, "brown_rice" to 150.0, "yoghurt_salad" to 100.0),
        ),
        listOf( // snack
            t("apple" to 180.0, "almonds" to 20.0), t("yoghurt" to 170.0, "dates" to 24.0), t("banana" to 120.0, "peanut_butter" to 16.0),
            t("termes" to 100.0), t("guava" to 150.0), t("orange" to 180.0, "walnuts" to 15.0), t("greek_yoghurt" to 170.0),
        ),
        listOf( // dinner
            t("tuna" to 120.0, "salad" to 150.0, "whole_bread" to 60.0),
            t("areesh" to 150.0, "cucumber" to 150.0, "baladi" to 60.0),
            t("lentil_soup" to 300.0, "baladi" to 60.0),
            t("egg_boiled" to 100.0, "salad" to 150.0, "whole_bread" to 60.0),
            t("greek_yoghurt" to 200.0, "oats" to 30.0, "honey" to 10.0),
            t("shakshouka" to 200.0, "baladi" to 60.0),
            t("chicken_breast" to 120.0, "salad_oil" to 150.0),
        ),
    )

    private val keto = listOf(
        listOf(
            t("omelette" to 150.0, "roumi" to 30.0, "avocado" to 70.0),
            t("egg_fried" to 138.0, "turkey_bacon" to 45.0, "cucumber" to 100.0),
            t("greek_yogurt_full" to 170.0, "walnuts" to 20.0, "chia_seeds" to 12.0),
            t("egg_omelette_cheese" to 150.0, "olives_green" to 30.0),
        ),
        listOf(
            t("chicken_thigh_skin" to 200.0, "salad_oil" to 150.0),
            t("salmon_grilled" to 150.0, "broccoli" to 150.0, "butter" to 10.0),
            t("ribeye_steak" to 200.0, "cauli_rice" to 150.0),
            t("kofta" to 160.0, "zoodles" to 150.0, "tahini_salad" to 30.0),
            t("chicken_shish" to 250.0, "salad_oil" to 150.0),
        ),
        listOf(t("macadamia" to 28.0), t("halloumi_grilled" to 60.0, "cucumber" to 100.0), t("pecans" to 28.0), t("cheddar_slice" to 40.0, "olives_green" to 30.0)),
        listOf(
            t("tuna" to 120.0, "avocado" to 70.0, "salad_oil" to 100.0),
            t("chicken_wings" to 210.0, "salad" to 150.0),
            t("shrimp_grilled" to 200.0, "spinach" to 150.0, "butter" to 10.0),
            t("fathead_pizza" to 160.0, "salad" to 100.0),
        ),
    )

    /** Cheap, filling Egyptian staples for budget plans (still with protein at every main meal). */
    private val budget = listOf(
        listOf(
            t("foul" to 200.0, "baladi" to 100.0, "salad" to 100.0),
            t("tameya" to 90.0, "baladi" to 100.0, "tomato" to 100.0),
            t("egg_boiled" to 100.0, "baladi" to 90.0, "cucumber" to 100.0),
            t("areesh" to 100.0, "baladi" to 90.0, "tomato" to 100.0),
            t("bessara" to 250.0, "baladi" to 90.0),
            t("foul_plain" to 150.0, "egg_boiled" to 50.0, "baladi" to 90.0),
            t("oats" to 50.0, "milk" to 200.0, "banana" to 120.0),
        ),
        listOf(
            t("koshary" to 350.0, "salad" to 150.0),
            t("chicken_quarter" to 150.0, "rice_egy" to 150.0, "salad" to 150.0),
            t("fish_grilled" to 200.0, "rice_white" to 150.0, "salad" to 150.0),
            t("lentil_soup" to 350.0, "egg_boiled" to 100.0, "baladi" to 90.0),
            t("molokhia" to 250.0, "rice_egy" to 150.0, "chicken_quarter" to 100.0),
            t("pasta_sauce" to 250.0, "egg_boiled" to 100.0, "salad" to 100.0),
            t("fasolia" to 250.0, "rice_egy" to 150.0),
        ),
        listOf(t("banana" to 120.0), t("orange" to 200.0), t("guava" to 150.0), t("yoghurt" to 170.0), t("termes" to 100.0), t("dates" to 24.0, "milk" to 150.0), t("tomato" to 150.0, "areesh" to 50.0)),
        listOf(
            t("areesh" to 150.0, "cucumber" to 150.0, "baladi" to 60.0),
            t("egg_boiled" to 100.0, "salad" to 150.0, "baladi" to 60.0),
            t("lentil_soup" to 300.0, "baladi" to 60.0),
            t("yoghurt" to 170.0, "banana" to 120.0),
            t("foul_plain" to 150.0, "salad" to 150.0, "baladi" to 60.0),
            t("potato_boiled" to 200.0, "egg_boiled" to 100.0, "salad" to 100.0),
            t("tuna" to 80.0, "salad" to 150.0, "baladi" to 60.0),
        ),
    )

    private fun meal(m: Int, template: List<Pair<String, Double>>, targetKcal: Int): MealPlanMeal {
        val items = template.mapNotNull { (id, g) -> FoodDb.byId[id]?.let { MealPlanItem(it, "g", g) } }
        val base = items.sumOf { it.kcal }.coerceAtLeast(1.0)
        val scale = (targetKcal * shares[m] / base).coerceIn(0.5, 2.0)
        return MealPlanMeal(mealNames[m], items.map { it.copy(qty = roundGrams(it.qty * scale)) })
    }

    /**
     * budgetEgp = the most to spend on food per day (null = no limit). With a budget the cheap pool is used and,
     * if a day still costs too much, its most expensive meals are swapped for the cheapest options.
     */
    fun week(targetKcal: Int, style: DietStyle, seed: Int, budgetEgp: Int? = null): List<MealPlanDay> {
        val pool = when { style == DietStyle.KETO -> keto; budgetEgp != null -> budget; else -> normal }
        return (0 until 7).map { day ->
            val chosen = mealNames.indices.map { m -> pool[m][(day + seed * 3 + m) % pool[m].size] }.toMutableList()
            var meals = chosen.mapIndexed { m, t -> meal(m, t, targetKcal) }
            if (budgetEgp != null) {
                repeat(8) {
                    if (MealPlanDay(meals).cost <= budgetEgp) return@repeat
                    // Swap the priciest meal for the cheapest option of that meal (after scaling).
                    val m = meals.indices.maxBy { meals[it].cost }
                    val cheapest = pool[m].minBy { meal(m, it, targetKcal).cost }
                    if (cheapest == chosen[m]) return@repeat
                    chosen[m] = cheapest; meals = chosen.mapIndexed { i, t -> meal(i, t, targetKcal) }
                }
            }
            MealPlanDay(meals)
        }
    }

    private fun roundGrams(g: Double) = if (g < 50) (g / 5).roundToInt() * 5.0 else (g / 10).roundToInt() * 10.0

    /** Everything to buy for the week, biggest first. */
    fun shopping(days: List<MealPlanDay>): List<Pair<Food, Double>> =
        days.flatMap { it.meals }.flatMap { it.items }.groupBy { it.food.id }
            .map { (_, list) -> list.first().food to list.sumOf { it.grams } }
            .sortedByDescending { it.second }
}
