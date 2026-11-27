package com.nourgad.sahtein.domain

/** What we know about the user's recent days, to make the morning message personal. */
data class MotivationFacts(
    val streak: Int,
    val yesterdayLogged: Boolean,
    val yesterdayOnTarget: Boolean,
    val kgDone: Double,
    val kgLeft: Double,
    val losing: Boolean,
    val goalReached: Boolean,
)

data class MotivationMessage(val title: Tx, val body: Tx)

/** Daily morning motivation: a personal line + one small step or encouraging thought. */
object Motivation {
    private fun t(en: String, ar: String, arF: String = ar) = Tx(en, ar, arF)

    /** One small, doable step for today. Rotates by day. */
    val steps: List<Tx> = listOf(
        t("Today's step: drink a glass of water before every meal.", "خطوة النهارده: كوباية ماية قبل كل وجبة."),
        t("Today's step: add one protein to breakfast (egg, cheese or yoghurt).", "خطوة النهارده: ضيف بروتين للفطار (بيض أو جبنة أو زبادي).", "خطوة النهارده: ضيفي بروتين للفطار (بيض أو جبنة أو زبادي)."),
        t("Today's step: a 15-minute walk after lunch.", "خطوة النهارده: تمشية ١٥ دقيقة بعد الغدا."),
        t("Today's step: measure the oil with a spoon when you cook.", "خطوة النهارده: قيس الزيت بالمعلقة وانت بتطبخ.", "خطوة النهارده: قيسي الزيت بالمعلقة وانتي بتطبخي."),
        t("Today's step: half your plate vegetables or salad.", "خطوة النهارده: نص طبقك خضار أو سلطة."),
        t("Today's step: log each meal right after you eat it.", "خطوة النهارده: سجّل كل وجبة أول ما تخلصها.", "خطوة النهارده: سجّلي كل وجبة أول ما تخلصيها."),
        t("Today's step: swap one sugary drink for water or tea without sugar.", "خطوة النهارده: بدّل مشروب مسكّر بماية أو شاي من غير سكر.", "خطوة النهارده: بدّلي مشروب مسكّر بماية أو شاي من غير سكر."),
        t("Today's step: eat slowly, put the spoon down between bites.", "خطوة النهارده: كُل على مهلك وسيب المعلقة بين اللقمة والتانية.", "خطوة النهارده: كُلي على مهلك وسيبي المعلقة بين اللقمة والتانية."),
        t("Today's step: plan tomorrow's lunch tonight.", "خطوة النهارده: خطط غدا بكره من النهارده بالليل.", "خطوة النهارده: خططي غدا بكره من النهارده بالليل."),
        t("Today's step: take the stairs at least once.", "خطوة النهارده: اطلع السلم مرة على الأقل.", "خطوة النهارده: اطلعي السلم مرة على الأقل."),
        t("Today's step: 10 squats every time you make tea.", "خطوة النهارده: ١٠ سكوات كل ما تعمل شاي.", "خطوة النهارده: ١٠ سكوات كل ما تعملي شاي."),
        t("Today's step: keep fruit where you can see it, hide the sweets.", "خطوة النهارده: خلي الفاكهة قدام عينك وخبّي الحلويات.", "خطوة النهارده: خلي الفاكهة قدام عينك وخبّي الحلويات."),
        t("Today's step: go to bed 30 minutes earlier.", "خطوة النهارده: نام بدري نص ساعة.", "خطوة النهارده: نامي بدري نص ساعة."),
        t("Today's step: choose grilled instead of fried once today.", "خطوة النهارده: اختار مشوي بدل مقلي مرة النهارده.", "خطوة النهارده: اختاري مشوي بدل مقلي مرة النهارده."),
        t("Today's step: a 5-minute stretch when you wake up.", "خطوة النهارده: ٥ دقايق إطالة أول ما تصحى.", "خطوة النهارده: ٥ دقايق إطالة أول ما تصحي."),
        t("Today's step: one plate, no seconds. Wait 20 minutes before deciding.", "خطوة النهارده: طبق واحد من غير تزويد. استنى ٢٠ دقيقة قبل ما تقرر.", "خطوة النهارده: طبق واحد من غير تزويد. استني ٢٠ دقيقة قبل ما تقرري."),
        t("Today's step: weigh yourself once, same time, then forget the scale.", "خطوة النهارده: اوزن نفسك مرة في نفس الميعاد وانسى الميزان.", "خطوة النهارده: اوزني نفسك مرة في نفس الميعاد وانسي الميزان."),
        t("Today's step: prepare a healthy snack for the afternoon.", "خطوة النهارده: جهّز سناك صحي للعصر.", "خطوة النهارده: جهّزي سناك صحي للعصر."),
        t("Today's step: finish your water goal before sunset.", "خطوة النهارده: خلّص هدف الماية قبل المغرب.", "خطوة النهارده: خلّصي هدف الماية قبل المغرب."),
        t("Today's step: one workout, even 20 minutes at home counts.", "خطوة النهارده: تمرين واحد، حتى ٢٠ دقيقة في البيت تتحسب.", "خطوة النهارده: تمرين واحد، حتى ٢٠ دقيقة في البيت تتحسب."),
    )

