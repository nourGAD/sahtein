package com.nourgad.sahtein.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.Tx

/** Bump when the "What's new" list changes, so the home card shows once more. */
const val GUIDE_VERSION = "2.0"

private class Feature(val id: String, val emoji: String, val title: Tx, val how: Tx)
private class Section(val title: Tx, val items: List<Feature>)

private var nextAuto = 0
private fun f(emoji: String, en: String, ar: String, howEn: String, howAr: String, id: String = "f${nextAuto++}") = Feature(id, emoji, Tx(en, ar), Tx(howEn, howAr))

private val whatsNew = listOf(
    f("👥", "Sahtein community", "مجتمع صحتين",
        "Rooms for weight loss, keto, muscle, recipes and more: post tips, photos and progress, like and comment.",
        "غرف لخسارة الوزن والكيتو والعضل والوصفات وغيرها: انشر نصايح وصور وتقدّمك، واعمل لايك وكومنت.", id = "community"),
    f("🤝", "Friends and messages", "أصدقاء ورسايل",
        "Add friends, chat with them privately, and get notified of likes, comments and requests. Your profile shows your character, country and bio.",
        "ضيف أصدقاء واتكلم معاهم على الخاص، وجالك إشعار باللايكات والكومنتات والطلبات. بروفايلك فيه شخصيتك وبلدك ونبذة عنك.", id = "community"),
    f("🦸", "Your character", "شخصيتك",
        "A boy or girl character that gets stronger the more you stick to your plan. It's on the home screen and on your posts.",
        "شخصية ولد أو بنت بتقوى كل ما تلتزم بخطتك. موجودة في الرئيسية وعلى بوستاتك.", id = "community"),
    f("📸", "Your own exercises with photos", "تمارينك بصورة الجهاز",
        "Add any exercise or machine, take a photo of it, and log its sets and reps.",
        "ضيف أي تمرين أو جهاز، صوّره، وسجّل جولاته وعدّاته.", id = "workouts"),
    f("👏", "Cheer your friends", "شجّع صحابك",
        "Tap 👏 next to a friend in your challenge group to send encouragement.",
        "دوس 👏 جنب صاحبك في جروب التحدي وابعتله تشجيع.", id = "friends"),
    f("🍩", "More places", "أماكن أكتر",
        "Hardee's, Burger King, Domino's, Starbucks, Cinnabon, Dunkin', oriental sweets and crepes.",
        "هارديز وبرجر كينج ودومينوز وستاربكس وسينابون ودانكن والحلويات الشرقي والكريب.", id = "restaurants"),
    f("🎉", "Occasions", "المناسبات",
        "Christmas, New Year, Ramadan, the two Eids and Sham El-Nessim each come with a banner and a healthy tip.",
        "الكريسماس ورأس السنة ورمضان والعيدين وشم النسيم، كل مناسبة ليها بانر ونصيحة صحية.", id = "occasions"),
    f("🤝", "Follow us", "تابعنا",
        "Our social pages and contact are at the top of the Services tab.",
        "صفحاتنا على السوشيال والتواصل معانا فوق في تاب الخدمات.", id = "social"),
    f("🧩", "Services tab", "تاب الخدمات",
        "Every feature in one place: tap a tile to open it, or ℹ️ to see how it works.",
        "كل مزايا التطبيق في مكان واحد: دوس على الخدمة تفتحها، أو ℹ️ تعرف بتشتغل إزاي.", id = "services"),
    f("🧑‍🏫", "Coach dashboard", "لوحة الكوتش",
        "Trainers follow all their clients: food, protein, weight, who needs a message, and private notes.",
        "الكوتش بيتابع كل عملائه: الأكل والبروتين والوزن، ومين محتاج رسالة، وملاحظات خاصة.", id = "coachdash"),
    f("🔗", "Link to your coach", "اربط الكوتش بتاعك",
        "Enter your coach's code in Settings / My plan → My coach. Stop sharing any time.",
        "اكتب كود الكوتش من الإعدادات / خطتي ← الكوتش بتاعي، وتقدر تقفل المشاركة في أي وقت.", id = "mycoach"),
    f("🍔", "Restaurant menus", "منيو المطاعم",
        "McDonald's, KFC, Buffalo, Mo'men, koshary, foul and shawerma: tap an item to log it.",
        "ماكدونالدز وكنتاكي وبافلو ومؤمن والكشري والفول والشاورما: دوس على الصنف يتسجل.", id = "restaurants"),
    f("💰", "Meal plan on a budget", "خطة على قد الميزانية",
        "Set EGP per day in the weekly plan: cheap Egyptian meals, cost per meal and a priced shopping list.",
        "حط ميزانيتك في اليوم في خطة الأسبوع: أكل مصري رخيص، تكلفة كل وجبة، وقايمة مشتريات بالأسعار.", id = "mealplan"),
)

