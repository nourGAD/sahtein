package com.nourgad.sahtein.domain

import kotlinx.datetime.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CalcTest {
    private val today = LocalDate(2026, 12, 10)

    @Test fun targetNeverFallsBelowFloor() {
        for (female in listOf(true, false)) {
            val plan = Calc.plan(female, 1960, 120.0, 30.0, 30.0,
                Activity.SEDENTARY, 0.0, today)
            assertTrue(plan.targetKcal >= plan.floorKcal)
            assertTrue(plan.targetKcal >= if (female) 1200 else 1500)
        }
    }

    @Test fun conservativeWeeklyPaceEvenWithImportedExtremeValue() {
        val plan = Calc.plan(false, 1990, 190.0, 180.0, 150.0,
            Activity.ACTIVE, 5.0, today)
        assertTrue(plan.paceCapped)
        assertTrue(plan.paceKgWeek <= 0.9 + 1e-9)
    }

    @Test fun minorsDoNotReceiveWeightLossPlans() {
        val plan = Calc.plan(true, 2012, 160.0, 70.0, 55.0,
            Activity.LIGHT, 0.75, today)
        assertTrue(plan.under18)
        assertEquals(0.0, plan.paceKgWeek, 0.0)
        assertNull(plan.goalDate)
    }

    @Test fun belowFloorDoesNotCountAsOnTarget() {
        assertFalse(Verdicts.dayOnTarget(1199.0, 1200, 1200))
    }

    @Test fun excessiveTrendDoesNotProduceGoalDate() {
        val day = today.toEpochDays().toLong()
        val points = listOf(WeighIn(day - 14, 100.0), WeighIn(day - 7, 97.0), WeighIn(day, 94.0))
        assertNull(Goal.forecast(100.0, 94.0, 80.0, points, day, 0.5).eta)
    }

    @Test fun futureWeighInsDoNotAffectTrend() {
        val day = today.toEpochDays().toLong()
        val points = listOf(WeighIn(day - 14, 100.0), WeighIn(day - 7, 99.5), WeighIn(day, 99.0))
        assertEquals(Goal.slopePerDay(points, day)!!, Goal.slopePerDay(points + WeighIn(day + 7, 60.0), day)!!, 1e-9)
    }
}
