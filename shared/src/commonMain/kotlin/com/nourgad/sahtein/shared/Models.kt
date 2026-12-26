package com.nourgad.sahtein.shared

import kotlin.math.max
import kotlin.math.roundToInt

/** Shared domain for Sahtein (phase 1 of Compose Multiplatform).
 *  Mirrors the Android app's Calc/FoodDb logic; Android still uses its own
 *  Room/Prefs stack until screens migrate one by one. */

enum class ActivityLevel(val factor: Double, val en: String, val ar: String) {
    SEDENTARY(1.2, "Sedentary", "قليل الحركة"),
    LIGHT(1.375, "Light (1-3 days/week)", "خفيف (١-٣ أيام)"),
    MODERATE(1.55, "Moderate (3-5 days/week)", "متوسط (٣-٥ أيام)"),
    ACTIVE(1.725, "Very active (6-7 days/week)", "نشيط جدًا (٦-٧ أيام)"),
}

data class Profile(
    val female: Boolean,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val goalKg: Double,
    val activity: ActivityLevel,
)

data class Plan(val bmr: Int, val tdee: Int, val targetKcal: Int, val proteinG: Int, val carbsG: Int, val fatG: Int)

/** Mifflin-St Jeor, same formula/floors as Android domain/Calc.kt. */
fun planFor(p: Profile): Plan {
    val bmr = 10 * p.weightKg + 6.25 * p.heightCm - 5 * p.age + if (p.female) -161 else 5
    val tdee = bmr * p.activity.factor
    val floor = max(bmr, if (p.female) 1200.0 else 1500.0)
    val wantsLoss = p.goalKg < p.weightKg - 0.1 && p.age >= 18
    val pace = if (wantsLoss) minOf(p.weightKg * 0.01, 0.9, 0.5) else 0.0
    val target = max(tdee - pace * 7700.0 / 7.0, floor)
    val protein = 1.8 * minOf(p.goalKg, p.weightKg).coerceAtLeast(40.0)
    val fat = target * 0.28 / 9.0
    val carbs = max(0.0, (target - protein * 4 - fat * 9) / 4.0)
    return Plan(bmr.roundToInt(), tdee.roundToInt(), target.roundToInt(), protein.roundToInt(), carbs.roundToInt(), fat.roundToInt())
}

/** Values per 100 g. unit/unitGrams = default household unit. Source: Android FoodDb. */
data class SharedFood(
    val id: String, val en: String, val ar: String,
    val kcal: Double, val protein: Double, val carbs: Double, val fat: Double,
    val unit: String, val unitGrams: Double,
) {
    fun kcalForUnits(qty: Double) = kcal * unitGrams * qty / 100.0
}

