package com.nourgad.sahtein.domain

import java.util.Locale

/**
 * Tiny bilingual text holder. Arabic has a masculine and a feminine form,
 * because Egyptian Arabic addresses men and women differently (كلت / كلتي).
 */
data class Tx(val en: String, val arM: String, val arF: String = arM)

data class LangCtx(val arabic: Boolean, val female: Boolean) {
    fun t(tx: Tx): String = when {
        !arabic -> tx.en
        female -> tx.arF
        else -> tx.arM
    }

    fun pick(en: String, ar: String): String = if (arabic) ar else en

    companion object {
        fun deviceIsArabic(): Boolean = Locale.getDefault().language == "ar"
    }
}

/** All user-facing UI strings. */
object S {
    // General
    val appName = Tx("Sahtein", "صحتين")
    val today = Tx("Today", "النهارده")
    val history = Tx("History", "السجل")
    val log = Tx("Log", "سجّل", "سجّلي")
    val workouts = Tx("Workouts", "التمارين")
    val progress = Tx("Progress", "التقدم")
    val settings = Tx("Settings", "الإعدادات")
    val save = Tx("Save", "حفظ")
    val cancel = Tx("Cancel", "إلغاء")
    val add = Tx("Add", "ضيف", "ضيفي")
    val delete = Tx("Delete", "امسح", "امسحي")
    val next = Tx("Next", "التالي")
    val back = Tx("Back", "رجوع")
    val done = Tx("Done", "تم")
    val kcal = Tx("kcal", "سعر")
    val g = Tx("g", "جم")
    val kg = Tx("kg", "كجم")
    val cm = Tx("cm", "سم")
    val protein = Tx("Protein", "بروتين")
    val carbs = Tx("Carbs", "كارب")
    val fat = Tx("Fat", "دهون")
    val remaining = Tx("left", "فاضل")
    val over = Tx("over", "زيادة")
    val share = Tx("Share", "شارك", "شاركي")

    // Greetings
    val hello = Tx("Hi! Let's stay on plan today.", "أهلاً! يلا نلتزم النهارده.", "أهلاً! يلا نلتزم النهارده.")
    val streakDays = Tx("day streak", "يوم ورا بعض")

    // Onboarding
    val welcome = Tx("Welcome to Sahtein", "أهلاً بيك في صحتين", "أهلاً بيكي في صحتين")
    val welcomeSub = Tx(
        "We'll set your daily calories and remind you at every meal.",
        "هنحسب سعراتك اليومية ونفكرك في كل وجبة.",
    )
    val sex = Tx("Sex", "النوع")
    val male = Tx("Male", "ذكر")
    val female = Tx("Female", "أنثى")
    val sexNote = Tx(
        "Used for the calorie formula and how the app talks to you. You can change it any time in Settings.",
        "بيستخدم في معادلة السعرات وطريقة كلام الأبلكيشن معاك. تقدر تغيره في أي وقت من الإعدادات.",
        "بيستخدم في معادلة السعرات وطريقة كلام الأبلكيشن معاكي. تقدري تغيريه في أي وقت من الإعدادات.",
    )
    val birthYear = Tx("Birth year", "سنة الميلاد")
    val height = Tx("Height (cm)", "الطول (سم)")
    val currentWeight = Tx("Current weight (kg)", "الوزن الحالي (كجم)")
    val goalWeight = Tx("Goal weight (kg)", "الوزن المستهدف (كجم)")
    val activity = Tx("Activity level", "مستوى النشاط")
    val pace = Tx("Weekly pace", "معدل النزول في الأسبوع")
    val meals = Tx("Your meals", "وجباتك")
    val mealsSub = Tx("Set the time of each meal. We'll remind you then.", "حدد ميعاد كل وجبة وهنفكرك فيه.", "حددي ميعاد كل وجبة وهنفكرك فيه.")
    val addSnack = Tx("Add a snack", "ضيف سناك", "ضيفي سناك")
    val yourPlan = Tx("Your plan", "خطتك")
    val imIn = Tx("I'm in!", "أنا معاكم!", "أنا معاكم!")
    val dailyTarget = Tx("Daily target", "هدفك اليومي")
    val goalDate = Tx("Expected goal date", "التاريخ المتوقع للوصول للهدف")
    val maintenance = Tx("Maintenance", "تثبيت الوزن")
    val under18 = Tx(
        "Under 18: we only track maintenance calories. Please talk to a doctor before dieting.",
        "أقل من ١٨ سنة: هنتابع سعرات التثبيت بس. اتكلم مع دكتور قبل أي دايت.",
        "أقل من ١٨ سنة: هنتابع سعرات التثبيت بس. اتكلمي مع دكتور قبل أي دايت.",
    )
    val floorNote = Tx(
        "Your target never goes below a safe minimum.",
        "هدفك عمره ما هينزل تحت الحد الآمن.",
    )
    val paceCapped = Tx(
        "We lowered your pace to 1% of your body weight per week to keep it safe.",
        "قللنا المعدل لـ ١٪ من وزنك في الأسبوع عشان يبقى آمن.",
    )

    // Meals
    val breakfast = Tx("Breakfast", "فطار")
    val lunch = Tx("Lunch", "غدا")
    val dinner = Tx("Dinner", "عشا")
    val snack = Tx("Snack", "سناك")
    val budget = Tx("Budget", "المسموح")
    val notLogged = Tx("Not logged yet", "لسه ماسجلتش", "لسه ماسجلتيش")

