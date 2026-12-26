package com.nourgad.sahtein.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

enum class Tab { TODAY, FOOD, WORKOUTS, PLAN }

/** Deep-link hosts from Qetaatak card: sahtein://calories|workout|plan */
fun tabForDeepLink(host: String?): Tab = when (host) {
    "workout" -> Tab.WORKOUTS
    "plan" -> Tab.PLAN
    else -> Tab.TODAY // calories and anything else
}

private data class LogEntry(val foodId: String, val qty: Double)

@Composable
fun SahteinApp(initialTab: Tab = Tab.TODAY) {
    val store = remember { LocalStore() }
    var arabic by remember { mutableStateOf(store.get("lang") != "en") }
    var profile by remember { mutableStateOf(loadProfile(store)) }
    var tab by remember { mutableStateOf(initialTab) }
    var log by remember { mutableStateOf(loadLog(store)) }

    CompositionLocalProvider(LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) {
                if (profile == null) {
                    Onboarding(arabic, { arabic = it; store.put("lang", if (it) "ar" else "en") }) { p ->
                        profile = p; saveProfile(store, p)
                    }
                } else {
                    val p = profile!!
                    val plan = remember(p) { planFor(p) }
                    Scaffold(
                        topBar = {
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (arabic) "صحتين" else "Sahtein", style = MaterialTheme.typography.headlineMedium)
                                TextButton(onClick = { arabic = !arabic; store.put("lang", if (arabic) "ar" else "en") }) {
                                    Text(if (arabic) "EN" else "عربي")
                                }
                            }
                        },
                        bottomBar = {
                            NavigationBar {
                                listOf(
                                    Tab.TODAY to if (arabic) "النهارده" else "Today",
                                    Tab.FOOD to if (arabic) "الأكل" else "Food",
                                    Tab.WORKOUTS to if (arabic) "التمارين" else "Workouts",
                                    Tab.PLAN to if (arabic) "خطتي" else "My plan",
                                ).forEach { (t, label) ->
                                    NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = {}, label = { Text(label) })
                                }
                            }
                        },
                    ) { pad ->
                        Box(Modifier.padding(pad)) {
                            when (tab) {
                                Tab.TODAY -> Today(arabic, plan, log) { log = emptyList(); saveLog(store, log) }
                                Tab.FOOD -> FoodScreen(arabic) { entry -> log = log + entry; saveLog(store, log) }
                                Tab.WORKOUTS -> Workouts(arabic)
                                Tab.PLAN -> PlanScreen(arabic, p, plan) { profile = null; store.remove("profile") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Onboarding(arabic: Boolean, onLang: (Boolean) -> Unit, onDone: (Profile) -> Unit) {
    var female by remember { mutableStateOf(false) }
    var age by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var goal by remember { mutableStateOf("") }
    var activity by remember { mutableStateOf(ActivityLevel.LIGHT) }
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (arabic) "أهلًا بيك في صحتين" else "Welcome to Sahtein", style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = { onLang(!arabic) }) { Text(if (arabic) "EN" else "عربي") }
            }
            Text(if (arabic) "هنحسب هدف السعرات بتاعك" else "We will calculate your calorie target")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!female, { female = false }, { Text(if (arabic) "رجل" else "Male") })
                FilterChip(female, { female = true }, { Text(if (arabic) "امرأة" else "Female") })
            }
        }
        item { NumField(age, { age = it }, if (arabic) "السن" else "Age") }
        item { NumField(height, { height = it }, if (arabic) "الطول (سم)" else "Height (cm)") }
        item { NumField(weight, { weight = it }, if (arabic) "الوزن (كجم)" else "Weight (kg)") }
        item { NumField(goal, { goal = it }, if (arabic) "الوزن المستهدف (كجم)" else "Goal weight (kg)") }
        items(ActivityLevel.entries) { a ->
            FilterChip(activity == a, { activity = a }, { Text(if (arabic) a.ar else a.en) })
        }
        item {
            val a = age.toIntOrNull(); val h = height.toDoubleOrNull(); val w = weight.toDoubleOrNull(); val g = goal.toDoubleOrNull() ?: w
            Button(
                enabled = a != null && h != null && w != null && g != null,
                onClick = { onDone(Profile(female, a!!, h!!, w!!, g!!, activity)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (arabic) "احسب هدفي" else "Calculate my target") }
        }
    }
}

