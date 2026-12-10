package com.nourgad.sahtein.domain

import org.junit.Assert.*
import org.junit.Test

class RegionalFoodTest {
    @Test fun catalogIdsRemainUniqueAndRegionalEstimatesAreClearlyLabeled() {
        assertEquals(FoodDb.all.size, FoodDb.all.map { it.id }.distinct().size)
        assertTrue(FoodDbRegional.items.size >= 20)
        assertTrue(FoodDbRegional.items.all { it.en.contains("(est.)") && it.ar.contains("تقديري") })
    }
    @Test fun arabicAndEnglishSearchFindRegionalFood() {
        assertTrue(FoodDb.search("تبولة").any { it.id == "levant_tabbouleh" })
        assertTrue(FoodDb.search("machbous").any { it.id == "gulf_machboos" })
        assertNotNull(FoodDb.byId["koshary"])
    }
}
