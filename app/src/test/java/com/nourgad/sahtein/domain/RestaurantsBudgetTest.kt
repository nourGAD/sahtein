package com.nourgad.sahtein.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RestaurantsBudgetTest {
    @Test fun restaurantItemsAreConsistent() {
        val ids = Restaurants.items.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        Restaurants.items.forEach { f ->
            val fromMacros = f.p * 4 + f.c * 4 + f.f * 9
            assertTrue("${f.id}: ${f.kcal} vs $fromMacros", abs(fromMacros - f.kcal) <= f.kcal * 0.1 + 5)
            assertTrue(FoodDb.find(f.id) != null)
        }
        assertTrue(FoodDb.search("ماكدونالدز").any { it.id == "r_mcd_bigmac" })
    }

    @Test fun budgetPlanStaysNearBudget() {
        val week = MealPlanner.week(1800, DietStyle.BALANCED, 0, 150)
        week.forEach { d -> assertTrue("day costs ${d.cost}", d.cost <= 150 * 1.05) }
        val free = MealPlanner.week(1800, DietStyle.BALANCED, 0)
        assertTrue(free.sumOf { it.cost } > week.sumOf { it.cost })
    }
}