object FoodCatalog {
    val foods: List<SharedFood> = listOf(
    SharedFood("baladi", "Baladi bread", "عيش بلدي", 250.0, 9.0, 52.0, 1.5, "loaf", 100.0),
    SharedFood("fino", "Fino bread", "عيش فينو", 280.0, 9.0, 55.0, 3.0, "piece", 60.0),
    SharedFood("toast", "Toast bread", "عيش توست", 265.0, 9.0, 49.0, 3.2, "slice", 25.0),
    SharedFood("croissant", "Croissant", "كرواسون", 406.0, 8.0, 46.0, 21.0, "piece", 60.0),
    SharedFood("foul", "Foul medames (with oil)", "فول مدمس بالزيت", 150.0, 7.0, 17.0, 6.0, "plate", 250.0),
    SharedFood("foul_plain", "Foul medames (plain)", "فول سادة", 110.0, 7.6, 19.6, 0.5, "plate", 250.0),
    SharedFood("tameya", "Ta'meya (falafel)", "طعمية", 330.0, 13.0, 30.0, 18.0, "piece", 25.0),
    SharedFood("bessara", "Bessara", "بصارة", 110.0, 6.0, 15.0, 3.0, "bowl", 250.0),
    SharedFood("shakshouka", "Shakshouka", "شكشوكة", 110.0, 6.5, 5.0, 7.0, "plate", 250.0),
    SharedFood("egg_boiled", "Boiled egg", "بيض مسلوق", 155.0, 13.0, 1.1, 11.0, "piece", 50.0),
    SharedFood("egg_fried", "Fried egg", "بيض مقلي", 196.0, 13.6, 0.8, 15.0, "piece", 46.0),
    SharedFood("omelette", "Omelette", "أومليت", 154.0, 11.0, 1.0, 12.0, "piece", 60.0),
    SharedFood("white_cheese", "White cheese (Domiati)", "جبنة بيضا", 260.0, 14.0, 3.0, 21.0, "piece", 30.0),
    SharedFood("roumi", "Roumi cheese", "جبنة رومي", 390.0, 27.0, 2.0, 31.0, "slice", 20.0),
    SharedFood("areesh", "Cottage cheese (areesh)", "جبنة قريش", 98.0, 11.0, 3.4, 4.3, "tbsp", 20.0),
    SharedFood("halawa", "Halawa (tahini halva)", "حلاوة طحينية", 520.0, 12.0, 50.0, 31.0, "tbsp", 20.0),
    SharedFood("honey", "Honey", "عسل نحل", 304.0, 0.3, 82.0, 0.0, "tbsp", 21.0),
    SharedFood("jam", "Jam", "مربى", 250.0, 0.4, 65.0, 0.1, "tbsp", 20.0),
    SharedFood("oats", "Oats (dry)", "شوفان", 389.0, 17.0, 66.0, 7.0, "cup", 80.0),
    SharedFood("peanut_butter", "Peanut butter", "زبدة فول سوداني", 588.0, 25.0, 20.0, 50.0, "tbsp", 16.0),
    SharedFood("koshary", "Koshary", "كشري", 150.0, 5.0, 27.0, 2.5, "plate", 450.0),
    SharedFood("mahshi", "Mahshi (stuffed vegetables)", "محشي", 150.0, 3.0, 22.0, 5.5, "piece", 30.0),
    SharedFood("molokhia", "Molokhia", "ملوخية", 45.0, 2.5, 4.0, 2.2, "bowl", 250.0),
    SharedFood("fatta", "Fatta", "فتة", 230.0, 10.0, 24.0, 11.0, "plate", 350.0),
    SharedFood("bechamel", "Macarona bechamel", "مكرونة بشاميل", 210.0, 9.0, 20.0, 10.0, "piece", 200.0),
    SharedFood("hawawshi", "Hawawshi", "حواوشي", 260.0, 12.0, 22.0, 14.0, "piece", 250.0),
    SharedFood("feteer", "Feteer meshaltet", "فطير مشلتت", 400.0, 7.0, 40.0, 24.0, "slice", 80.0),
    SharedFood("mesaqaa", "Mesaqaa (moussaka)", "مسقعة", 120.0, 2.0, 8.0, 9.0, "plate", 250.0),
    SharedFood("bamia", "Okra with meat", "بامية باللحمة", 110.0, 7.0, 6.0, 6.5, "plate", 300.0),
    SharedFood("fasolia", "Green beans with meat", "فاصوليا خضرا", 90.0, 5.0, 7.0, 5.0, "plate", 300.0),
    SharedFood("lentil_soup", "Lentil soup", "شوربة عدس", 70.0, 4.5, 11.0, 1.2, "bowl", 300.0),
    SharedFood("chicken_soup", "Chicken soup", "شوربة فراخ", 35.0, 3.0, 2.0, 1.5, "bowl", 300.0),
    SharedFood("hamam", "Stuffed pigeon", "حمام محشي", 250.0, 15.0, 15.0, 15.0, "piece", 300.0),
    SharedFood("kebda", "Alexandrian liver", "كبدة اسكندراني", 175.0, 20.0, 5.0, 8.0, "sandwich", 80.0),
    SharedFood("shawerma", "Chicken shawerma sandwich", "شاورما فراخ", 210.0, 13.0, 18.0, 9.0, "sandwich", 250.0),
    SharedFood("rice_egy", "Egyptian rice with vermicelli", "رز بالشعرية", 170.0, 3.0, 30.0, 4.5, "plate", 250.0),
    SharedFood("rice_white", "Plain white rice", "رز أبيض سادة", 130.0, 2.7, 28.0, 0.3, "plate", 250.0),
    SharedFood("pasta", "Boiled pasta", "مكرونة مسلوقة", 158.0, 5.8, 31.0, 0.9, "plate", 250.0),
    SharedFood("pasta_sauce", "Pasta with red sauce", "مكرونة بالصلصة", 130.0, 4.0, 22.0, 3.0, "plate", 300.0),
    SharedFood("fries", "French fries", "بطاطس محمرة", 312.0, 3.4, 41.0, 15.0, "plate", 150.0),
    SharedFood("potato_boiled", "Boiled potato", "بطاطس مسلوقة", 87.0, 1.9, 20.0, 0.1, "piece", 150.0),
    SharedFood("sweet_potato", "Baked sweet potato", "بطاطا مشوية", 90.0, 2.0, 21.0, 0.2, "piece", 200.0),
    SharedFood("corn", "Grilled corn", "درة مشوي", 96.0, 3.4, 21.0, 1.5, "piece", 100.0),
    SharedFood("chicken_breast", "Grilled chicken breast", "صدور فراخ مشوية", 165.0, 31.0, 0.0, 3.6, "piece", 120.0),
    SharedFood("chicken_quarter", "Grilled chicken quarter", "ربع فرخة مشوي", 215.0, 27.0, 0.0, 12.0, "piece", 200.0),
    SharedFood("pane", "Chicken pané", "فراخ بانيه", 260.0, 22.0, 12.0, 14.0, "piece", 100.0),
    SharedFood("beef", "Cooked beef", "لحمة", 250.0, 26.0, 0.0, 15.0, "piece", 50.0),
    SharedFood("kofta", "Grilled kofta", "كفتة مشوية", 270.0, 18.0, 4.0, 20.0, "piece", 40.0),
    SharedFood("fish_grilled", "Grilled fish (tilapia)", "سمك مشوي", 128.0, 26.0, 0.0, 2.7, "piece", 200.0),
    SharedFood("fish_fried", "Fried fish", "سمك مقلي", 230.0, 20.0, 8.0, 13.0, "piece", 200.0),
    SharedFood("tuna", "Tuna in oil (drained)", "تونة", 200.0, 29.0, 0.0, 8.0, "can", 120.0),
    SharedFood("whey", "Whey protein", "بروتين واي", 400.0, 80.0, 8.0, 6.0, "scoop", 30.0),
    SharedFood("termes", "Lupini beans", "ترمس", 119.0, 15.6, 10.0, 2.9, "cup", 160.0),
    SharedFood("milk", "Full-fat milk", "لبن كامل الدسم", 61.0, 3.2, 4.8, 3.3, "glass", 250.0),
    SharedFood("yoghurt", "Plain yoghurt", "زبادي", 61.0, 3.5, 4.7, 3.3, "piece", 105.0),
    SharedFood("greek_yoghurt", "Greek yoghurt", "زبادي يوناني", 97.0, 9.0, 4.0, 5.0, "piece", 170.0),
    SharedFood("tahini_salad", "Tahini salad", "سلطة طحينة", 230.0, 6.0, 7.0, 20.0, "tbsp", 15.0),
    SharedFood("baba", "Baba ghanoug", "بابا غنوج", 120.0, 2.0, 8.0, 9.0, "tbsp", 20.0),
    SharedFood("salad", "Green salad (no oil)", "سلطة خضرا", 25.0, 1.0, 5.0, 0.2, "plate", 200.0),
    SharedFood("cucumber", "Cucumber", "خيار", 15.0, 0.7, 3.6, 0.1, "piece", 120.0),
    SharedFood("tomato", "Tomato", "طماطم", 18.0, 0.9, 3.9, 0.2, "piece", 120.0),
    SharedFood("banana", "Banana", "موز", 89.0, 1.1, 23.0, 0.3, "piece", 120.0),
    SharedFood("apple", "Apple", "تفاح", 52.0, 0.3, 14.0, 0.2, "piece", 180.0),
    SharedFood("orange", "Orange", "برتقال", 47.0, 0.9, 12.0, 0.1, "piece", 150.0),
    SharedFood("dates", "Dates", "بلح", 282.0, 2.5, 75.0, 0.4, "piece", 8.0),
    SharedFood("guava", "Guava", "جوافة", 68.0, 2.6, 14.0, 1.0, "piece", 100.0),
    SharedFood("mango", "Mango", "مانجا", 60.0, 0.8, 15.0, 0.4, "piece", 250.0),
    SharedFood("watermelon", "Watermelon", "بطيخ", 30.0, 0.6, 7.6, 0.2, "slice", 300.0),
    SharedFood("grapes", "Grapes", "عنب", 69.0, 0.7, 18.0, 0.2, "cup", 150.0),
    SharedFood("strawberry", "Strawberries", "فراولة", 32.0, 0.7, 7.7, 0.3, "cup", 150.0),
    SharedFood("peanuts", "Peanuts", "سوداني", 567.0, 26.0, 16.0, 49.0, "handful", 30.0),
    SharedFood("almonds", "Almonds", "لوز", 579.0, 21.0, 22.0, 50.0, "handful", 30.0),
    SharedFood("chocolate", "Chocolate bar", "شوكولاتة", 535.0, 7.6, 59.0, 30.0, "piece", 40.0),
    SharedFood("biscuits", "Biscuits", "بسكويت", 480.0, 6.0, 68.0, 20.0, "piece", 10.0),
    SharedFood("chipsy", "Potato chips (bag)", "شيبسي", 536.0, 7.0, 53.0, 34.0, "bag", 35.0),
    SharedFood("basbousa", "Basbousa", "بسبوسة", 360.0, 4.0, 55.0, 14.0, "piece", 70.0),
    SharedFood("konafa", "Konafa", "كنافة", 390.0, 5.0, 50.0, 19.0, "piece", 100.0),
    SharedFood("roz_laban", "Rice pudding", "رز بلبن", 130.0, 3.5, 22.0, 3.0, "cup", 200.0),
    SharedFood("om_ali", "Om Ali", "أم علي", 250.0, 6.0, 28.0, 13.0, "bowl", 200.0),
    SharedFood("pizza", "Pizza", "بيتزا", 266.0, 11.0, 33.0, 10.0, "slice", 110.0),
    SharedFood("burger", "Burger sandwich", "برجر", 250.0, 13.0, 24.0, 11.0, "sandwich", 220.0),
    SharedFood("tea", "Tea (no sugar)", "شاي من غير سكر", 1.0, 0.0, 0.3, 0.0, "cup", 200.0),
    SharedFood("coffee", "Turkish coffee (no sugar)", "قهوة سادة", 2.0, 0.1, 0.3, 0.0, "cup", 60.0),
    SharedFood("sugar", "Sugar", "سكر", 400.0, 0.0, 100.0, 0.0, "tsp", 5.0),
    SharedFood("soda", "Soft drink (can)", "مشروب غازي", 42.0, 0.0, 10.6, 0.0, "can", 330.0),
    SharedFood("orange_juice", "Fresh orange juice", "عصير برتقال", 45.0, 0.7, 10.4, 0.2, "glass", 250.0),
    SharedFood("cane_juice", "Sugarcane juice", "عصير قصب", 73.0, 0.2, 18.0, 0.0, "glass", 300.0),
    SharedFood("oil", "Oil / olive oil", "زيت", 884.0, 0.0, 0.0, 100.0, "tbsp", 13.5),
    SharedFood("butter", "Butter", "زبدة", 717.0, 0.9, 0.1, 81.0, "tbsp", 14.0),
    SharedFood("ghee", "Ghee", "سمنة", 900.0, 0.0, 0.0, 100.0, "tbsp", 13.0),
    )
    fun search(q: String): List<SharedFood> {
        val s = q.trim().lowercase()
        if (s.isEmpty()) return foods
        return foods.filter { it.en.lowercase().contains(s) || it.ar.contains(q.trim()) || it.id.contains(s) }
    }
}

