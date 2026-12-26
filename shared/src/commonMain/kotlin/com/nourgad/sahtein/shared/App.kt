package com.nourgad.sahtein.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.Activity
import com.nourgad.sahtein.domain.Calc
import com.nourgad.sahtein.domain.Exercise
import com.nourgad.sahtein.domain.ExerciseDb
import com.nourgad.sahtein.domain.Food
import com.nourgad.sahtein.domain.FoodDb
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.Place
import com.nourgad.sahtein.domain.Plan
import com.nourgad.sahtein.domain.Platform
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.Units
import com.nourgad.sahtein.domain.fmt1
import com.nourgad.sahtein.domain.today
import com.nourgad.sahtein.ui.*
import kotlin.math.roundToInt

enum class Tab { TODAY, FOOD, WORKOUTS, PLAN }

/** Deep-link hosts from the Qetaatak card: sahtein://calories|workout|plan */
fun tabForDeepLink(host: String?): Tab = when (host) {
    "workout" -> Tab.WORKOUTS
    "plan" -> Tab.PLAN
    else -> Tab.TODAY
}

/** What the user told us at setup. Stored as one line in LocalStore. */
private data class Profile(
    val female: Boolean, val birthYear: Int, val heightCm: Double,
    val weightKg: Double, val goalKg: Double, val activity: Activity, val pace: Double = 0.5,
) {
    fun plan() = Calc.plan(female, birthYear, heightCm, weightKg, goalKg, activity, pace)
    fun encode() = listOf(female, birthYear, heightCm, weightKg, goalKg, activity.name, pace).joinToString("|")
    companion object {
        fun decode(s: String?): Profile? = try {
            val p = s!!.split("|")
            Profile(p[0].toBoolean(), p[1].toInt(), p[2].toDouble(), p[3].toDouble(), p[4].toDouble(), Activity.valueOf(p[5]), p[6].toDouble())
        } catch (_: Exception) { null }
    }
}

private data class LogEntry(val foodId: String, val unit: String, val qty: Double, val day: Long) {
    val food get() = FoodDb.all.firstOrNull { it.id == foodId }
    fun grams() = food?.gramsFor(unit, qty) ?: 0.0
    fun kcal() = (food?.kcal ?: 0.0) * grams() / 100.0
    fun p() = (food?.p ?: 0.0) * grams() / 100.0
    fun c() = (food?.c ?: 0.0) * grams() / 100.0
    fun f() = (food?.f ?: 0.0) * grams() / 100.0
    fun encode() = "$foodId,$unit,$qty,$day"
    companion object {
        fun decode(s: String) = try { s.split(",").let { LogEntry(it[0], it[1], it[2].toDouble(), it[3].toLong()) } } catch (_: Exception) { null }
    }
}

