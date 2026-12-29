package com.nourgad.sahtein.domain

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Activity(val factor: Double, val label: Tx) {
    SEDENTARY(1.2, Tx("Sedentary (desk job, little exercise)", "قليل الحركة (مكتب ومفيش رياضة)")),
    LIGHT(1.375, Tx("Light (exercise 1–3 days/week)", "خفيف (رياضة ١-٣ أيام في الأسبوع)")),
    MODERATE(1.55, Tx("Moderate (exercise 3–5 days/week)", "متوسط (رياضة ٣-٥ أيام في الأسبوع)")),
    ACTIVE(1.725, Tx("Very active (6–7 days/week)", "نشيط جداً (٦-٧ أيام في الأسبوع)")),
    ATHLETE(1.9, Tx("Athlete / physical job", "رياضي أو شغل مجهود")),
}

data class Plan(
    val bmr: Int,
    val tdee: Int,
    val targetKcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val floorKcal: Int,
    val paceKgWeek: Double,
    val paceCapped: Boolean,
    val maintenance: Boolean,
    val under18: Boolean,
    val goalDate: LocalDate?,
)

object Calc {
    const val KCAL_PER_KG = 7700.0

    fun age(birthYear: Int, today: LocalDate = Platform.today()) = today.year - birthYear

    /** Mifflin-St Jeor. */
    fun bmr(female: Boolean, kg: Double, cm: Double, age: Int): Double =
        10 * kg + 6.25 * cm - 5 * age + if (female) -161 else 5

    fun plan(
        female: Boolean,
        birthYear: Int,
        heightCm: Double,
        weightKg: Double,
        goalKg: Double,
        activity: Activity,
        paceKgWeek: Double,
        today: LocalDate = Platform.today(),
        style: DietStyle = DietStyle.BALANCED,
    ): Plan {
        val age = age(birthYear, today)
        val bmr = bmr(female, weightKg, heightCm, age)
        val tdee = bmr * activity.factor
        val floor = max(bmr, if (female) 1200.0 else 1500.0)
        val under18 = age < 18
        val wantsLoss = goalKg < weightKg - 0.1 && !under18
        val maxPace = min(weightKg * 0.01, 0.9).coerceAtLeast(0.0)
        val pace = if (wantsLoss) (paceKgWeek.takeIf { it.isFinite() }?.coerceIn(0.0, maxPace) ?: 0.0) else 0.0
        val capped = wantsLoss && paceKgWeek > maxPace
        var target = tdee - pace * KCAL_PER_KG / 7.0
        target = max(target, floor)
        // Real pace after the floor is applied
        val realPace = max(0.0, (tdee - target) * 7.0 / KCAL_PER_KG)
        val weeks = if (realPace > 0.01) (weightKg - goalKg) / realPace else null
        val goalDate = weeks?.let { today.plus(DatePeriod(days = (it * 7).roundToInt())) }

        val (protein, carbs, fat) = DietStyle.macros(if (under18) DietStyle.BALANCED else style, target, min(goalKg, weightKg))
        return Plan(
            bmr = bmr.roundToInt(),
            tdee = tdee.roundToInt(),
            targetKcal = ceil(target).toInt(),
            proteinG = protein.roundToInt(),
            carbsG = carbs.roundToInt(),
            fatG = fat.roundToInt(),
            floorKcal = ceil(floor).toInt(),
            paceKgWeek = realPace,
            paceCapped = capped,
            maintenance = !wantsLoss,
            under18 = under18,
            goalDate = goalDate,
        )
    }

    /** kcal = MET × 3.5 × kg ÷ 200 × minutes */
    fun workoutKcal(met: Double, kg: Double, minutes: Double) = met * 3.5 * kg / 200.0 * minutes
}

enum class VerdictKind { ON_TRACK, OVER, UNDER, EMPTY }

data class MealVerdict(
    val kind: VerdictKind,
    val budget: Int,
    val eaten: Int,
    val lowProtein: Boolean,
    /** For OVER: the item to cut and by how many units. */
    val cutItemName: String? = null,
    val cutUnits: Double = 0.0,
    val cutUnit: String? = null,
    val cutSaves: Int = 0,
)