@Composable
private fun NumField(v: String, on: (String) -> Unit, label: String) {
    OutlinedTextField(v, on, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun Today(arabic: Boolean, plan: Plan, log: List<LogEntry>, onClear: () -> Unit) {
    val eaten = log.sumOf { e -> FoodCatalog.foods.firstOrNull { it.id == e.foodId }?.kcalForUnits(e.qty) ?: 0.0 }
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (arabic) "سعرات النهارده" else "Today's calories", style = MaterialTheme.typography.titleLarge)
                    Text("${eaten.roundToInt()} / ${plan.targetKcal} ${if (arabic) "سعرة" else "kcal"}", style = MaterialTheme.typography.headlineMedium)
                    LinearProgressIndicator(progress = { (eaten / plan.targetKcal).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text(if (arabic) "المتبقي ${(plan.targetKcal - eaten).roundToInt()} سعرة" else "${(plan.targetKcal - eaten).roundToInt()} kcal left")
                    Text(if (arabic) "بروتين ${plan.proteinG}جم • كارب ${plan.carbsG}جم • دهون ${plan.fatG}جم"
                         else "Protein ${plan.proteinG}g • Carbs ${plan.carbsG}g • Fat ${plan.fatG}g")
                }
            }
        }
        if (log.isEmpty()) item { Text(if (arabic) "لسه ما سجلتش أكل النهارده. روح تبويب الأكل." else "Nothing logged yet. Go to the Food tab.") }
        items(log) { e ->
            val f = FoodCatalog.foods.firstOrNull { it.id == e.foodId }
            if (f != null) ListItem(
                headlineContent = { Text(if (arabic) f.ar else f.en) },
                supportingContent = { Text("${e.qty} × ${f.unit}") },
                trailingContent = { Text("${f.kcalForUnits(e.qty).roundToInt()}") },
            )
        }
        if (log.isNotEmpty()) item { OutlinedButton(onClick = onClear) { Text(if (arabic) "امسح تسجيل النهارده" else "Clear today's log") } }
    }
}

@Composable
private fun FoodScreen(arabic: Boolean, onAdd: (LogEntry) -> Unit) {
    var q by remember { mutableStateOf("") }
    var added by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (arabic) "دوّر على أكلك" else "Search food", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(q, { q = it }, label = { Text(if (arabic) "فول، عيش بلدي، فراخ..." else "Foul, baladi bread, chicken...") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        if (added != null) Text(if (arabic) "اتسجل: $added ✅" else "Logged: $added ✅")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FoodCatalog.search(q)) { f ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(if (arabic) f.ar else f.en, style = MaterialTheme.typography.titleMedium)
                            Text("${f.kcalForUnits(1.0).roundToInt()} ${if (arabic) "سعرة" else "kcal"} / ${f.unit} (${f.unitGrams.roundToInt()}g)")
                        }
                        Button(onClick = { onAdd(LogEntry(f.id, 1.0)); added = if (arabic) f.ar else f.en }) {
                            Text(if (arabic) "سجّل" else "Log")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Workouts(arabic: Boolean) {
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(if (arabic) "تمرين النهارده والبرامج" else "Workouts", style = MaterialTheme.typography.titleLarge) }
        items(WorkoutCatalog.workouts) { w ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (arabic) w.ar else w.en, style = MaterialTheme.typography.titleMedium)
                    Text("${w.minutes} ${if (arabic) "دقيقة" else "min"} • ${if (arabic) w.levelAr else w.levelEn}")
                    (if (arabic) w.exercisesAr else w.exercisesEn).forEach { Text("• $it") }
                }
            }
        }
    }
}

@Composable
private fun PlanScreen(arabic: Boolean, p: Profile, plan: Plan, onReset: () -> Unit) {
    val rec = WorkoutCatalog.recommended(p)
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(if (arabic) "خطتي الصحية" else "My health plan", style = MaterialTheme.typography.titleLarge) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (arabic) "هدف السعرات: ${plan.targetKcal} سعرة/يوم" else "Calorie target: ${plan.targetKcal} kcal/day")
                    Text("BMR ${plan.bmr} • TDEE ${plan.tdee}")
                    Text(if (arabic) "بروتين ${plan.proteinG}جم • كارب ${plan.carbsG}جم • دهون ${plan.fatG}جم"
                         else "Protein ${plan.proteinG}g • Carbs ${plan.carbsG}g • Fat ${plan.fatG}g")
                    Text(if (arabic) "الوزن ${p.weightKg} ← الهدف ${p.goalKg} كجم" else "Weight ${p.weightKg} → goal ${p.goalKg} kg")
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (arabic) "البرنامج الموصى بيه" else "Recommended program", style = MaterialTheme.typography.titleMedium)
                    Text(if (arabic) rec.ar else rec.en)
                    (if (arabic) rec.exercisesAr else rec.exercisesEn).forEach { Text("• $it") }
                }
            }
        }
        item { OutlinedButton(onClick = onReset) { Text(if (arabic) "عدّل بياناتي" else "Edit my data") } }
    }
}

// --- tiny persistence (pipe format, no JSON dependency in phase 1) ---
private fun saveProfile(s: LocalStore, p: Profile) =
    s.put("profile", listOf(p.female, p.age, p.heightCm, p.weightKg, p.goalKg, p.activity.name).joinToString("|"))

private fun loadProfile(s: LocalStore): Profile? = try {
    val parts = s.get("profile")?.split("|") ?: return null
    Profile(parts[0].toBoolean(), parts[1].toInt(), parts[2].toDouble(), parts[3].toDouble(), parts[4].toDouble(),
        ActivityLevel.valueOf(parts[5]))
} catch (e: Exception) { null }

private fun saveLog(s: LocalStore, log: List<LogEntry>) =
    s.put("log", log.joinToString(",") { "${it.foodId}:${it.qty}" })

private fun loadLog(s: LocalStore): List<LogEntry> = try {
    s.get("log")?.split(",")?.filter { it.isNotBlank() }?.map {
        val (id, qty) = it.split(":"); LogEntry(id, qty.toDouble())
    } ?: emptyList()
} catch (e: Exception) { emptyList() }
