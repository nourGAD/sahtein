package com.nourgad.sahtein.shared

import platform.Foundation.NSCalendar
import platform.Foundation.NSDate
import platform.Foundation.dateByAddingTimeInterval
import platform.Foundation.timeIntervalSinceDate
import platform.HealthKit.*
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual object HealthData {
    private val store by lazy { HKHealthStore() }
    private val stepType get() = HKQuantityType.quantityTypeForIdentifier(HKQuantityTypeIdentifierStepCount)
    private val sleepType get() = HKCategoryType.categoryTypeForIdentifier(HKCategoryTypeIdentifierSleepAnalysis)

    actual val available: Boolean get() = HKHealthStore.isHealthDataAvailable()

    actual fun read(onResult: (steps: Int?, sleepMinutes: Int?) -> Unit) {
        val steps = stepType; val sleep = sleepType
        if (!available || steps == null || sleep == null) return onResult(null, null)
        store.requestAuthorizationToShareTypes(null, setOf(steps, sleep)) { _, _ ->
            readSteps(steps) { st -> readSleep(sleep) { sl -> dispatch_async(dispatch_get_main_queue()) { onResult(st, sl) } } }
        }
    }

    private fun readSteps(type: HKQuantityType, done: (Int?) -> Unit) {
        val now = NSDate()
        val start = NSCalendar.currentCalendar.startOfDayForDate(now)
        val predicate = HKQuery.predicateForSamplesWithStartDate(start, now, HKQueryOptionStrictStartDate)
        val q = HKStatisticsQuery(type, predicate, HKStatisticsOptionCumulativeSum) { _, stats, _ ->
            done(stats?.sumQuantity()?.doubleValueForUnit(HKUnit.countUnit())?.toInt())
        }
        store.executeQuery(q)
    }

    private fun readSleep(type: HKCategoryType, done: (Int?) -> Unit) {
        val now = NSDate()
        val predicate = HKQuery.predicateForSamplesWithStartDate(now.dateByAddingTimeInterval(-86_400.0), now, 0u)
        val q = HKSampleQuery(type, predicate, 0u, null) { _, samples, _ ->
            // 0 = in bed, 2 = awake; everything else counts as asleep.
            val minutes = samples.orEmpty().mapNotNull { it as? HKCategorySample }
                .filter { it.value != 0L && it.value != 2L }
                .sumOf { it.endDate.timeIntervalSinceDate(it.startDate) } / 60.0
            done(if (samples.isNullOrEmpty()) null else minutes.toInt())
        }
        store.executeQuery(q)
    }
}