    // Verdicts
    val onTrack = Tx("On track ✅", "تمام كده ✅")
    val overBudget = Tx("Over budget ⚠️", "زيادة ⚠️")
    val underBudget = Tx("Under budget 🔻", "أقل من المطلوب 🔻")
    val lowProtein = Tx("Low on protein 💪", "البروتين قليل 💪")
    val underTip = Tx(
        "Add some protein (eggs, foul, chicken, yoghurt) or carry the rest to your next meal.",
        "ضيف شوية بروتين (بيض، فول، فراخ، زبادي) أو خلي الباقي للوجبة الجاية.",
        "ضيفي شوية بروتين (بيض، فول، فراخ، زبادي) أو خلي الباقي للوجبة الجاية.",
    )
    val proteinTip = Tx(
        "Try adding an egg, a cup of yoghurt, or some chicken.",
        "جرب تضيف بيضة أو علبة زبادي أو حتة فراخ.",
        "جربي تضيفي بيضة أو علبة زبادي أو حتة فراخ.",
    )

    // Logging
    val search = Tx("Search", "بحث")
    val voice = Tx("Voice / text", "صوت / كتابة")
    val recent = Tx("Recent", "الأخيرة")
    val custom = Tx("Custom", "يدوي")
    val searchHint = Tx("Search food (Arabic or English)", "دور على أكلة (عربي أو إنجليزي)", "دوري على أكلة (عربي أو إنجليزي)")
    val speak = Tx("Tap and say what you ate", "دوس وقول كلت إيه", "دوسي وقولي كلتي إيه")
    val typeMeal = Tx("…or type it, e.g. 2 loaves foul and an egg", "…أو اكتبها، مثلاً رغيفين فول وبيضة", "…أو اكتبيها، مثلاً رغيفين فول وبيضة")
    val parse = Tx("Calculate", "احسب", "احسبي")
    val notUnderstood = Tx("Couldn't match:", "مافهمتش:")
    val searchThem = Tx("Search for them in the Search tab.", "دور عليهم في تبويب البحث.", "دوري عليهم في تبويب البحث.")
    val addAll = Tx("Add all", "ضيف الكل", "ضيفي الكل")
    val copyYesterday = Tx("Same as yesterday", "زي امبارح")
    val foodName = Tx("Food name", "اسم الأكلة")
    val quantity = Tx("Quantity", "الكمية")
    val unit = Tx("Unit", "الوحدة")
    val noResults = Tx("No results. Try another name or use Custom.", "مفيش نتايج. جرب اسم تاني أو استخدم يدوي.", "مفيش نتايج. جربي اسم تاني أو استخدمي يدوي.")
    val thisMeal = Tx("This meal", "الوجبة دي")
    val voiceUnavailable = Tx("Voice input isn't available on this phone. Type instead.", "الإدخال بالصوت مش متاح على الموبايل ده. اكتب بدله.", "الإدخال بالصوت مش متاح على الموبايل ده. اكتبي بدله.")

    // Summary
    val closeDay = Tx("Close day & summary", "اقفل اليوم وشوف الملخص", "اقفلي اليوم وشوفي الملخص")
    val dailySummary = Tx("Daily summary", "ملخص اليوم")
    val weeklyReport = Tx("Weekly report", "تقرير الأسبوع")
    val total = Tx("Total", "الإجمالي")
    val target = Tx("Target", "الهدف")
    val avgPerDay = Tx("Average / day", "المتوسط في اليوم")
    val daysOnTarget = Tx("Days on target", "أيام في الهدف")
    val avgProtein = Tx("Average protein", "متوسط البروتين")
    val weightChange = Tx("Weight change", "تغير الوزن")
    val bestDay = Tx("Best day", "أحسن يوم")
    val topFoods = Tx("Most eaten", "أكتر أكل")
    val adherence = Tx("Adherence", "الالتزام")
    val vsLastWeek = Tx("vs last week", "مقارنة بالأسبوع اللي فات")
    val workoutsDone = Tx("Workouts", "تمارين")
    val noData = Tx("No data yet", "لسه مفيش بيانات")
    val tomorrowReset = Tx("Tomorrow is a reset 💚", "بكره بداية جديدة 💚")
    val greatDay = Tx("Great day! Keep going 🔥", "يوم عظيم! كمل كده 🔥", "يوم عظيم! كملي كده 🔥")

    // Workouts
    val gym = Tx("Gym", "الجيم")
    val home = Tx("Home", "البيت")
    val recommended = Tx("Recommended for you", "مقترح ليك", "مقترح ليكي")
    val plans = Tx("Workout plans", "خطط التمرين")
    val muscles = Tx("Train by muscle", "تمرين لكل عضلة")
    val watchYoutube = Tx("Watch on YouTube", "اتفرج على يوتيوب", "اتفرجي على يوتيوب")
    val steps = Tx("How to do it", "طريقة الأداء")
    val mistakes = Tx("Avoid", "تجنب", "تجنبي")
    val setsReps = Tx("Sets × reps", "مجموعات × عدات")
    val rest = Tx("Rest", "راحة")
    val equipment = Tx("Equipment", "الأدوات")
    val level = Tx("Level", "المستوى")
    val startWorkout = Tx("Start workout", "ابدأ التمرين", "ابدئي التمرين")
    val logThis = Tx("Log this exercise", "سجل التمرين ده", "سجلي التمرين ده")
    val finish = Tx("Finish workout", "خلص التمرين", "خلصي التمرين")
    val reps = Tx("reps", "عدة")
    val addSet = Tx("Add set", "ضيف مجموعة", "ضيفي مجموعة")
    val restTimer = Tx("Rest timer", "مؤقت الراحة")
    val previous = Tx("Last time", "المرة اللي فاتت")
    val workoutSaved = Tx("Workout saved", "التمرين اتسجل")
    val burned = Tx("burned", "اتحرق")