data class SlotInfo(val id: Long, val pct: Int, val order: Int)
data class ItemInfo(val slotId: Long, val name: String, val qty: Double, val unit: String, val kcal: Double, val protein: Double)

object Verdicts {
    /**
     * Budget for a meal = what's left of the day (after other meals already logged),
     * shared among this meal and the later meals that are still empty, by their percentages.
     */
    fun budgetFor(slot: SlotInfo, slots: List<SlotInfo>, items: List<ItemInfo>, dayTarget: Int): Double {
        val eatenElsewhere = items.filter { it.slotId != slot.id }.sumOf { it.kcal }
        val loggedSlots = items.map { it.slotId }.toSet()
        val sharing = slots.filter { it.id == slot.id || (it.order > slot.order && it.id !in loggedSlots) }
        val pctSum = sharing.sumOf { it.pct }.coerceAtLeast(1)
        val left = max(0.0, dayTarget - eatenElsewhere)
        // Never let a single meal budget fall below 40% of its plain share, so verdicts stay sane.
        val plain = dayTarget * slot.pct / 100.0
        return max(left * slot.pct / pctSum, plain * 0.4)
    }

    fun verdict(slot: SlotInfo, slots: List<SlotInfo>, items: List<ItemInfo>, dayTarget: Int, proteinTarget: Int): MealVerdict {
        val mine = items.filter { it.slotId == slot.id }
        val budget = budgetFor(slot, slots, items, dayTarget)
        val eaten = mine.sumOf { it.kcal }
        if (mine.isEmpty()) return MealVerdict(VerdictKind.EMPTY, budget.roundToInt(), 0, false)
        val protein = mine.sumOf { it.protein }
        val lowProtein = protein < 0.7 * proteinTarget * slot.pct / 100.0
        val kind = when {
            eaten > budget * 1.10 -> VerdictKind.OVER
            eaten < budget * 0.80 -> VerdictKind.UNDER
            else -> VerdictKind.ON_TRACK
        }
        if (kind != VerdictKind.OVER) return MealVerdict(kind, budget.roundToInt(), eaten.roundToInt(), lowProtein)
        // Suggest cutting the biggest item by whole (or half) units.
        val overBy = eaten - budget
        val big = mine.maxBy { it.kcal }
        val perUnit = if (big.qty > 0) big.kcal / big.qty else big.kcal
        val step = if (big.unit == "g") 10.0 else if (big.qty <= 1.0) 0.5 else 1.0
        if (perUnit <= 0.0 || !perUnit.isFinite()) return MealVerdict(kind, budget.roundToInt(), eaten.roundToInt(), lowProtein)
        val units = min(big.qty, ceil(overBy / perUnit / step) * step)
        return MealVerdict(
            kind, budget.roundToInt(), eaten.roundToInt(), lowProtein,
            cutItemName = big.name, cutUnits = units, cutUnit = big.unit, cutSaves = (units * perUnit).roundToInt(),
        )
    }

    /** Whole-day status: within ±10% of target and not below the floor. */
    fun dayOnTarget(eaten: Double, target: Int, floor: Int): Boolean =
        eaten >= floor && eaten in target * 0.9..target * 1.1
}

/** How the day's calories are split between protein, carbs and fat. */
enum class DietStyle(val label: Tx, val note: Tx) {
    BALANCED(Tx("Balanced", "متوازن"), Tx("Protein 1.8 g/kg, fat 28%, the rest carbs.", "بروتين ١.٨ جم لكل كيلو، دهون ٢٨٪، والباقي كارب.")),
    HIGH_PROTEIN(Tx("High protein", "بروتين عالي"), Tx("For muscle building: protein 2.2 g/kg, fat 25%.", "لبناء العضل: بروتين ٢.٢ جم لكل كيلو، دهون ٢٥٪.")),
    LOW_CARB(Tx("Low carb", "كارب قليل"), Tx("Carbs 25% of calories, protein 1.8 g/kg, the rest fat.", "الكارب ٢٥٪ من السعرات، بروتين ١.٨ جم لكل كيلو، والباقي دهون.")),
    KETO(Tx("Keto", "كيتو"), Tx("Carbs under 25 g a day, moderate protein, most calories from fat.", "كارب أقل من ٢٥ جم في اليوم، بروتين معتدل، ومعظم السعرات من الدهون."));