private val sections = listOf(
    Section(Tx("Log your food", "سجّل أكلك"), listOf(
        f("📸", "Photo with AI", "صوّر أكلك", "Take a photo of your plate; the AI lists the foods and calories, then you adjust the amounts.", "صوّر الطبق والذكاء يطلّع الأكل والسعرات، وإنت تظبط الكميات.", id = "ai_photo"),
        f("🏷️", "Nutrition label photo", "صوّر ملصق المنتج", "Photograph the nutrition facts on a package for exact values.", "صوّر جدول القيم الغذائية على العلبة عشان أرقام مظبوطة.", id = "ai_label"),
        f("✍️", "Describe it", "اكتبها بكلامك", "Write \"two loaves of foul and an egg\" and the AI logs it.", "اكتب \"رغيفين فول وبيضة\" والذكاء يسجلها.", id = "ai_text"),
        f("🔎", "Search 1000+ foods", "دوّر في أكتر من ١٠٠٠ أكلة", "Egyptian and international foods in Arabic or English, with home units (loaf, plate, spoon).", "أكل مصري وعالمي بالعربي أو الإنجليزي، وبالوحدات اللي بنستخدمها (رغيف، طبق، معلقة).", id = "search"),
        f("📦", "Barcode", "الباركود", "Scan packaged products.", "امسح باركود المنتجات المتغلفة.", id = "barcode"),
        f("🍔", "Restaurants", "المطاعم", "Popular orders with approximate calories.", "أشهر الطلبات بسعرات تقريبية.", id = "restaurants"),
        f("🍲", "My recipes", "وصفاتي", "Add your home recipe once and log a plate with exact calories.", "ضيف وصفة البيت مرة واحدة وسجّل الطبق بسعراته بالظبط.", id = "recipes"),
    )),
    Section(Tx("Your plan", "خطتك"), listOf(
        f("🎯", "Daily target", "هدفك اليومي", "Calories, protein, carbs and fat from your age, weight, height, activity and goal.", "السعرات والبروتين والكارب والدهون محسوبين من سنك ووزنك وطولك ونشاطك وهدفك.", id = "plan"),
        f("🥑", "Diet styles and keto", "أنظمة الأكل والكيتو", "Balanced, high protein, low carb or keto, with a keto guide.", "متوازن، بروتين عالي، كارب قليل أو كيتو، ومعاه دليل الكيتو.", id = "diet"),
        f("📅", "Weekly meal plan", "خطة الأسبوع", "A 7-day Egyptian plan with a shopping list; set a daily budget in EGP.", "خطة ٧ أيام بأكل مصري وقايمة مشتريات، وتقدر تحط ميزانية بالجنيه.", id = "mealplan"),
        f("🌙", "Ramadan mode", "وضع رمضان", "Suhoor and iftar split, prayer-time reminders.", "تقسيم السحور والفطار، وتذكير على مواعيد الأذان.", id = "ramadan"),
    )),
    Section(Tx("Workouts", "التمارين"), listOf(
        f("🏋️", "Gym and home exercises", "تمارين الجيم والبيت", "Pick exercises with videos and instructions.", "اختار التمارين، كل تمرين بالفيديو والشرح.", id = "workouts"),
        f("📝", "Log every set", "سجّل كل جولة", "Weight × reps per set, compared with last time, with a suggestion for next time.", "الوزن × العدات لكل جولة، ومقارنة بالمرة اللي فاتت، واقتراح للمرة الجاية.", id = "workouts"),
        f("💪", "Muscle load", "العضلات اللي اشتغلت", "See which muscles you trained this week.", "شوف العضلات اللي مرّنتها الأسبوع ده.", id = "workouts"),
    )),
    Section(Tx("Progress", "التقدم"), listOf(
        f("⚖️", "Weight and charts", "الوزن والرسوم", "Log your weight; see the trend and calories over time.", "سجّل وزنك وشوف الاتجاه والسعرات مع الوقت.", id = "progress"),
        f("📏", "Measurements", "المقاسات", "Waist, chest, hips, arm and thigh.", "الوسط والصدر والأرداف والدراع والفخذ.", id = "measurements"),
        f("📅", "History", "السجل", "Every past day with meals and macros.", "كل يوم فات بالأكل والماكروز.", id = "history"),
        f("📄", "Reports and PDF", "التقارير وPDF", "Share a day, week or month report, or save it as PDF.", "شارك تقرير اليوم أو الأسبوع أو الشهر، أو احفظه PDF.", id = "reports"),
    )),
    Section(Tx("Habits", "العادات"), listOf(
        f("💧", "Water", "الماية", "Tap to add a glass.", "دوس عشان تضيف كوباية.", id = "water"),
        f("⏱️", "Intermittent fasting", "الصيام المتقطع", "Start and end your fasting window and track it.", "ابدأ وقت الصيام وخلّصه وتابعه.", id = "fasting"),
        f("💊", "Supplements", "المكملات", "Your list, ticked every day.", "قايمتك، وتعلّم عليها كل يوم.", id = "supplements"),
        f("⏰", "Reminders", "التذكيرات", "Meal, water and weigh-in reminders.", "تذكير بالوجبات والماية والوزن.", id = "reminders"),
        f("❤️", "Health apps", "تطبيقات الصحة", "Steps from Health Connect / Apple Health.", "الخطوات من Health Connect أو Apple Health.", id = "health"),
    )),
    Section(Tx("Together", "مع الناس"), listOf(
        f("🏁", "Friends' challenges", "تحدي الأصحاب", "Make a group with a code and compete on streaks.", "اعمل جروب بكود واتنافسوا على الالتزام.", id = "friends"),
        f("🧑‍🏫", "Your coach", "الكوتش بتاعك", "Link with a code; receive messages from your coach.", "اربطه بكود، وهتوصلك رسايله.", id = "mycoach"),
        f("👥", "Community", "المجتمع", "Share tips and progress, ask questions and cheer others on. Report or block anything wrong.", "شارك نصايح وتقدّمك، اسأل وشجّع غيرك. بلّغ أو احظر أي حاجة غلط.", id = "community"),
        f("🧑‍🏫", "Coach dashboard (for trainers)", "لوحة الكوتش (للمدربين)", "Trainers and nutritionists follow all their clients in one place. Subscribe from the dashboard.", "المدربين وأخصائيين التغذية بيتابعوا كل عملائهم في مكان واحد. الاشتراك من اللوحة نفسها.", id = "coachdash"),
        f("🤖", "AI wellness coach", "المدرب الذكي", "Ask a question and get a reviewed tip.", "اسأل سؤال وخد نصيحة متراجعة.", id = "aicoach"),
    )),
    Section(Tx("Your data", "بياناتك"), listOf(
        f("☁️", "Account and cloud backup", "الحساب والنسخة السحابية", "Optional sign-in with Google or Apple; daily backup and restore.", "تسجيل دخول اختياري بجوجل أو Apple، ونسخة احتياطية كل يوم واسترجاع.", id = "account"),
        f("🔒", "Private by default", "خصوصيتك الأول", "Everything stays on your phone unless you choose to share or back up.", "كل حاجة على موبايلك، إلا لو اخترت تشارك أو تعمل نسخة.", id = "privacy"),
    )),
)