    // Progress
    val logWeight = Tx("Log today's weight", "سجل وزن النهارده", "سجلي وزن النهارده")
    val levelLbl = Tx("Level", "المستوى")
    val badges = Tx("Badges", "الشارات")
    val streaks = Tx("Streaks", "السلاسل")
    val loggingStreak = Tx("Logging streak", "أيام التسجيل")
    val targetStreak = Tx("On-target streak", "أيام في الهدف")
    val weight = Tx("Weight", "الوزن")

    // Settings
    val profile = Tx("Profile", "البيانات")
    val mealsAndReminders = Tx("Meals & reminders", "الوجبات والتنبيهات")
    val summaryTime = Tx("Daily summary time", "ميعاد ملخص اليوم")
    val addBack = Tx("Add workout calories to food budget", "ضيف سعرات التمرين لميزانية الأكل", "ضيفي سعرات التمرين لميزانية الأكل")
    val off = Tx("Off", "لأ")
    val half = Tx("50%", "٥٠٪")
    val exactAlarm = Tx("Allow exact reminders", "اسمح بالتنبيهات في ميعادها بالظبط", "اسمحي بالتنبيهات في ميعادها بالظبط")
    val exactAlarmSub = Tx("Without this, reminders may arrive a few minutes late.", "من غير ده التنبيه ممكن يتأخر كام دقيقة.")
    val reminder = Tx("Reminder", "تنبيه")
    val share100 = Tx("Shares must add up to 100%", "النسب لازم مجموعها يبقى ١٠٠٪")
    val disclaimer = Tx(
        "Sahtein gives estimates and is not medical advice.",
        "صحتين بيدي تقديرات ومش بديل عن استشارة الدكتور.",
    )

    // AI
    val ai = Tx("AI ✨", "ذكي ✨")
    val snap = Tx("Snap", "صوّر", "صوّري")
    val sayIt = Tx("Say it", "قول", "قولي")
    val find = Tx("Search", "دوّر", "دوّري")
    val takePhoto = Tx("Take a photo", "صوّر الطبق", "صوّري الطبق")
    val fromGallery = Tx("From gallery", "من الصور")
    val describeMeal = Tx("…or describe your meal", "…أو اوصف وجبتك", "…أو اوصفي وجبتك")
    val photoNote = Tx("Note for the AI (optional), e.g. fried in ghee", "ملاحظة (اختياري)، مثلاً متقلي في سمنة")
    val analyse = Tx("Analyse with AI", "حلّل بالذكاء الاصطناعي", "حلّلي بالذكاء الاصطناعي")
    val aiLeft = Tx("AI left today", "الذكاء الاصطناعي المتاح النهارده")
    val looking = Tx("Looking at your plate…", "بنبص على طبقك…")
    val thinking = Tx("Calculating calories…", "بنحسب السعرات…")
    val quickQuestions = Tx("A few quick questions so the numbers are accurate", "كام سؤال سريع عشان الأرقام تبقى مظبوطة")
    val continueTx = Tx("Continue", "كمّل", "كمّلي")
    val skip = Tx("Skip", "تخطّى", "تخطّي")
    val aiResult = Tx("Here's what I found", "ده اللي لقيته")
    val range = Tx("Likely between", "غالباً ما بين")
    val editHint = Tx("Tap − / + to fix any portion", "دوس − / + لو الكمية مش مظبوطة", "دوسي − / + لو الكمية مش مظبوطة")
    val restingTitle = Tx("The AI is resting 😴", "الذكاء الاصطناعي بيرتاح 😴")
    val restingBody = Tx(
        "Today's AI limit is used up. Come back tomorrow. You can still log normally with search or voice.",
        "رصيد الذكاء الاصطناعي النهارده خلص. عدي علينا بكره، وتقدر تكمل تسجيل عادي بالبحث أو الصوت.",
        "رصيد الذكاء الاصطناعي النهارده خلص. عدي علينا بكره، وتقدري تكملي تسجيل عادي بالبحث أو الصوت.",
    )
    val logNormally = Tx("Log normally", "سجّل عادي", "سجّلي عادي")
    val aiBusy = Tx("The AI is busy, try again in a moment.", "الذكاء الاصطناعي مشغول، جرب كمان شوية.", "الذكاء الاصطناعي مشغول، جربي كمان شوية.")
    val aiOffline = Tx("Couldn't reach the AI. Check your internet or log normally.", "مش قادرين نوصل للذكاء الاصطناعي. اتأكد من النت أو سجّل عادي.", "مش قادرين نوصل للذكاء الاصطناعي. اتأكدي من النت أو سجّلي عادي.")
    val aiNoFood = Tx("I couldn't find food in that. Try another photo or describe it.", "ملقيتش أكل. جرب صورة تانية أو اوصفها.", "ملقيتش أكل. جربي صورة تانية أو اوصفيها.")
    val tryAgain = Tx("Try again", "جرب تاني", "جربي تاني")
    val scanBarcode = Tx("Scan barcode", "امسح الباركود", "امسحي الباركود")
    val notFoundBarcode = Tx("Product not found. Add it with Custom.", "المنتج مش موجود. ضيفه من يدوي.", "المنتج مش موجود. ضيفيه من يدوي.")
    val per100 = Tx("per 100 g", "لكل ١٠٠ جم")
    val newRecord = Tx("+XP", "+نقاط")