    companion object {
        /** Grams of protein, carbs and fat for [kcal], with protein based on [refKg]. */
        fun macros(style: DietStyle, kcal: Double, refKg: Double): Triple<Double, Double, Double> {
            val kg = refKg.coerceAtLeast(40.0)
            return when (style) {
                BALANCED -> { val p = 1.8 * kg; val f = kcal * 0.28 / 9; Triple(p, max(0.0, (kcal - p * 4 - f * 9) / 4), f) }
                HIGH_PROTEIN -> { val p = 2.2 * kg; val f = kcal * 0.25 / 9; Triple(p, max(0.0, (kcal - p * 4 - f * 9) / 4), f) }
                LOW_CARB -> { val p = 1.8 * kg; val c = kcal * 0.25 / 4; Triple(p, c, max(0.0, (kcal - p * 4 - c * 4) / 9)) }
                KETO -> { val p = 1.6 * kg; val c = 25.0; Triple(p, c, max(0.0, (kcal - p * 4 - c * 4) / 9)) }
            }
        }

        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

object KetoGuide {
    val eat = listOf(
        Tx("Eggs, meat, chicken, fish, liver", "بيض، لحمة، فراخ، سمك، كبدة"),
        Tx("Cheese (roumi, cheddar, halloumi, mesh), full-fat labneh and yogurt", "جبن (رومي، شيدر، حلوم، مش)، لبنة وزبادي كامل الدسم"),
        Tx("Leafy greens, cucumber, zucchini, cauliflower, broccoli, peppers", "خضار ورقي، خيار، كوسة، قرنبيط، بروكلي، فلفل"),
        Tx("Olive oil, butter, ghee, avocado, olives", "زيت زيتون، زبدة، سمنة، أفوكادو، زيتون"),
        Tx("Nuts and seeds in small handfuls (walnuts, almonds, pumpkin seeds)", "مكسرات وبذور بكميات صغيرة (عين جمل، لوز، لب أبيض)"),
    )
    val avoid = listOf(
        Tx("Bread, rice, pasta, koshary, feteer and oats", "العيش، الرز، المكرونة، الكشري، الفطير، الشوفان"),
        Tx("Sugar, juices, soft drinks, sweets and Ramadan desserts", "السكر، العصاير، الحاجة الساقعة، الحلويات وحلويات رمضان"),
        Tx("Potatoes, sweet potatoes, beans, foul and lentils (high carb)", "البطاطس، البطاطا، الفاصوليا، الفول والعدس (كارب عالي)"),
        Tx("Most fruit (a few berries are OK)", "معظم الفاكهة (شوية فراولة أو توت ممكن)"),
    )
    val tips = listOf(
        Tx("The first 3–7 days can bring headache and tiredness (\"keto flu\"). Drink plenty of water and get enough salt, potassium and magnesium.",
            "أول ٣–٧ أيام ممكن يجيلك صداع وتعب (\"إنفلونزا الكيتو\"). اشرب ماية كتير وخد كفايتك من الملح والبوتاسيوم والمغنيسيوم."),
        Tx("Count net carbs: carbs minus fibre. Keep them under about 25 g a day.", "احسب الكارب الصافي: الكارب ناقص الألياف. خليه أقل من حوالي ٢٥ جم في اليوم."),
        Tx("Calories still count: keto works best when you stay within your daily target.", "السعرات لسه مهمة: الكيتو بيشتغل أحسن لما تفضل في حدود هدفك اليومي."),
    )
    val warning = Tx(
        "Keto isn't for everyone. Ask your doctor first if you have diabetes, kidney, liver or heart problems, take medicine, are pregnant or breastfeeding. Not for people under 18.",
        "الكيتو مش مناسب للكل. اسأل دكتورك الأول لو عندك سكر أو مشاكل في الكلى أو الكبد أو القلب، أو بتاخد أدوية، أو حامل أو مرضعة. ومش للي تحت ١٨ سنة.",
    )
}
