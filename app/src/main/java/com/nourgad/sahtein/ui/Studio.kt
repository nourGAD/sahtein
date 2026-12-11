package com.nourgad.sahtein.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nourgad.sahtein.domain.ExerciseDb
import com.nourgad.sahtein.domain.FoodDb
import kotlinx.coroutines.launch
import org.json.JSONArray

@Composable
private fun studioPadding(p: PaddingValues) = PaddingValues(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 12.dp, bottom = p.calculateBottomPadding() + 20.dp)

@Composable
fun StudioBanner(onOpen: (String) -> Unit) {
    val lang = LocalLang.current
    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF064B3B), Color(0xFF218969))), RoundedCornerShape(26.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("SAHTEIN  •  STUDIO", color = Color(0xFFA9EBD2), style = MaterialTheme.typography.labelLarge)
        Text(lang.pick("Build healthy habits", "ابني عادات صحية"), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(lang.pick("Your coach, workouts and activity — one place.", "مدربك وتمارينك ونشاطك في مكان واحد."), color = Color.White)
        Button(onClick = { onOpen("studio") }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF064B3B))) {
            Text(lang.pick("Explore Studio", "افتح الاستوديو"))
        }
    }
}

@Composable
fun StudioSettings(vm: AppVM, onOpen: (String) -> Unit) {
    val lang = LocalLang.current
    AppCard {
        Text(lang.pick("Appearance", "الشكل"), fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("system" to lang.pick("System", "النظام"), "light" to lang.pick("Light", "فاتح"), "dark" to lang.pick("Dark", "داكن")).forEach { (mode, label) ->
                FilterChip(selected = vm.themeMode.value == mode, onClick = { vm.setTheme(mode) }, label = { Text(label) })
            }
        }
        TextButton(onClick = { onOpen("studio") }) { Text(lang.pick("Sahtein Studio", "استوديو صحتين")) }
    }
}

@Composable
fun StudioScreen(vm: AppVM, padding: PaddingValues, onOpen: (String) -> Unit) {
    val l = LocalLang.current
    val logs by vm.allLogs.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val days = logs.filter { it.epochDay in (vm.today() - 6)..vm.today() }.map { it.epochDay }.distinct().size
    val workouts = sessions.count { it.epochDay in (vm.today() - 6)..vm.today() }
    var billingOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { billingOpen = vm.ai.billingEnabled() }
    LazyColumn(contentPadding = studioPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(l.pick("Your week", "أسبوعك"), style = MaterialTheme.typography.headlineSmall)
            Text(l.pick("$days logged days · $workouts workouts", "$days أيام تسجيل · $workouts تمارين"))
            Text(l.pick("Celebrate consistency, not perfection.", "المهم الاستمرار، مش الكمال."))
        } }
        items(listOf(
            Triple("coach", l.pick("AI wellness coach", "المدرب الذكي"), l.pick("Meal ideas, recovery and helpful habits", "أفكار وجبات ونوم وعادات مفيدة")),
            Triple("customWorkout", l.pick("My workout builder", "صمم تمرينك"), l.pick("Choose exercises, save plans and review records", "اختار تمارينك واحفظها وتابع أرقامك")),
            Triple("health", l.pick("Health Connect", "ربط الصحة"), l.pick("Optional steps and sleep on supported devices", "الخطوات والنوم (اختياري، على الموبايلات اللي بتدعمه)")),
            Triple("recipes", l.pick("Recipe studio", "استوديو الوصفات"), l.pick("${FoodDb.all.size} foods in the searchable catalog", "${FoodDb.all.size} أكلة في قاعدة البحث")),
            Triple("friends", l.pick("Friends & coaching", "الأصدقاء والتدريب"), l.pick("Private groups and chosen sharing", "مجموعات خاصة ومشاركة اختيارية")),
            Triple("pro", "Sahtein Pro", l.pick("Optional premium membership", "عضوية إضافية (اختيارية)"))
        ).filter { it.first != "pro" || billingOpen }, key = { it.first }) { (route, title, subtitle) ->
            AppCard { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold); Text(subtitle); TextButton(onClick = { onOpen(route) }) { Text(l.pick("Open", "افتح")) } }
        }
        if (vm.me.value?.admin == true) item { AppCard { Text(l.pick("Trainer & admin dashboard", "لوحة المدرب والإدارة")); Button(onClick = { onOpen("admin") }) { Text(l.pick("Open dashboard", "افتح اللوحة")) } } }
    }
}

private val coachCards = mapOf(
    "meals" to ("Build regular, satisfying meals with a variety of foods. For example, try beans, bread, vegetables and yogurt; adjust to appetite and preferences." to "كُل وجبات منتظمة ومشبعة ومتنوعة. جرّب الفول والعيش والخضار والزبادي على حسب شهيتك."),
    "shopping" to ("Plan a grocery list around foods you enjoy: vegetables, fruit, grains, beans, eggs, dairy and other protein foods. Check labels for allergies." to "اعمل قايمة مشتريات من أكل بتحبه: خضار وفاكهة وحبوب وبقوليات وبيض وألبان وبروتين. وبص على الملصق لو عندك حساسية."),
    "recovery" to ("Make time for rest, regular meals and sleep. If you feel unusually tired or have ongoing pain, consider speaking to a healthcare professional." to "خلي فيه وقت للراحة والنوم والأكل في مواعيده. ولو حاسس بتعب مش طبيعي أو ألم مستمر، كلّم دكتور."),
    "strength" to ("Choose movements you can perform comfortably and use controlled technique. Rest between sessions, and stop if you experience pain." to "اختار حركات مريحة واعملها على مهلك. ريّح بين التمارين، ووقّف فورًا لو حسيت بألم."),
    "hydration" to ("Keep water accessible and drink regularly according to thirst and your circumstances. Follow your clinician's advice if you have fluid restrictions." to "خلي الماية جنبك واشرب على طول اليوم حسب عطشك. ولو دكتورك مقلل لك السوايل، امشي على كلامه."),
    "support" to ("Your health comes first. For symptoms, restrictive eating, rapid weight changes or individualized care, speak with a qualified healthcare professional. You deserve adequate food and rest." to "صحتك أهم حاجة. لو عندك أعراض، أو بتقلل أكلك جامد، أو وزنك بيتغير بسرعة، كلّم دكتور أو أخصائي تغذية. إنت تستاهل أكل كفاية وراحة.")
)