    // v0.3: water, supplements, tips, measurements, recipes, extras
    val waterTime = Tx("Time for a glass of water 💧", "وقت كوباية ماية 💧")
    val tipOfDay = Tx("Tip of the day", "معلومة النهارده")
    val measureTime = Tx("Time to measure 📏", "وقت القياسات 📏")
    val measureBody = Tx("Log your waist and measurements to see progress the scale misses.", "سجّل وسطك وقياساتك عشان تشوف تقدّم الميزان مش بيبيّنه.", "سجّلي وسطك وقياساتك عشان تشوفي تقدّم الميزان مش بيبيّنه.")
    val suppTime = Tx("Time to take it", "وقت تاخده", "وقت تاخديه")
    val taken = Tx("Taken ✓", "خدته ✓", "خدتيه ✓")
    val water = Tx("Water", "الماية")
    val waterGoal = Tx("Daily water goal", "هدف الماية اليومي")
    val otherAmount = Tx("Other amount", "كمية تانية")
    val ml = Tx("ml", "مل")
    val cupSize = Tx("Glass size", "حجم الكوباية")
    val wakeTime = Tx("Wake-up time", "ميعاد الصحيان")
    val sleepTime = Tx("Bedtime", "ميعاد النوم")
    val autoTarget = Tx("Automatic (35 ml × your weight)", "تلقائي (٣٥ مل × وزنك)")
    val customTarget = Tx("My own goal (ml)", "هدف بنفسي (مل)")
    val reminderTimes = Tx("Reminder times", "مواعيد التذكير")
    val supplements = Tx("Supplements", "المكملات")
    val addSupplement = Tx("Add supplement", "ضيف مكمل", "ضيفي مكمل")
    val creatine = Tx("Creatine", "كرياتين")
    val proteinShake = Tx("Protein shake", "بروتين شيك")
    val otherSupp = Tx("Other", "تاني")
    val dose = Tx("Dose (e.g. 5 g)", "الجرعة (مثلاً ٥ جم)")
    val time = Tx("Time", "الميعاد")
    val logCalories = Tx("Add its calories to my food log when taken", "ضيف سعراته لأكلي لما آخده", "ضيفي سعراته لأكلي لما آخده")
    val recipes = Tx("My recipes", "وصفاتي")
    val newRecipe = Tx("New recipe", "وصفة جديدة")
    val recipeName = Tx("Recipe name", "اسم الوصفة")
    val servings = Tx("Servings", "عدد الحصص")
    val ingredients = Tx("Ingredients", "المكونات")
    val perServing = Tx("per serving", "للحصة")
    val addIngredient = Tx("Add ingredient", "ضيف مكوّن", "ضيفي مكوّن")
    val noRecipes = Tx("Save a home recipe once (e.g. a pot of koshary) and log it by servings.", "سجّل وصفة البيت مرة واحدة (زي حلة كشري) وبعدين سجّلها بالحصة.", "سجّلي وصفة البيت مرة واحدة (زي حلة كشري) وبعدين سجّليها بالحصة.")
    val measurements = Tx("Measurements", "القياسات")
    val waist = Tx("Waist", "الوسط")
    val chest = Tx("Chest", "الصدر")
    val arm = Tx("Arm", "الدراع")
    val hip = Tx("Hips", "الأرداف")
    val thigh = Tx("Thigh", "الفخذ")
    val progressPhoto = Tx("Progress photo", "صورة التقدّم")
    val photoPrivate = Tx("Photos stay only on your phone.", "الصور بتفضل على موبايلك بس.")
    val addMeasurement = Tx("Save today's measurements", "احفظ قياسات النهارده", "احفظي قياسات النهارده")
    val nextMealIdeas = Tx("Ideas for your next meal", "أفكار للوجبة الجاية")
    val challengesTitle = Tx("This week's challenges", "تحديات الأسبوع")
    val extras = Tx("Extras", "إضافات")
    val turnOn = Tx("Turn on", "شغّله", "شغّليه")
    val notNow = Tx("Not now", "مش دلوقتي")
    val suggestWater = Tx("Track water with smart reminders spread over your day?", "تتابع الماية بتذكيرات متوزعة على يومك؟", "تتابعي الماية بتذكيرات متوزعة على يومك؟")
    val suggestSupp = Tx("Taking creatine or protein? Get reminded and track it.", "بتاخد كرياتين أو بروتين؟ خلي التطبيق يفكرك ويتابع.", "بتاخدي كرياتين أو بروتين؟ خلي التطبيق يفكرك ويتابع.")
    val suggestMeasure = Tx("Track your waist and progress photos every week?", "تتابع وسطك وصور التقدّم كل أسبوع؟", "تتابعي وسطك وصور التقدّم كل أسبوع؟")
    val suggestRamadan = Tx("Fasting? Ramadan mode switches your meals to iftar and suhoor.", "صايم؟ وضع رمضان بيحوّل وجباتك لفطار وسحور.", "صايمة؟ وضع رمضان بيحوّل وجباتك لفطار وسحور.")
    val suggestTips = Tx("Get one short diet or gym tip every day?", "توصلك معلومة قصيرة عن الدايت أو الجيم كل يوم؟")
    val suggestChallenges = Tx("Join weekly challenges for extra XP?", "تدخل تحديات الأسبوع وتاخد نقاط زيادة؟", "تدخلي تحديات الأسبوع وتاخدي نقاط زيادة؟")
    val ramadan = Tx("Ramadan mode", "وضع رمضان")
    val iftar = Tx("Iftar", "فطار")
    val suhoor = Tx("Suhoor", "سحور")
    val lateSnack = Tx("Late snack", "سناك بالليل")
    val iftarTime = Tx("Iftar time (Maghrib)", "ميعاد الفطار (المغرب)")
    val suhoorTime = Tx("Suhoor time", "ميعاد السحور")
    val ramadanNote = Tx("Water reminders move to the hours between iftar and suhoor. Update the iftar time every few days.", "تذكيرات الماية بتبقى بين الفطار والسحور. حدّث ميعاد الفطار كل كام يوم.", "تذكيرات الماية بتبقى بين الفطار والسحور. حدّثي ميعاد الفطار كل كام يوم.")
    val remindBefore = Tx("Remind me before", "فكّرني قبلها", "فكّريني قبلها")
    val atTime = Tx("On time", "في الميعاد")
    val minutesShort = Tx("min", "د")
    val backup = Tx("Backup", "النسخ الاحتياطي")
    val exportData = Tx("Save backup file", "احفظ نسخة احتياطية", "احفظي نسخة احتياطية")
    val importData = Tx("Restore from file", "استرجع من ملف", "استرجعي من ملف")
    val backupHint = Tx("Save the file to Google Drive or send it to yourself. Use it to move your data to a new phone.", "احفظ الملف على Google Drive أو ابعته لنفسك، واستخدمه لنقل بياناتك لموبايل جديد.", "احفظي الملف على Google Drive أو ابعتيه لنفسك، واستخدميه لنقل بياناتك لموبايل جديد.")
    val backupDone = Tx("Backup saved ✅", "النسخة اتحفظت ✅")
    val restoreDone = Tx("Data restored ✅", "البيانات رجعت ✅")
    val restoreFail = Tx("This isn't a Sahtein backup file.", "الملف ده مش نسخة احتياطية من صحتين.")
    val restoreWarn = Tx("This replaces all data on this phone with the backup. Continue?", "ده هيستبدل كل البيانات اللي على الموبايل بالنسخة دي. نكمّل؟")
    val monthlyReport = Tx("Monthly report (PDF)", "تقرير الشهر (PDF)")
    val reportSaved = Tx("Report saved ✅", "التقرير اتحفظ ✅")
    val otherItems = Tx("Other", "أخرى")
    val bodyMap = Tx("Tap a muscle", "دوس على العضلة", "دوسي على العضلة")
    val front = Tx("Front", "قدّام")
    val backSide = Tx("Back", "ورا")
    val everyFriday = Tx("Reminder every Friday", "تذكير كل جمعة")
    val dailyTipTime = Tx("Daily tip time", "ميعاد المعلومة اليومية")
    val logIt = Tx("Log it", "سجّلها", "سجّليها")

