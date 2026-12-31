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
const val GUIDE_VERSION = "1.7"

private class Feature(val emoji: String, val title: Tx, val how: Tx)
private class Section(val title: Tx, val items: List<Feature>)

private fun f(emoji: String, en: String, ar: String, howEn: String, howAr: String) = Feature(emoji, Tx(en, ar), Tx(howEn, howAr))

private val whatsNew = listOf(
    f("🧑‍🏫", "Coach dashboard", "لوحة الكوتش",
        "Trainers follow all their clients: food, protein, weight, who needs a message, and private notes.",
        "الكوتش بيتابع كل عملائه: الأكل والبروتين والوزن، ومين محتاج رسالة، وملاحظات خاصة."),
    f("🔗", "Link to your coach", "اربط الكوتش بتاعك",
        "Enter your coach's code in Settings / My plan → My coach. Stop sharing any time.",
        "اكتب كود الكوتش من الإعدادات / خطتي ← الكوتش بتاعي، وتقدر تقفل المشاركة في أي وقت."),
    f("🍔", "Restaurant menus", "منيو المطاعم",
        "McDonald's, KFC, Buffalo, Mo'men, koshary, foul and shawerma: tap an item to log it.",
        "ماكدونالدز وكنتاكي وبافلو ومؤمن والكشري والفول والشاورما: دوس على الصنف يتسجل."),
    f("💰", "Meal plan on a budget", "خطة على قد الميزانية",
        "Set EGP per day in the weekly plan: cheap Egyptian meals, cost per meal and a priced shopping list.",
        "حط ميزانيتك في اليوم في خطة الأسبوع: أكل مصري رخيص، تكلفة كل وجبة، وقايمة مشتريات بالأسعار."),
)

private val sections = listOf(
    Section(Tx("Log your food", "سجّل أكلك"), listOf(
        f("📸", "Photo with AI", "صوّر أكلك", "Take a photo of your plate; the AI lists the foods and calories, then you adjust the amounts.", "صوّر الطبق والذكاء يطلّع الأكل والسعرات، وإنت تظبط الكميات."),
        f("🏷️", "Nutrition label photo", "صوّر ملصق المنتج", "Photograph the nutrition facts on a package for exact values.", "صوّر جدول القيم الغذائية على العلبة عشان أرقام مظبوطة."),
        f("✍️", "Describe it", "اكتبها بكلامك", "Write \"two loaves of foul and an egg\" and the AI logs it.", "اكتب \"رغيفين فول وبيضة\" والذكاء يسجلها."),
        f("🔎", "Search 1000+ foods", "دوّر في أكتر من ١٠٠٠ أكلة", "Egyptian and international foods in Arabic or English, with home units (loaf, plate, spoon).", "أكل مصري وعالمي بالعربي أو الإنجليزي، وبالوحدات اللي بنستخدمها (رغيف، طبق، معلقة)."),
        f("📦", "Barcode", "الباركود", "Scan packaged products.", "امسح باركود المنتجات المتغلفة."),
        f("🍔", "Restaurants", "المطاعم", "Popular orders with approximate calories.", "أشهر الطلبات بسعرات تقريبية."),
        f("🍲", "My recipes", "وصفاتي", "Add your home recipe once and log a plate with exact calories.", "ضيف وصفة البيت مرة واحدة وسجّل الطبق بسعراته بالظبط."),
    )),
    Section(Tx("Your plan", "خطتك"), listOf(
        f("🎯", "Daily target", "هدفك اليومي", "Calories, protein, carbs and fat from your age, weight, height, activity and goal.", "السعرات والبروتين والكارب والدهون محسوبين من سنك ووزنك وطولك ونشاطك وهدفك."),
        f("🥑", "Diet styles and keto", "أنظمة الأكل والكيتو", "Balanced, high protein, low carb or keto, with a keto guide.", "متوازن، بروتين عالي، كارب قليل أو كيتو، ومعاه دليل الكيتو."),
        f("📅", "Weekly meal plan", "خطة الأسبوع", "A 7-day Egyptian plan with a shopping list; set a daily budget in EGP.", "خطة ٧ أيام بأكل مصري وقايمة مشتريات، وتقدر تحط ميزانية بالجنيه."),
        f("🌙", "Ramadan mode", "وضع رمضان", "Suhoor and iftar split, prayer-time reminders.", "تقسيم السحور والفطار، وتذكير على مواعيد الأذان."),
    )),
    Section(Tx("Workouts", "التمارين"), listOf(
        f("🏋️", "Gym and home exercises", "تمارين الجيم والبيت", "Pick exercises with videos and instructions.", "اختار التمارين، كل تمرين بالفيديو والشرح."),
        f("📝", "Log every set", "سجّل كل جولة", "Weight × reps per set, compared with last time, with a suggestion for next time.", "الوزن × العدات لكل جولة، ومقارنة بالمرة اللي فاتت، واقتراح للمرة الجاية."),
        f("💪", "Muscle load", "العضلات اللي اشتغلت", "See which muscles you trained this week.", "شوف العضلات اللي مرّنتها الأسبوع ده."),
    )),
    Section(Tx("Progress", "التقدم"), listOf(
        f("⚖️", "Weight and charts", "الوزن والرسوم", "Log your weight; see the trend and calories over time.", "سجّل وزنك وشوف الاتجاه والسعرات مع الوقت."),
        f("📏", "Measurements", "المقاسات", "Waist, chest, hips, arm and thigh.", "الوسط والصدر والأرداف والدراع والفخذ."),
        f("📅", "History", "السجل", "Every past day with meals and macros.", "كل يوم فات بالأكل والماكروز."),
        f("📄", "Reports and PDF", "التقارير وPDF", "Share a day, week or month report, or save it as PDF.", "شارك تقرير اليوم أو الأسبوع أو الشهر، أو احفظه PDF."),
    )),
    Section(Tx("Habits", "العادات"), listOf(
        f("💧", "Water", "الماية", "Tap to add a glass.", "دوس عشان تضيف كوباية."),
        f("💊", "Supplements", "المكملات", "Your list, ticked every day.", "قايمتك، وتعلّم عليها كل يوم."),
        f("⏰", "Reminders", "التذكيرات", "Meal, water and weigh-in reminders.", "تذكير بالوجبات والماية والوزن."),
        f("❤️", "Health apps", "تطبيقات الصحة", "Steps from Health Connect / Apple Health.", "الخطوات من Health Connect أو Apple Health."),
    )),
    Section(Tx("Together", "مع الناس"), listOf(
        f("🏁", "Friends' challenges", "تحدي الأصحاب", "Make a group with a code and compete on streaks.", "اعمل جروب بكود واتنافسوا على الالتزام."),
        f("🧑‍🏫", "Your coach", "الكوتش بتاعك", "Link with a code; receive messages from your coach.", "اربطه بكود، وهتوصلك رسايله."),
        f("🤖", "AI wellness coach", "المدرب الذكي", "Ask a question and get a reviewed tip.", "اسأل سؤال وخد نصيحة متراجعة."),
    )),
    Section(Tx("Your data", "بياناتك"), listOf(
        f("☁️", "Account and cloud backup", "الحساب والنسخة السحابية", "Optional sign-in with Google or Apple; daily backup and restore.", "تسجيل دخول اختياري بجوجل أو Apple، ونسخة احتياطية كل يوم واسترجاع."),
        f("🔒", "Private by default", "خصوصيتك الأول", "Everything stays on your phone unless you choose to share or back up.", "كل حاجة على موبايلك، إلا لو اخترت تشارك أو تعمل نسخة."),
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