@Composable
private fun FeatureRow(x: Feature) {
    val l = LocalLang.current
    Row(Modifier.padding(vertical = 4.dp)) {
        Text(x.emoji, Modifier.width(32.dp))
        Column {
            Text(l.t(x.title), fontWeight = FontWeight.SemiBold)
            Text(l.t(x.how), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Everything the app does and how to use it, with what's new at the top. */
@Composable
fun GuideScreen(contentPadding: PaddingValues = PaddingValues(16.dp)) {
    val l = LocalLang.current
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(l.pick("Sahtein guide", "دليل صحتين"), l.pick("Everything the app does", "كل اللي التطبيق بيعمله")) }
        item {
            AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                Text("✨ " + l.pick("What's new", "الجديد"), style = MaterialTheme.typography.titleMedium)
                whatsNew.forEach { FeatureRow(it) }
            }
        }
        items(sections) { s ->
            AppCard {
                Text(l.t(s.title), style = MaterialTheme.typography.titleMedium)
                s.items.forEach { FeatureRow(it) }
            }
        }
    }
}

/** Small home card shown once per GUIDE_VERSION. */
@Composable
fun WhatsNewCard(onOpen: () -> Unit, onDismiss: () -> Unit) {
    val l = LocalLang.current
    AppCard(Modifier.clickable(onClick = onOpen), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("✨ " + l.pick("New in Sahtein", "جديد في صحتين"), fontWeight = FontWeight.Bold)
                Text(whatsNew.joinToString(" · ") { l.t(it.title) }, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onDismiss) { Text("✕") }
        }
    }
}