    // Notifications
    val mealTime = Tx(" time! What are you having?", "! هتاكل إيه؟", "! هتاكلي إيه؟")
    val followUp = Tx("You haven't logged", "لسه ماسجلتش", "لسه ماسجلتيش")
    val snooze = Tx("Snooze 15 min", "أجّل ١٥ دقيقة", "أجّلي ١٥ دقيقة")
    val skipped = Tx("Skipped", "مكلتش", "مكلتيش")

    // ---------- v0.4 ----------
    val arabicVideos = Tx("Arabic explanations", "شروحات بالعربي")
    val more = Tx("More", "المزيد")
    val you = Tx("you", "إنت", "إنتي")
    val code = Tx("Code", "الكود")
    val create = Tx("Create", "اعمل", "اعملي")
    val join = Tx("Join", "انضم", "انضمي")
    val leave = Tx("Leave", "اخرج", "اخرجي")
    val invite = Tx("Invite", "ادعي صحابك", "ادعي صحابك")
    val leaveConfirm = Tx("Leave this challenge group?", "تخرج من مجموعة التحدي دي؟", "تخرجي من مجموعة التحدي دي؟")

    // Goal
    val goalTitle = Tx("Your goal", "هدفك")
    val goalLeft = Tx("Left to go", "فاضل")
    val goalTrend = Tx("Your trend", "معدلك")
    val goalEta = Tx("Expected at this pace", "هتوصل بالمعدل ده")
    val goalEtaPlan = Tx("Expected with your plan", "هتوصل لو مشيت على الخطة", "هتوصلي لو مشيتي على الخطة")
    val goalNeedWeights = Tx("Log your weight once a week to see your real trend.",
        "سجّل وزنك مرة في الأسبوع عشان تشوف معدلك الحقيقي.", "سجّلي وزنك مرة في الأسبوع عشان تشوفي معدلك الحقيقي.")
    val goalReached = Tx("Goal reached! 🏆 Set a new goal or keep your weight steady.",
        "وصلت لهدفك! 🏆 حط هدف جديد أو حافظ على وزنك.", "وصلتي لهدفك! 🏆 حطي هدف جديد أو حافظي على وزنك.")
    val plateauTitle = Tx("Your weight hasn't moved for 2 weeks (plateau). It's normal, try:",
        "وزنك ثابت من أسبوعين (ثبات). ده طبيعي، جرّب:", "وزنك ثابت من أسبوعين (ثبات). ده طبيعي، جرّبي:")
    val wrongWayTitle = Tx("Your weight is going the other way lately. Try:",
        "وزنك ماشي عكس هدفك الفترة دي. جرّب:", "وزنك ماشي عكس هدفك الفترة دي. جرّبي:")

    // Motivation
    val motivation = Tx("Morning motivation", "رسالة تحفيز الصبح")
    val motivationTime = Tx("Motivation time", "ميعاد رسالة التحفيز")
    val suggestMotivation = Tx("Want a short motivating message and one small step every morning?",
        "تحب توصلك رسالة تحفيز وخطوة صغيرة كل يوم الصبح؟", "تحبي توصلك رسالة تحفيز وخطوة صغيرة كل يوم الصبح؟")