@Composable
fun SahteinApp(initialTab: Tab = Tab.TODAY) {
    val store = remember { LocalStore() }
    var arabic by remember { mutableStateOf(store.get("lang")?.let { it == "ar" } ?: (Platform.language() == "ar")) }
    var female by remember { mutableStateOf(store.get("female") == "1") }
    var theme by remember { mutableStateOf(store.get("theme") ?: "system") }
    var profile by remember { mutableStateOf(Profile.decode(store.get("profile"))) }
    var tab by remember { mutableStateOf(initialTab) }
    var log by remember { mutableStateOf(store.get("log").orEmpty().split(";").mapNotNull(LogEntry::decode)) }
    val today = Platform.todayEpochDay()
    fun saveLog(l: List<LogEntry>) { log = l.filter { it.day > today - 60 }; store.put("log", log.joinToString(";") { it.encode() }) }
    val lang = LangCtx(arabic, female)
    val focus = LocalFocusManager.current

    CompositionLocalProvider(
        LocalLang provides lang,
        LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        SahteinTheme(theme) {
            // Tapping anywhere outside a field closes the keyboard (the iPhone number pad has no Done key).
            Surface(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
                val p = profile
                if (p == null) {
                    Onboarding(arabic, female, { arabic = it; store.put("lang", if (it) "ar" else "en") },
                        { female = it; store.put("female", if (it) "1" else "0") }) { np ->
                        profile = np; store.put("profile", np.encode())
                    }
                } else {
                    val plan = remember(p) { p.plan() }
                    val darkNow = bentoDarkFor(theme)
                    Scaffold(
                        topBar = {
                            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(lang.pick("Sahtein", "صحتين"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { theme = if (darkNow) "light" else "dark"; store.put("theme", theme) }) {
                                    Icon(Icons.Default.DarkMode, lang.pick("Theme", "الشكل"))
                                }
                                TextButton(onClick = { arabic = !arabic; store.put("lang", if (arabic) "ar" else "en") }) { Text(if (arabic) "EN" else "عربي") }
                            }
                        },
                        bottomBar = {
                            NavigationBar {
                                listOf(
                                    Triple(Tab.TODAY, Icons.Default.Home, lang.pick("Today", "النهارده")),
                                    Triple(Tab.FOOD, Icons.Default.Restaurant, lang.pick("Food", "الأكل")),
                                    Triple(Tab.WORKOUTS, Icons.Default.FitnessCenter, lang.pick("Workouts", "التمارين")),
                                    Triple(Tab.PLAN, Icons.Default.Person, lang.pick("My plan", "خطتي")),
                                ).forEach { (t, icon, label) ->
                                    NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = { Icon(icon, null) }, label = { Text(label) })
                                }
                            }
                        },
                    ) { pad ->
                        Box(Modifier.padding(pad)) {
                            when (tab) {
                                Tab.TODAY -> TodayScreen(plan, log.filter { it.day == today }, { tab = Tab.FOOD }) { e -> saveLog(log - e) }
                                Tab.FOOD -> FoodScreen { e -> saveLog(log + e.copy(day = today)); tab = Tab.TODAY }
                                Tab.WORKOUTS -> WorkoutsScreen()
                                Tab.PLAN -> PlanScreen(p, plan) { profile = null; store.remove("profile") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun bentoDarkFor(mode: String): Boolean = mode == "dark" || (mode == "system" && androidx.compose.foundation.isSystemInDarkTheme())

@Composable
private fun Onboarding(arabic: Boolean, female: Boolean, onLang: (Boolean) -> Unit, onFemale: (Boolean) -> Unit, onDone: (Profile) -> Unit) {
    val l = LocalLang.current
    var age by remember { mutableStateOf("") }
    var h by remember { mutableStateOf("") }
    var w by remember { mutableStateOf("") }
    var g by remember { mutableStateOf("") }
    var act by remember { mutableStateOf(Activity.LIGHT) }
    val ageN = age.toIntOrNull(); val hN = h.toDoubleOrNull(); val wN = w.toDoubleOrNull(); val gN = g.toDoubleOrNull() ?: wN
    val valid = ageN != null && ageN in 13..90 && hN != null && hN in 120.0..230.0 && wN != null && wN in 30.0..300.0 && gN != null && gN in 30.0..300.0
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(l.pick("Welcome to Sahtein", "أهلاً بيك في صحتين"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { onLang(!arabic) }) { Text(if (arabic) "EN" else "عربي") }
            }
            Text(l.pick("Tell us a little about you and we'll set your daily calories.", "قولنا شوية حاجات عنك وإحنا نحسبلك سعراتك اليومية."),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { Segmented(listOf(false to l.pick("Male", "ذكر"), true to l.pick("Female", "أنثى")), female, onFemale) }
        item { NumberField(l.pick("Age", "السن"), age, { age = it }) }
        item { NumberField(l.pick("Height (cm)", "الطول (سم)"), h, { h = it }) }
        item { NumberField(l.pick("Weight (kg)", "الوزن (كجم)"), w, { w = it }) }
        item { NumberField(l.pick("Goal weight (kg)", "الوزن اللي عايز توصله (كجم)"), g, { g = it }) }
        item { SectionTitle(l.pick("How active are you?", "حركتك عاملة إزاي؟")) }
        items(Activity.entries) { a ->
            AppCard(Modifier.clickable { act = a }, color = if (a == act) MaterialTheme.colorScheme.primaryContainer else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(a == act, onClick = { act = a })
                    Text(l.t(a.label))
                }
            }
        }
        item {
            Button(enabled = valid, modifier = Modifier.fillMaxWidth().height(54.dp), onClick = {
                onDone(Profile(female, Platform.today().year - ageN!!, hN!!, wN!!, gN!!, act))
            }) { Text(l.pick("Calculate my plan", "احسبلي خطتي")) }
        }
    }
}

@Composable
private fun TodayScreen(plan: Plan, entries: List<LogEntry>, onAdd: () -> Unit, onRemove: (LogEntry) -> Unit) {
    val l = LocalLang.current
    val kcal = entries.sumOf { it.kcal() }.roundToInt()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(tr(S.hello), l.pick("Your target today: ${plan.targetKcal} kcal", "هدفك النهارده: ${plan.targetKcal} سعرة")) }
        item {
            AppCard {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CalorieRing(kcal, plan.targetKcal) }
                Spacer(Modifier.height(12.dp))
                MacroBar(l.pick("Protein", "بروتين"), entries.sumOf { it.p() }, plan.proteinG, Blue)
                MacroBar(l.pick("Carbs", "كارب"), entries.sumOf { it.c() }, plan.carbsG, Amber)
                MacroBar(l.pick("Fat", "دهون"), entries.sumOf { it.f() }, plan.fatG, Purple)
            }
        }
        item { Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("+ " + l.pick("Log food", "سجّل أكل")) } }
        if (entries.isNotEmpty()) item { SectionTitle(l.pick("Today's food", "أكل النهارده")) }
        items(entries) { e ->
            val food = e.food ?: return@items
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(food.name(l), fontWeight = FontWeight.SemiBold)
                        Text("${fmt(e.qty)} ${Units.label(e.unit, l)} · ${e.kcal().roundToInt()} ${l.pick("kcal", "سعرة")}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onRemove(e) }) { Icon(Icons.Default.Delete, l.pick("Remove", "امسح")) }
                }
            }
        }
    }
}

@Composable
private fun FoodScreen(onAdd: (LogEntry) -> Unit) {
    val l = LocalLang.current
    var q by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<Food?>(null) }
    val results = remember(q) { FoodDb.search(q, 60) }
    Column(Modifier.padding(16.dp)) {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text(l.pick("Search ${FoodDb.all.size} foods… e.g. foul, koshary", "دوّر في ${FoodDb.all.size} أكلة… مثلاً فول، كشري")) })
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(results, key = { it.id }) { f ->
                AppCard(Modifier.clickable { picked = f }) {
                    Text(f.name(l), fontWeight = FontWeight.SemiBold)
                    val u = f.units.first()
                    Text("${(f.kcal * u.second / 100).roundToInt()} ${l.pick("kcal", "سعرة")} / ${Units.label(u.first, l)}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    picked?.let { f ->
        var unit by remember(f) { mutableStateOf(f.units.first().first) }
        var qty by remember(f) { mutableStateOf("1") }
        val qn = qty.toDoubleOrNull() ?: 0.0
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(f.name(l)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(l.pick("Quantity", "الكمية"), qty, { qty = it })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        f.units.take(3).forEach { (u, _) ->
                            FilterChip(unit == u, onClick = { unit = u }, label = { Text(Units.label(u, l)) })
                        }
                    }
                    Text("= ${(f.kcal * f.gramsFor(unit, qn) / 100).roundToInt()} ${l.pick("kcal", "سعرة")}", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = { Button(enabled = qn > 0, onClick = { onAdd(LogEntry(f.id, unit, qn, 0)); picked = null }) { Text(l.pick("Add", "ضيف")) } },
            dismissButton = { TextButton(onClick = { picked = null }) { Text(l.pick("Cancel", "إلغاء")) } },
        )
    }
}

@Composable
private fun WorkoutsScreen() {
    val l = LocalLang.current
    val uri = LocalUriHandler.current
    var place by remember { mutableStateOf(Place.GYM) }
    var muscle by remember { mutableStateOf<Muscle?>(null) }
    var open by remember { mutableStateOf<Exercise?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Segmented(listOf(Place.GYM to "🏋️ " + tr(S.gym), Place.HOME to "🏠 " + tr(S.home)), place, { place = it }) }
        item { BodyMap(onMuscle = { muscle = it }) }
        muscle?.let { m ->
            item { SectionTitle(tr(m.label)) }
            items(ExerciseDb.all.filter { it.muscle == m && it.place == place }, key = { it.id }) { e ->
                AppCard(Modifier.clickable { open = if (open == e) null else e }) {
                    Text(l.t(e.name), fontWeight = FontWeight.SemiBold)
                    Text("${e.sets} × ${e.reps} · ${l.t(e.equipment)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (open == e) {
                        Spacer(Modifier.height(8.dp))
                        e.steps.forEachIndexed { i, s -> Text("${i + 1}. ${l.t(s)}", style = MaterialTheme.typography.bodyMedium) }
                        if (e.avoid.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            e.avoid.forEach { Text("⚠️ ${l.t(it)}", style = MaterialTheme.typography.bodySmall) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { runCatching { uri.openUri(e.youtubeUrl()) } }) { Text("▶ " + l.pick("Video", "فيديو")) }
                            OutlinedButton(onClick = { runCatching { uri.openUri(e.arabicSearchUrl()) } }) { Text(l.pick("Arabic videos", "شرح بالعربي")) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanScreen(p: Profile, plan: Plan, onReset: () -> Unit) {
    val l = LocalLang.current
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            AppCard {
                Text(l.pick("Your daily plan", "خطتك اليومية"), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                StatRow(l.pick("Calories", "السعرات"), "${plan.targetKcal}")
                StatRow(l.pick("Protein", "بروتين"), "${plan.proteinG} ${l.pick("g", "جم")}")
                StatRow(l.pick("Carbs", "كارب"), "${plan.carbsG} ${l.pick("g", "جم")}")
                StatRow(l.pick("Fat", "دهون"), "${plan.fatG} ${l.pick("g", "جم")}")
                StatRow(l.pick("Maintenance", "سعرات الثبات"), "${plan.tdee}")
                if (!plan.maintenance && plan.paceKgWeek > 0) StatRow(l.pick("Pace", "المعدل"), "${fmt1(plan.paceKgWeek)} ${l.pick("kg/week", "كجم/أسبوع")}")
                plan.goalDate?.let { StatRow(l.pick("Expected goal date", "تاريخ الوصول المتوقع"), "${it.dayOfMonth}/${it.monthNumber}/${it.year}") }
            }
        }
        if (plan.under18) item {
            AppCard { Text(l.pick("Under 18: we don't set a weight-loss plan. Talk to a doctor about healthy growth.", "تحت ١٨ سنة: مش بنعمل خطة تخسيس. اتكلم مع دكتور عن النمو الصحي.")) }
        }
        item {
            AppCard {
                StatRow(l.pick("Weight", "الوزن"), "${fmt(p.weightKg)} ${l.pick("kg", "كجم")}")
                StatRow(l.pick("Goal", "الهدف"), "${fmt(p.goalKg)} ${l.pick("kg", "كجم")}")
                StatRow(l.pick("Activity", "الحركة"), l.t(p.activity.label))
            }
        }
        item { OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text(l.pick("Edit my details", "عدّل بياناتي")) } }
    }
}