    /** Short encouraging thoughts. Rotates by day. */
    val quotes: List<Tx> = listOf(
        t("Small steps every day beat big plans you never start.", "خطوات صغيرة كل يوم أحسن من خطط كبيرة مبتبدأش."),
        t("You don't need a perfect day, just a better one than average.", "مش محتاج يوم مثالي، محتاج يوم أحسن من العادي.", "مش محتاجة يوم مثالي، محتاجة يوم أحسن من العادي."),
        t("One bad meal doesn't ruin a week. Get back on track at the next meal.", "وجبة وحشة مبتبوظش أسبوع. ارجع للخطة في الوجبة الجاية.", "وجبة وحشة مبتبوظش أسبوع. ارجعي للخطة في الوجبة الجاية."),
        t("Consistency is what changes your body, not motivation.", "الاستمرار هو اللي بيغيّر جسمك، مش الحماس."),
        t("The scale is one number. Your energy, sleep and clothes tell the rest.", "الميزان رقم واحد بس. طاقتك ونومك وهدومك بيقولوا الباقي."),
        t("Every meal you log is a vote for the person you want to become.", "كل وجبة بتسجلها صوت للشخص اللي عايز تبقاه.", "كل وجبة بتسجليها صوت للشخص اللي عايزة تبقيه."),
        t("Slow progress is still progress.", "التقدم البطيء برضه تقدم."),
        t("You started for a reason. Remember it today.", "إنت بدأت لسبب. افتكره النهارده.", "إنتي بدأتي لسبب. افتكريه النهارده."),
        t("Strong habits are built on boring days. Show up anyway.", "العادات القوية بتتبني في الأيام العادية. كمّل برضه.", "العادات القوية بتتبني في الأيام العادية. كمّلي برضه."),
        t("Be proud of how far you've come, and patient with how far you have to go.", "افتخر باللي وصلته، واصبر على اللي فاضل.", "افتخري باللي وصلتيه، واصبري على اللي فاضل."),
        t("Health is a long game. Today is just one good move.", "الصحة ماتش طويل، والنهارده مجرد حركة حلوة فيه."),
        t("Discipline is choosing what you want most over what you want now.", "الالتزام إنك تختار اللي عايزه أكتر بدل اللي عايزه دلوقتي.", "الالتزام إنك تختاري اللي عايزاه أكتر بدل اللي عايزاه دلوقتي."),
    )

    fun forDay(epochDay: Long, f: MotivationFacts): MotivationMessage {
        val i = Math.floorMod(epochDay, 997L).toInt()
        val step = steps[i % steps.size]
        val quote = quotes[(i * 7) % quotes.size]
        val title: Tx = when {
            f.goalReached -> t("You reached your goal! 🏆", "وصلت لهدفك! 🏆", "وصلتي لهدفك! 🏆")
            f.streak >= 30 -> t("${f.streak} days in a row! You're unstoppable 🔥", "${f.streak} يوم ورا بعض! محدش يوقفك 🔥")
            f.streak >= 7 -> t("${f.streak}-day streak, keep it alive 🔥", "${f.streak} يوم ورا بعض، كمّل 🔥", "${f.streak} يوم ورا بعض، كمّلي 🔥")
            f.yesterdayOnTarget -> t("Yesterday was on target. Again today? 🎯", "امبارح كان في الهدف. نعيدها النهارده؟ 🎯")
            f.kgDone >= 1.0 -> t(
                "%.1f kg %s so far 💪".format(f.kgDone, if (f.losing) "down" else "up"),
                "%.1f كيلو %s لحد دلوقتي 💪".format(f.kgDone, if (f.losing) "نزلتهم" else "زودتهم"),
                "%.1f كيلو %s لحد دلوقتي 💪".format(f.kgDone, if (f.losing) "نزلتيهم" else "زودتيهم"),
            )
            !f.yesterdayLogged -> t("New day, fresh start ☀️", "يوم جديد وبداية جديدة ☀️")
            else -> t("Good morning! Let's make today count ☀️", "صباح الخير! يلا نخلي النهارده يفرق ☀️")
        }
        val left = if (!f.goalReached && f.kgLeft >= 0.5)
            t(" Only %.1f kg to go.".format(f.kgLeft), " فاضل %.1f كيلو بس.".format(f.kgLeft)) else t("", "")
        val body = Tx(
            "${step.en}\n${quote.en}${left.en}",
            "${step.arM}\n${quote.arM}${left.arM}",
            "${step.arF}\n${quote.arF}${left.arF}",
        )
        return MotivationMessage(title, body)
    }
}