    // Fasting
    val fasting = Tx("Intermittent fasting", "الصيام المتقطع")
    val suggestFasting = Tx("Doing intermittent fasting (like 16:8)? Turn on the fasting timer and reminders.",
        "بتعمل صيام متقطع (زي ١٦:٨)؟ شغّل تايمر الصيام والتنبيهات.", "بتعملي صيام متقطع (زي ١٦:٨)؟ شغّلي تايمر الصيام والتنبيهات.")
    val fastStart = Tx("Start fast", "ابدأ الصيام", "ابدئي الصيام")
    val fastEnd = Tx("End fast", "افطر", "افطري")
    val fastStartedEarlier = Tx("I started earlier…", "بدأت بدري…", "بدأت بدري…")
    val fastNotStarted = Tx("Not fasting now. Start when you finish your last meal.",
        "مش صايم دلوقتي. ابدأ أول ما تخلص آخر وجبة.", "مش صايمة دلوقتي. ابدئي أول ما تخلصي آخر وجبة.")
    val fastLeft = Tx("Left:", "فاضل:")
    val fastGoalReached = Tx("Goal reached! 🎉 You can break your fast.", "وصلت للهدف! 🎉 تقدر تفطر.", "وصلتي للهدف! 🎉 تقدري تفطري.")
    val fastPlan = Tx("Fasting plan", "نظام الصيام")
    val fastReminder = Tx("Remind me to start at", "فكّرني أبدأ الساعة", "فكّريني أبدأ الساعة")
    val fastRemindersOn = Tx("Fasting reminders", "تنبيهات الصيام")
    val fastHistory = Tx("Recent fasts", "آخر مرات صيام")
    val fastDoneTitle = Tx("Fast complete! 🎉", "خلصت صيامك! 🎉", "خلصتي صيامك! 🎉")
    val fastDoneBody = Tx("You reached your fasting goal. Break it with protein and vegetables.",
        "وصلت لهدف الصيام. افطر على بروتين وخضار.", "وصلتي لهدف الصيام. افطري على بروتين وخضار.")
    val fastStartTitle = Tx("Time to start your fast ⏱️", "وقت تبدأ صيامك ⏱️", "وقت تبدئي صيامك ⏱️")
    val fastStartBody = Tx("Finished eating? Tap to start the timer.", "خلصت أكل؟ دوس عشان تبدأ التايمر.", "خلصتي أكل؟ دوسي عشان تبدئي التايمر.")
    val fastWarning = Tx(
        "Fasting isn't for everyone. Don't fast if you are pregnant or breastfeeding, under 18, have diabetes, an eating disorder history or take medicines with food. Ask your doctor first.",
        "الصيام المتقطع مش مناسب للكل. متصومش لو عندك سكر أو بتاخد أدوية مع الأكل أو عندك تاريخ مع اضطرابات الأكل أو سنك أقل من ١٨. اسأل دكتورك الأول.",
        "الصيام المتقطع مش مناسب للكل. متصوميش لو حامل أو بترضعي أو عندك سكر أو بتاخدي أدوية مع الأكل أو عندك تاريخ مع اضطرابات الأكل أو سنك أقل من ١٨. اسألي دكتورتك الأول.",
    )

    // Friends' challenge
    val friendsTitle = Tx("Challenge your friends", "اتحدى صحابك", "اتحدي صحابك")
    val friendsHow = Tx("Create a group, share the code, and compete on weekly points. The board resets every Saturday.",
        "اعمل مجموعة وابعت الكود لصحابك واتنافسوا على نقاط الأسبوع. الترتيب بيبدأ من جديد كل سبت.",
        "اعملي مجموعة وابعتي الكود لصحابك واتنافسوا على نقاط الأسبوع. الترتيب بيبدأ من جديد كل سبت.")
    val nickname = Tx("Your nickname", "اسمك في التحدي")
    val friendsPrivacy = Tx("Only your nickname, weekly points and streak are shared. Never your food or weight.",
        "بيتشارك اسمك ونقاطك والستريك بس. أكلك ووزنك عمرهم ما بيتشاركوا.")
    val friendsJoin = Tx("Join with a code", "ادخل بكود", "ادخلي بكود")
    val friendsCreate = Tx("Or create a new group", "أو اعمل مجموعة جديدة", "أو اعملي مجموعة جديدة")
    val friendsNeedName = Tx("Save a nickname first.", "احفظ اسمك الأول.", "احفظي اسمك الأول.")
    val friendsNotFound = Tx("No group with this code.", "مفيش مجموعة بالكود ده.")
    val friendsFull = Tx("This group is full (20 people).", "المجموعة دي كاملة (٢٠ واحد).")
    val friendsOffline = Tx("No connection. Try again later.", "مفيش نت. جرّب تاني بعدين.", "مفيش نت. جرّبي تاني بعدين.")
    val friendsPointsTitle = Tx("How to score", "إزاي تجمع نقاط", "إزاي تجمعي نقاط")
    val ptsLogged = Tx("Log any meal", "سجّلت أي وجبة", "سجّلتي أي وجبة")
    val ptsAllMeals = Tx("Log all your meals", "سجّلت كل وجباتك", "سجّلتي كل وجباتك")
    val ptsTarget = Tx("Stay on target", "فضلت في الهدف", "فضلتي في الهدف")
    val ptsProtein = Tx("Hit your protein", "حققت هدف البروتين", "حققتي هدف البروتين")
    val ptsWater = Tx("Hit your water goal", "شربت هدف الماية", "شربتي هدف الماية")
    val ptsWorkout = Tx("Each workout (max 2 a day)", "كل تمرين (بحد أقصى ٢ في اليوم)")