/**
 * The Services tab: every feature as a tile. Tap opens the feature (when [actions] has it),
 * ℹ️ explains how to use it. Features in [hide] don't exist on this platform.
 */
@Composable
fun ServicesScreen(actions: Map<String, () -> Unit>, hide: Set<String> = emptySet(), contentPadding: PaddingValues = PaddingValues(16.dp), top: @Composable () -> Unit = {}) {
    val l = LocalLang.current
    var info by remember { mutableStateOf<Feature?>(null) }
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(l.pick("Services", "الخدمات"), l.pick("Everything Sahtein does, one tap away", "كل خدمات صحتين في دوسة")) }
        item { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { top() } }
        item {
            AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                Text("✨ " + l.pick("What's new", "الجديد"), style = MaterialTheme.typography.titleMedium)
                whatsNew.filter { it.id !in hide }.forEach { x ->
                    Row(Modifier.fillMaxWidth().clickable { actions[x.id]?.invoke() ?: run { info = x } }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(x.emoji, Modifier.width(32.dp))
                        Column(Modifier.weight(1f)) {
                            Text(l.t(x.title), fontWeight = FontWeight.SemiBold)
                            Text(l.t(x.how), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        items(sections) { sec ->
            val list = sec.items.filter { it.id !in hide }
            if (list.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(l.t(sec.title), style = MaterialTheme.typography.titleMedium)
                list.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { x ->
                            val open = actions[x.id]
                            AppCard(Modifier.weight(1f).clickable { if (open != null) open() else info = x }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(x.emoji, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                                    Text("ℹ️", Modifier.clickable { info = x }.padding(4.dp))
                                }
                                Text(l.t(x.title), fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text(l.t(x.how), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    info?.let { x ->
        val open = actions[x.id]
        AlertDialog(onDismissRequest = { info = null }, title = { Text("${x.emoji} ${l.t(x.title)}") }, text = { Text(l.t(x.how)) },
            confirmButton = { if (open != null) Button(onClick = { info = null; open() }) { Text(l.pick("Open", "افتح")) } else TextButton(onClick = { info = null }) { Text(l.pick("OK", "تمام")) } },
            dismissButton = { if (open != null) TextButton(onClick = { info = null }) { Text(l.pick("Close", "اقفل")) } })
    }
}
