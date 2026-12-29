package com.nourgad.sahtein.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionTest {
    @Test fun repRanges() {
        assertEquals(10..12, Progression.repRange("10–12"))
        assertEquals(8..8, Progression.repRange("8"))
        assertNull(Progression.repRange("30 sec"))
    }

    @Test fun addWeightWhenAllSetsHitTheTop() {
        val s = Progression.suggest(listOf(SetEntry(12, 40.0), SetEntry(12, 40.0), SetEntry(12, 40.0)), 8..12, perHand = false)!!
        assertEquals(42.5, s.weightKg, 1e-9)
        assertEquals(8, s.repsTarget)
    }

    @Test fun lightDumbbellsGoUpByOneKg() {
        val s = Progression.suggest(listOf(SetEntry(15, 10.0), SetEntry(15, 10.0)), 12..15, perHand = true)!!
        assertEquals(11.0, s.weightKg, 1e-9)
    }

    @Test fun addRepsOtherwise() {
        val s = Progression.suggest(listOf(SetEntry(9, 40.0), SetEntry(8, 40.0)), 8..12, perHand = false)!!
        assertEquals(40.0, s.weightKg, 1e-9)
        assertEquals(9, s.repsTarget)
    }

    @Test fun compareCountsBothHandsForDumbbells() {
        val c = Progression.compare(listOf(SetEntry(10, 20.0)), listOf(SetEntry(10, 18.0)), perHand = true)
        assertEquals(400.0, c.volumeNow, 1e-9)
        assertEquals(11, c.volumeDiffPct)
        assertEquals(2.0, c.topDiff, 1e-9)
    }

    @Test fun dietStylesAddUpToTarget() {
        for (s in DietStyle.entries) {
            val (p, c, f) = DietStyle.macros(s, 2000.0, 70.0)
            assertEquals(s.name, 2000.0, p * 4 + c * 4 + f * 9, 1.0)
        }
        assertEquals(25.0, DietStyle.macros(DietStyle.KETO, 2000.0, 70.0).second, 1e-9)
    }

    @Test fun ketoFoodsAreTagged() {
        assertTrue(FoodDb.byId.getValue("salmon_grilled").ketoFriendly())
        assertTrue(!FoodDb.byId.getValue("kharoub").ketoFriendly())
        assertEquals(FoodDb.all.size, FoodDb.all.map { it.id }.toSet().size)
    }
}