    // Rating & contact
    val rateTitle = Tx("Enjoying Sahtein?", "عاجبك صحتين؟", "عاجبك صحتين؟")
    val rateBody = Tx("A quick rating on Google Play helps other people find the app and keeps it free. Thank you! 💚",
        "تقييم سريع على جوجل بلاي بيساعد ناس تانية تلاقي التطبيق وبيخليه مجاني. شكراً! 💚")
    val rateNow = Tx("Rate now", "قيّم دلوقتي", "قيّمي دلوقتي")
    val rateApp = Tx("Rate the app", "قيّم التطبيق", "قيّمي التطبيق")
    val shareApp = Tx("Share with a friend", "ابعته لصاحبك", "ابعتيه لصاحبتك")
    val contactUs = Tx("Contact us", "تواصل معانا", "تواصلي معانا")
    val contactWhatsapp = Tx("WhatsApp: suggestions & problems", "واتساب: اقتراحات ومشاكل")
    val contactPortfolio = Tx("About the developer", "عن المطوّر")
    val privacyPolicy = Tx("Privacy policy", "سياسة الخصوصية")

    // v0.4.1
    val aiWaitShort = Tx("Usually takes 5–20 seconds", "عادةً بياخد من ٥ لـ ٢٠ ثانية")
    val aiWaitLong = Tx("Still working on it, almost there…", "لسه شغال عليها، قربنا…")

    // v0.5: voice, backup, reports
    val listening = Tx("Listening… say your meal", "بسمعك… قول أكلت إيه", "بسمعك… قولي أكلتي إيه")
    val voiceHint = Tx("e.g. two eggs, a loaf of baladi bread and tea with one sugar", "مثلاً: بيضتين ورغيف عيش بلدي وشاي بمعلقة سكر")
    val voiceDone = Tx("Done", "خلصت", "خلصت")
    val voiceNothing = Tx("I didn't catch anything. Speak a bit closer to the phone and try again.",
        "ماسمعتش حاجة. قرّب الموبايل شوية وجرّب تاني.", "ماسمعتش حاجة. قرّبي الموبايل شوية وجرّبي تاني.")
    val voiceNetwork = Tx("Voice needs internet (or the offline Arabic voice pack). Check your connection and try again.",
        "الصوت محتاج نت (أو حزمة العربي اللي من غير نت). اتأكد من النت وجرّب تاني.", "الصوت محتاج نت (أو حزمة العربي اللي من غير نت). اتأكدي من النت وجرّبي تاني.")
    val voicePermission = Tx("Allow microphone access for Sahtein from the phone settings.",
        "اسمح لصحتين يستخدم المايك من إعدادات الموبايل.", "اسمحي لصحتين يستخدم المايك من إعدادات الموبايل.")
    val autoBackup = Tx("Automatic daily backup", "نسخة احتياطية تلقائية كل يوم")
    val autoBackupHint = Tx("Pick a folder once (Google Drive is best). Sahtein saves your data there every day, so nothing is lost if you reinstall or change phones.",
        "اختار فولدر مرة واحدة (الأحسن Google Drive). صحتين هيحفظ بياناتك فيه كل يوم، فمش هتضيع لو مسحت التطبيق أو غيرت الموبايل.",
        "اختاري فولدر مرة واحدة (الأحسن Google Drive). صحتين هيحفظ بياناتك فيه كل يوم، فمش هتضيع لو مسحتي التطبيق أو غيرتي الموبايل.")
    val autoBackupAndroid = Tx("Your phone's Google backup also keeps a copy automatically.", "وكمان نسخة جوجل الاحتياطية بتاعة الموبايل بتحفظ نسخة لوحدها.")
    val chooseFolder = Tx("Choose folder", "اختار فولدر", "اختاري فولدر")
    val lastBackup = Tx("Last backup", "آخر نسخة")
    val backupNow = Tx("Back up now", "احفظ دلوقتي", "احفظي دلوقتي")
    val change = Tx("Change", "غيّر", "غيّري")
    val turnOff = Tx("Turn off", "إيقاف")
    val haveBackup = Tx("Already used Sahtein?", "استخدمت صحتين قبل كده؟", "استخدمتي صحتين قبل كده؟")
    val haveBackupSub = Tx("Restore your meals, weight and settings from your backup.", "رجّع وجباتك ووزنك وإعداداتك من النسخة الاحتياطية.", "رجّعي وجباتك ووزنك وإعداداتك من النسخة الاحتياطية.")
    val fromFolder = Tx("From backup folder", "من فولدر النسخة")
    val fromFile = Tx("From a file", "من ملف")
    val shareReport = Tx("Share a report", "شارك تقرير", "شاركي تقرير")
    val shareMyDay = Tx("Share / print my day", "شارك أو اطبع يومك", "شاركي أو اطبعي يومك")
    val shareAsText = Tx("Send as message (WhatsApp…)", "ابعته رسالة (واتساب…)", "ابعتيه رسالة (واتساب…)")
    val shareAsPdf = Tx("Send as PDF file", "ابعته ملف PDF", "ابعتيه ملف PDF")
    val printReport = Tx("Print", "اطبع", "اطبعي")
    val copyReport = Tx("Copy text", "انسخ الكلام", "انسخي الكلام")
    val eaten = Tx("Eaten", "أكلت", "أكلتي")