data class Workout(val id: String, val en: String, val ar: String, val minutes: Int, val levelEn: String, val levelAr: String, val exercisesEn: List<String>, val exercisesAr: List<String>)

object WorkoutCatalog {
    val workouts = listOf(
        Workout("full-body", "Full body starter", "جسم كامل للمبتدئين", 35, "Beginner", "مبتدئ",
            listOf("Bodyweight squats 3x12", "Push-ups 3x10", "Glute bridge 3x15", "Plank 3x30s"),
            listOf("سكوات بوزن الجسم ٣×١٢", "ضغط ٣×١٠", "جسر جلوتس ٣×١٥", "بلانك ٣×٣٠ ثانية")),
        Workout("upper", "Upper body push", "علوي: دفع", 40, "Intermediate", "متوسط",
            listOf("Push-ups 4x12", "Pike push-ups 3x8", "Chair dips 3x12", "Plank shoulder taps 3x20"),
            listOf("ضغط ٤×١٢", "ضغط بايك ٣×٨", "متوازي كرسي ٣×١٢", "لمس كتف في البلانك ٣×٢٠")),
        Workout("legs", "Legs and glutes", "رجلين وجلوتس", 40, "Intermediate", "متوسط",
            listOf("Squats 4x15", "Reverse lunges 3x10 each", "Glute bridge 4x15", "Calf raises 3x20"),
            listOf("سكوات ٤×١٥", "لانجز خلفي ٣×١٠ لكل رجل", "جسر جلوتس ٤×١٥", "رفع سمانة ٣×٢٠")),
        Workout("core", "Core finisher", "بطن ووسط", 15, "All levels", "كل المستويات",
            listOf("Dead bug 3x10", "Plank 3x40s", "Russian twists 3x20", "Leg raises 3x12"),
            listOf("ديد بج ٣×١٠", "بلانك ٣×٤٠ ثانية", "روسيان تويست ٣×٢٠", "رفع رجلين ٣×١٢")),
    )
    fun recommended(p: Profile?): Workout = if (p == null || p.activity == ActivityLevel.SEDENTARY) workouts[0] else workouts[1]
}

/** Simple local persistence. iOS: NSUserDefaults. Android shared stub for now:
 *  the Android app keeps using Room/Prefs until its screens migrate. */
expect class LocalStore() {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}

/** Phase-2 platform services (not implemented yet, do not claim they work):
 *  HealthKit/Health Connect, StoreKit/Play Billing, barcode, voice, widgets. */
interface PlatformServices {
    val healthAvailable: Boolean get() = false
    val billingAvailable: Boolean get() = false
}