@Composable
fun CoachScreen(vm: AppVM, padding: PaddingValues) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var question by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("meals") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    LazyColumn(contentPadding = studioPadding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { AppCard {
            Text(l.pick("Ask the wellness coach", "اسأل المدرب الذكي"), style = MaterialTheme.typography.titleLarge)
            Text(l.pick("Choose a topic offline, or ask AI to select a reviewed wellness card. Your question only is sent to the AI server. No medical advice.", "اختار موضوع من تحت (من غير نت)، أو اسأل والذكاء يختارلك النصيحة المناسبة. سؤالك بس اللي بيتبعت للسيرفر. ده مش بديل عن الدكتور."))
            OutlinedTextField(question, { question = it.take(400) }, Modifier.fillMaxWidth(), label = { Text(l.pick("Your question", "سؤالك")) })
            Button(enabled = question.trim().length >= 2 && !busy && vm.ai.configured, onClick = {
                busy = true; status = ""
                scope.launch {
                    val result = vm.ai.coachTopic(question)
                    if (result != null) { topic = result; status = l.pick("AI-selected topic", "الذكاء اختارلك ده") }
                    else status = l.pick("AI unavailable. Choose an offline topic below.", "الذكاء مش متاح دلوقتي. اختار موضوع من تحت.")
                    busy = false; vm.refreshQuota()
                }
            }) { Text(if (busy) l.pick("Thinking…", "بيفكر…") else l.pick("Ask AI", "اسأل")) }
            if (status.isNotEmpty()) Text(status)
        } }
        items(listOf("meals" to l.pick("Balanced meals", "وجبات متوازنة"), "shopping" to l.pick("Grocery list", "المشتريات"), "recovery" to l.pick("Recovery", "النوم والراحة"), "strength" to l.pick("Strength", "القوة"), "hydration" to l.pick("Hydration", "الماية"), "support" to l.pick("Support", "الدعم"))) { (id, label) ->
            FilterChip(selected = topic == id, onClick = { topic = id; status = "" }, label = { Text(label) })
        }
        item { AppCard(color = MaterialTheme.colorScheme.primaryContainer) { val card = coachCards.getValue(topic); Text(l.pick(card.first, card.second)) } }
    }
}

@Composable
fun CustomWorkoutScreen(vm: AppVM, padding: PaddingValues, onStart: () -> Unit) {
    val l = LocalLang.current
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("sahtein_studio", 0) }
    var title by rememberSaveable { mutableStateOf(prefs.getString("plan_title", "") ?: "") }
    var selected by remember { mutableStateOf(runCatching { val a = JSONArray(prefs.getString("plan_ids", "[]")); (0 until a.length()).map { a.getString(it) }.filter { it in ExerciseDb.byId }.distinct() }.getOrDefault(emptyList())) }
    var query by rememberSaveable { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    val sets by vm.sets.collectAsStateWithLifecycle()
    val results = remember(query, l.arabic) { ExerciseDb.all.filter { l.t(it.name).contains(query.trim(), ignoreCase = true) } }
    LazyColumn(contentPadding = studioPadding(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { AppCard {
            OutlinedTextField(title, { title = it.take(80) }, Modifier.fillMaxWidth(), label = { Text(l.pick("Routine name", "اسم التمرين")) })
            Text(l.pick("${selected.size} exercises selected (max 20)", "اخترت ${selected.size} تمرين (الحد ٢٠)"))
            selected.forEach { id -> ExerciseDb.byId[id]?.let { e -> TextButton(onClick = { selected = selected - id }) { Text("− ${l.t(e.name)}") } } }
            Button(enabled = selected.isNotEmpty(), onClick = {
                prefs.edit().putString("plan_title", title).putString("plan_ids", JSONArray(selected).toString()).apply(); saved = true
            }) { Text(l.pick("Save routine", "احفظ التمرين")) }
            if (saved) Text(l.pick("Routine saved on this device.", "التمرين اتحفظ على الموبايل."))
            if (vm.activeSets.isNotEmpty()) OutlinedButton(onClick = onStart) { Text(l.pick("Resume current workout", "كمّل التمرين الحالي")) }
            else Button(enabled = selected.isNotEmpty() && title.isNotBlank(), onClick = {
                vm.startWorkout(title, selected) { id -> ExerciseDb.byId[id]?.sets ?: 3 }; onStart()
            }) { Text(l.pick("Start routine", "ابدأ التمرين")) }
        } }
        item { OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(l.pick("Search exercises", "ابحث عن تمرين")) }) }
        items(results, key = { it.id }) { e ->
            val record = sets.filter { it.exerciseId == e.id }.maxOfOrNull { it.weightKg }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = e.id in selected, onCheckedChange = { yes -> selected = if (yes && selected.size < 20) selected + e.id else if (!yes) selected - e.id else selected })
                Column(Modifier.weight(1f)) {
                    Text(l.t(e.name), fontWeight = FontWeight.Medium)
                    Text(l.t(e.muscle.label), style = MaterialTheme.typography.bodySmall)
                    if (record != null) Text(l.pick("Best logged weight: $record kg", "أحسن وزن شِلته: $record كجم"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