    // v0.5: sharing, group feed, admin
    val privacySharing = Tx("Privacy & sharing", "الخصوصية والمشاركة")
    val shareCoach = Tx("Share with the Sahtein coach", "شارك مع كوتش صحتين", "شاركي مع كوتش صحتين")
    val shareCoachSub = Tx("Daily summary: meals, calories, workouts, weight", "ملخص يومي: الوجبات والسعرات والتمارين والوزن")
    val shareCoachConsent = Tx(
        "The Sahtein team (admins) will see a summary of your last 7 days: meals and calories, protein, water, workouts and weight, so they can follow up and send you advice. You can turn this off any time and your shared data is deleted.",
        "فريق صحتين (الأدمنز) هيشوف ملخص آخر ٧ أيام: الوجبات والسعرات والبروتين والماية والتمارين والوزن، عشان يتابعوا معاك ويبعتولك نصايح. تقدر تقفلها في أي وقت وبيتمسح اللي اتشارك.",
        "فريق صحتين (الأدمنز) هيشوف ملخص آخر ٧ أيام: الوجبات والسعرات والبروتين والماية والتمارين والوزن، عشان يتابعوا معاكي ويبعتولك نصايح. تقدري تقفليها في أي وقت وبيتمسح اللي اتشارك.",
    )
    val shareGroups = Tx("Show my meals to my challenge groups", "وري وجباتي لمجموعات التحدي", "وري وجباتي لمجموعات التحدي")
    val shareGroupsSub = Tx("Friends in your groups see what you ate (no weight)", "صحابك في المجموعات يشوفوا أكلت إيه (من غير الوزن)", "صحابك في المجموعات يشوفوا أكلتي إيه (من غير الوزن)")
    val shareGroupsConsent = Tx(
        "Members of your challenge groups will see your meals and calories from today and yesterday. Your weight is never shown. You can turn this off any time.",
        "أعضاء مجموعات التحدي بتاعتك هيشوفوا وجباتك وسعراتها النهارده وامبارح. وزنك عمره ما بيظهر. تقدر تقفلها في أي وقت.",
        "أعضاء مجموعات التحدي بتاعتك هيشوفوا وجباتك وسعراتها النهارده وامبارح. وزنك عمره ما بيظهر. تقدري تقفليها في أي وقت.",
    )
    val shareNote = Tx("Both are off by default. Nothing is shared unless you turn it on.", "الاتنين مقفولين من الأول. مفيش حاجة بتتشارك غير لو إنت فتحتها.", "الاتنين مقفولين من الأول. مفيش حاجة بتتشارك غير لو إنتي فتحتيها.")
    val yourCode = Tx("Your user code", "كود المستخدم بتاعك")
    val agree = Tx("I agree", "موافق", "موافقة")
    val coachMessage = Tx("Message from the Sahtein coach", "رسالة من كوتش صحتين")
    val gotIt = Tx("Got it", "تمام")
    val close = Tx("Close", "قفل")
    val confirm = Tx("Confirm", "تأكيد")
    val send = Tx("Send", "ابعت", "ابعتي")
    val levelShort = Tx("Lv", "مستوى ")
    val streak = Tx("Streak", "أيام ورا بعض")
    val weekPoints = Tx("Points this week", "نقاط الأسبوع")
    val onTargetDays7 = Tx("On-target days (7)", "أيام في الهدف (آخر ٧)")
    val workouts7 = Tx("Workouts (7 days)", "تمارين (آخر ٧ أيام)")
    val sets = Tx("sets", "مجموعة")
    val mealsHidden = Tx("This friend keeps their meals private.", "الصاحب ده مخلي وجباته خاصة.")
    val noMealsYet = Tx("No meals shared yet today.", "لسه مفيش وجبات اتشاركت النهارده.")
    val groupMeals = Tx("Group meals", "وجبات المجموعة")
    val groupMealsEmpty = Tx("No shared meals yet. Friends can turn on sharing from Settings.", "لسه مفيش وجبات متشاركة. صحابك يقدروا يفعّلوا المشاركة من الإعدادات.")
    val shareYourMealsHint = Tx("Turn on \"Show my meals\" in Settings so friends see yours too.", "فعّل \"وري وجباتي\" من الإعدادات عشان صحابك يشوفوا وجباتك.", "فعّلي \"وري وجباتي\" من الإعدادات عشان صحابك يشوفوا وجباتك.")
    val adminPanel = Tx("Admin panel", "لوحة الأدمن")
    val adminCode = Tx("Admin code", "كود الأدمن")
    val adminStats = Tx("Overview", "نظرة عامة")
    val adminUsers = Tx("Users", "المستخدمين")
    val adminActive1 = Tx("Active today", "نشطين النهارده")
    val adminActive7 = Tx("Active this week", "نشطين الأسبوع ده")
    val adminSharing = Tx("Sharing with the coach", "مشاركين مع الكوتش")
    val adminAiToday = Tx("AI analyses today", "تحليلات الـ AI النهارده")
    val adminAdmins = Tx("Admins", "الأدمنز")
    val adminTopFoods = Tx("Most logged foods", "أكتر أكلات اتسجلت")
    val adminAnnounce = Tx("Announcement to all users", "إعلان لكل المستخدمين")
    val adminClearAnnounce = Tx("Remove", "شيل الإعلان")
    val adminSearch = Tx("Search by name or code", "دوّر بالاسم أو الكود")
    val adminLastSeen = Tx("Last seen", "آخر ظهور")
    val adminAiLimit = Tx("AI analyses per day", "تحليلات الـ AI في اليوم")
    val adminAiLimitNote = Tx("Extra analyses on top of the default daily limit.", "عدد إضافي فوق الحد اليومي العادي.")
    val adminMakeAdmin = Tx("Admin", "أدمن")
    val adminSendMessage = Tx("Send a message", "ابعت رسالة", "ابعتي رسالة")
    val adminNotShared = Tx("This user hasn't agreed to share their meals and weight with the coach.", "المستخدم ده ماوافقش يشارك وجباته ووزنه مع الكوتش.")
}

/** Shows the default meal names (saved in the language used at sign-up) in the current language. */
fun slotName(name: String, lang: LangCtx): String {
    val n = name.trim()
    val tx = listOf(S.breakfast, S.lunch, S.dinner, S.snack, S.suhoor, S.iftar)
        .firstOrNull { n.equals(it.en, ignoreCase = true) || n == it.arM || n == it.arF }
    return tx?.let { lang.t(it) } ?: name
}
