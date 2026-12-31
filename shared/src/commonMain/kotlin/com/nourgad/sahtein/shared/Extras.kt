package com.nourgad.sahtein.shared

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.DayFacts
import com.nourgad.sahtein.domain.FastPlan
import com.nourgad.sahtein.domain.Fasting
import com.nourgad.sahtein.domain.FriendPoints
import com.nourgad.sahtein.domain.Goal
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.Motivation
import com.nourgad.sahtein.domain.MotivationFacts
import com.nourgad.sahtein.domain.Plan
import com.nourgad.sahtein.domain.Verdicts
import com.nourgad.sahtein.domain.WeighIn
import com.nourgad.sahtein.domain.fmt1
import com.nourgad.sahtein.ui.*
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.*
import kotlin.math.roundToInt

// ---------- small saved values ----------

internal const val WATER_GOAL = 8

internal class Saved(val store: LocalStore) {
    fun water(day: Long) = store.get("water_$day")?.toIntOrNull() ?: 0
    fun setWater(day: Long, n: Int) = store.put("water_$day", "${n.coerceIn(0, 30)}")
    fun workouts(day: Long) = store.get("wo_$day")?.toIntOrNull() ?: 0
    fun addWorkout(day: Long) = store.put("wo_$day", "${workouts(day) + 1}")
    /** Logged sessions for an exercise, oldest first: day → sets. */
    fun sets(exId: String): List<Pair<Long, List<com.nourgad.sahtein.domain.SetEntry>>> =
        store.get("sets_$exId").orEmpty().split(";").mapNotNull { sess ->
            val (d, rest) = sess.split(":", limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            val day = d.toLongOrNull() ?: return@mapNotNull null
            day to rest.split(",").mapNotNull { r -> r.split("x").takeIf { it.size == 2 }?.let { x ->
                x[0].toIntOrNull()?.let { reps -> com.nourgad.sahtein.domain.SetEntry(reps, x[1].toDoubleOrNull() ?: 0.0) } } }
        }.sortedBy { it.first }
    fun saveSets(exId: String, day: Long, sets: List<com.nourgad.sahtein.domain.SetEntry>) {
        val firstToday = sets(exId).none { it.first == day }
        val list = sets(exId).filter { it.first != day } + (day to sets)
        store.put("sets_$exId", list.takeLast(30).joinToString(";") { (d, ss) -> "$d:" + ss.joinToString(",") { "${it.reps}x${it.weightKg}" } })
        if (firstToday && sets.isNotEmpty()) addWorkout(day)
    }
    /** Exercise id → number of sets logged on [day]. */
    fun setsOn(day: Long): Map<String, Int> = store.keys().filter { it.startsWith("sets_") }.mapNotNull { k ->
        val id = k.removePrefix("sets_"); sets(id).firstOrNull { it.first == day }?.let { id to it.second.size }
    }.toMap()

    fun weights(): List<WeighIn> = store.get("weights").orEmpty().split(";").mapNotNull {
        val p = it.split(":"); if (p.size == 2) p[0].toLongOrNull()?.let { d -> p[1].toDoubleOrNull()?.let { k -> WeighIn(d, k) } } else null
    }.sortedBy { it.epochDay }
    fun addWeight(day: Long, kg: Double) {
        val list = weights().filter { it.epochDay != day } + WeighIn(day, kg)
        store.put("weights", list.sortedBy { it.epochDay }.takeLast(400).joinToString(";") { "${it.epochDay}:${it.kg}" })
    }
}

internal fun dayLabel(day: Long): String = LocalDate.fromEpochDays(day.toInt()).let { "${it.dayOfMonth}/${it.monthNumber}" }

internal fun streakOf(daysWithLogs: Set<Long>, today: Long): Int {
    var d = if (today in daysWithLogs) today else today - 1
    var n = 0
    while (d in daysWithLogs) { n++; d-- }
    return n
}

/** Saturday that starts the current week, as the friends' server expects ("YYYY-MM-DD"). */
internal fun weekKey(today: Long): String {
    val date = LocalDate.fromEpochDays(today.toInt())
    val back = (date.dayOfWeek.ordinal + 1 - 6 + 7) % 7 // Mon=1..Sun=7, Sat=6
    return LocalDate.fromEpochDays((today - back).toInt()).toString()
}

internal fun dayFacts(day: Long, entries: List<LogEntry>, plan: Plan, saved: Saved): DayFacts {
    val mine = entries.filter { it.day == day }
    val kcal = mine.sumOf { it.kcal }
    return DayFacts(
        day = day,
        proteinHit = mine.sumOf { it.p } >= plan.proteinG * 0.9,
        allMealsLogged = mine.size >= 3,
        onTarget = mine.isNotEmpty() && Verdicts.dayOnTarget(kcal, plan.targetKcal, plan.floorKcal),
        waterHit = saved.water(day) >= WATER_GOAL,
        workouts = saved.workouts(day),
        anyLogged = mine.isNotEmpty(),
    )
}

// ---------- Today cards ----------

@Composable
internal fun MotivationCard(today: Long, entries: List<LogEntry>, plan: Plan, startKg: Double, currentKg: Double, goalKg: Double) {
    val l = LocalLang.current
    val y = entries.filter { it.day == today - 1 }
    val losing = goalKg < startKg
    val msg = remember(today, entries.size, currentKg) {
        Motivation.forDay(today, MotivationFacts(
            streak = streakOf(entries.map { it.day }.toSet(), today),
            yesterdayLogged = y.isNotEmpty(),
            yesterdayOnTarget = y.isNotEmpty() && Verdicts.dayOnTarget(y.sumOf { it.kcal }, plan.targetKcal, plan.floorKcal),
            kgDone = if (losing) (startKg - currentKg).coerceAtLeast(0.0) else (currentKg - startKg).coerceAtLeast(0.0),
            kgLeft = kotlin.math.abs(currentKg - goalKg),
            losing = losing,
            goalReached = if (losing) currentKg <= goalKg + 0.05 else currentKg >= goalKg - 0.05,
        ))
    }
    AppCard {
        Text(l.t(msg.title), style = MaterialTheme.typography.titleMedium)
        Text(l.t(msg.body), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun WaterCard(saved: Saved, today: Long) {
    val l = LocalLang.current
    var n by remember(today) { mutableStateOf(saved.water(today)) }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("💧 " + l.pick("Water", "الماية"), style = MaterialTheme.typography.titleMedium)
                Text(l.pick("$n of $WATER_GOAL glasses", "$n من $WATER_GOAL كوبايات"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = { n = (n - 1).coerceAtLeast(0); saved.setWater(today, n) }) { Text("−") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { n += 1; saved.setWater(today, n) }) { Text("+ " + l.pick("glass", "كوباية")) }
        }
        LinearProgressIndicator(progress = { (n / WATER_GOAL.toFloat()).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

@Composable
internal fun WeightGoalCard(saved: Saved, today: Long, startKg: Double, goalKg: Double, plan: Plan, onCurrent: (Double) -> Unit) {
    val l = LocalLang.current
    var weights by remember { mutableStateOf(saved.weights()) }
    var input by remember { mutableStateOf("") }
    val current = weights.lastOrNull()?.kg ?: startKg
    val f = remember(weights) { Goal.forecast(startKg, current, goalKg, weights, today, plan.paceKgWeek) }
    AppCard {
        Text("🎯 " + l.pick("Your goal", "هدفك"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("${fmt(current)} kg now · goal ${fmt(goalKg)} kg", "${fmt(current)} كجم دلوقتي · الهدف ${fmt(goalKg)} كجم"))
        LinearProgressIndicator(progress = { f.progress.toFloat() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        if (f.reached) Text(l.pick("Goal reached! 🎉", "وصلت لهدفك! 🎉"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        else {
            Text(l.pick("${fmt1(f.remainingKg)} kg to go", "فاضل ${fmt1(f.remainingKg)} كجم"))
            f.trendKgWeek?.let { Text(l.pick("Trend: ${fmt1(it)} kg/week", "المعدل: ${fmt1(it)} كجم/أسبوع"), style = MaterialTheme.typography.bodySmall) }
            if (!plan.under18) f.eta?.let {
                Text(l.pick("Expected: ${it.dayOfMonth}/${it.monthNumber}/${it.year}", "متوقع توصل: ${it.dayOfMonth}/${it.monthNumber}/${it.year}"), style = MaterialTheme.typography.bodySmall)
            }
            if (f.plateau) Text(l.pick("Your weight is steady lately: that's normal, keep logging honestly.", "وزنك ثابت الفترة دي: ده طبيعي، كمّل وسجّل بأمانة."), style = MaterialTheme.typography.bodySmall)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            NumberField(l.pick("Today's weight (kg)", "وزن النهارده (كجم)"), input, { input = it }, Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            val kg = input.toDoubleOrNull()
            Button(enabled = kg != null && kg in 30.0..300.0, onClick = {
                saved.addWeight(today, kg!!); weights = saved.weights(); input = ""; onCurrent(kg)
            }) { Text(l.pick("Save", "احفظ")) }
        }
    }
}

@Composable
internal fun FastingCard(store: LocalStore) {
    val l = LocalLang.current
    var started by remember { mutableStateOf(store.get("fast_start")?.toLongOrNull() ?: 0L) }
    var hours by remember { mutableStateOf(store.get("fast_hours")?.toIntOrNull() ?: 16) }
    var now by remember { mutableStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(started) { while (started > 0) { now = Clock.System.now().toEpochMilliseconds(); delay(30_000) } }
    val st = Fasting.state(started, hours, now)
    AppCard {
        Text("⏱️ " + l.pick("Intermittent fasting", "الصيام المتقطع"), style = MaterialTheme.typography.titleMedium)
        if (!st.fasting) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FastPlan.entries.take(4).forEach { p -> FilterChip(hours == p.fastHours, onClick = { hours = p.fastHours; store.put("fast_hours", "$hours") }, label = { Text(p.label) }) }
            }
            Button(onClick = { started = Clock.System.now().toEpochMilliseconds(); now = started; store.put("fast_start", "$started") }, modifier = Modifier.fillMaxWidth()) {
                Text(l.pick("Start fasting now", "ابدأ الصيام دلوقتي"))
            }
        } else {
            Text(Fasting.format(st.elapsedMs), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(if (st.goalReached) l.pick("Goal reached ✅ You can break your fast.", "وصلت للهدف ✅ تقدر تفطر.")
                else l.pick("${Fasting.format(st.remainingMs)} left of $hours h", "فاضل ${Fasting.format(st.remainingMs)} من $hours ساعة"))
            Text(l.t(st.stage), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
            OutlinedButton(onClick = { started = 0; store.remove("fast_start") }, modifier = Modifier.fillMaxWidth()) { Text(l.pick("End fast", "إنهاء الصيام")) }
        }
    }
}

// ---------- reports & backup ----------

internal fun dayReport(day: Long, entries: List<LogEntry>, plan: Plan, saved: Saved, l: LangCtx): String {
    val mine = entries.filter { it.day == day }
    val kcal = mine.sumOf { it.kcal }.roundToInt()
    return buildString {
        appendLine(l.pick("Sahtein — my day ${dayLabel(day)}", "صحتين — يومي ${dayLabel(day)}"))
        appendLine(l.pick("Calories: $kcal / ${plan.targetKcal}", "السعرات: $kcal / ${plan.targetKcal}"))
        appendLine(l.pick("Protein ${mine.sumOf { it.p }.roundToInt()} g · Carbs ${mine.sumOf { it.c }.roundToInt()} g · Fat ${mine.sumOf { it.f }.roundToInt()} g",
            "بروتين ${mine.sumOf { it.p }.roundToInt()} جم · كارب ${mine.sumOf { it.c }.roundToInt()} جم · دهون ${mine.sumOf { it.f }.roundToInt()} جم"))
        appendLine(l.pick("Water: ${saved.water(day)} glasses · Workouts: ${saved.workouts(day)}", "الماية: ${saved.water(day)} كوبايات · التمارين: ${saved.workouts(day)}"))
        if (mine.isNotEmpty()) { appendLine(); mine.forEach { appendLine("• ${it.name(l)} (${it.detail}) — ${it.kcal.roundToInt()}") } }
        appendLine(); append(com.nourgad.sahtein.domain.StoreLinks.text(l.arabic))
    }
}

internal fun periodReport(days: Int, today: Long, entries: List<LogEntry>, plan: Plan, saved: Saved, l: LangCtx): String {
    val range = (today - days + 1)..today
    val logged = range.filter { d -> entries.any { it.day == d } }
    val onTarget = range.count { d -> dayFacts(d, entries, plan, saved).onTarget }
    val avg = if (logged.isEmpty()) 0 else (logged.sumOf { d -> entries.filter { it.day == d }.sumOf { it.kcal } } / logged.size).roundToInt()
    val w = saved.weights().filter { it.epochDay in range }
    return buildString {
        appendLine(l.pick("Sahtein — my last $days days", "صحتين — آخر $days يوم"))
        appendLine(l.pick("Days logged: ${logged.size}/$days · On target: $onTarget", "أيام سجّلت فيها: ${logged.size}/$days · في الهدف: $onTarget"))
        appendLine(l.pick("Average: $avg kcal (target ${plan.targetKcal})", "المتوسط: $avg سعرة (الهدف ${plan.targetKcal})"))
        appendLine(l.pick("Workouts: ${range.sumOf { saved.workouts(it) }}", "التمارين: ${range.sumOf { saved.workouts(it) }}"))
        if (w.size >= 2) appendLine(l.pick("Weight: ${fmt(w.first().kg)} → ${fmt(w.last().kg)} kg", "الوزن: ${fmt(w.first().kg)} ← ${fmt(w.last().kg)} كجم"))
        if (days <= 7) {
            appendLine()
            range.forEach { d -> appendLine("${dayLabel(d)}: ${entries.filter { it.day == d }.sumOf { it.kcal }.roundToInt()}") }
        }
        appendLine(); append(com.nourgad.sahtein.domain.StoreLinks.text(l.arabic))
    }
}

@Composable
internal fun ReportsCard(today: Long, entries: List<LogEntry>, plan: Plan, saved: Saved) {
    val l = LocalLang.current
    AppCard {
        Text("📤 " + l.pick("Share a report", "شارك تقرير"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("Send to WhatsApp, save to Notes or print it.", "ابعته واتساب أو احفظه في الملاحظات أو اطبعه."), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { shareText(dayReport(today, entries, plan, saved, l)) }, Modifier.weight(1f)) { Text(l.pick("Today", "النهارده")) }
            OutlinedButton(onClick = { shareText(periodReport(7, today, entries, plan, saved, l)) }, Modifier.weight(1f)) { Text(l.pick("Week", "الأسبوع")) }
            OutlinedButton(onClick = { shareText(periodReport(30, today, entries, plan, saved, l)) }, Modifier.weight(1f)) { Text(l.pick("Month", "الشهر")) }
        }
        Text(l.pick("As a PDF file:", "كملف PDF:"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { sharePdf("sahtein-week.pdf", reportHtml(l.pick("Weekly report", "تقرير الأسبوع"), periodReport(7, today, entries, plan, saved, l), l)) }, Modifier.weight(1f)) { Text("PDF " + l.pick("Week", "أسبوع")) }
            OutlinedButton(onClick = { sharePdf("sahtein-month.pdf", reportHtml(l.pick("Monthly report", "تقرير الشهر"), periodReport(30, today, entries, plan, saved, l), l)) }, Modifier.weight(1f)) { Text("PDF " + l.pick("Month", "شهر")) }
        }
    }
}

private val backupSkip = setOf("install_id", "acct_token", "acct_name", "acct_email", "acct_backup_at", "review_asked")

internal fun backupJson(store: LocalStore): String = buildJsonObject {
    put("app", "sahtein"); put("version", 1)
    put("data", buildJsonObject { store.keys().filter { it !in backupSkip }.forEach { k -> store.get(k)?.let { put(k, it) } } })
}.toString()

/** Returns true when the text was a Sahtein backup and was restored. */
internal fun restoreBackup(store: LocalStore, text: String): Boolean = try {
    val j = Json.parseToJsonElement(text).jsonObject
    if ((j["app"] as? JsonPrimitive)?.content != "sahtein") false
    else {
        val data = j["data"]!!.jsonObject
        data.forEach { (k, v) -> if (k !in backupSkip) (v as? JsonPrimitive)?.contentOrNull?.let { store.put(k, it) } }
        data.isNotEmpty()
    }
} catch (_: Exception) { false }

@Composable
internal fun BackupCard(store: LocalStore, today: Long, onRestored: () -> Unit) {
    val l = LocalLang.current
    var msg by remember { mutableStateOf<String?>(null) }
    val picker = rememberFilePicker { text ->
        if (text != null) msg = if (restoreBackup(store, text)) { onRestored(); l.pick("Restored ✅", "اترجّعت ✅") }
            else l.pick("That file isn't a Sahtein backup.", "الملف ده مش نسخة احتياطية من صحتين.")
    }
    AppCard {
        Text("🗂️ " + l.pick("Backup", "النسخة الاحتياطية"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("Save a backup to Files or iCloud Drive, and restore it if you reinstall or change phones.",
            "احفظ نسخة في Files أو iCloud Drive، وارجعها لو نزّلت التطبيق تاني أو غيّرت موبايلك."), style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { shareFile("sahtein-backup-${weekKey(today)}.json", backupJson(store)) }, Modifier.weight(1f)) { Text(l.pick("Save backup", "احفظ نسخة")) }
            OutlinedButton(onClick = { picker.pick() }, Modifier.weight(1f)) { Text(l.pick("Restore", "رجّع نسخة")) }
        }
        msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
    }
}

// ---------- friends' challenge ----------

internal data class FriendMember(val name: String, val points: Int, val streak: Int, val me: Boolean, val id: String = "")
internal data class FriendGroup(val code: String, val title: String, val members: List<FriendMember>)

internal class FriendsApi(private val ai: AiApi) {
    val installId: String get() = ai.installId
    private val base = "https://sahtein-ai-599950855353.europe-west1.run.app"
    private val client = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 20_000 }; expectSuccess = false }

    /** null = offline, Result.failure("404"/"409") for not found / full. */
    private suspend fun call(get: Boolean, path: String, body: JsonObject?): Result<FriendGroup>? = try {
        val r = if (get) client.get(base + path) { header("x-install-id", ai.installId) }
        else client.post(base + path) { header("x-install-id", ai.installId); contentType(ContentType.Application.Json); setBody(body.toString()) }
        when (r.status.value) {
            200 -> Result.success(parse(Json.parseToJsonElement(r.bodyAsText()).jsonObject))
            404, 409 -> Result.failure(Exception(r.status.value.toString()))
            else -> null
        }
    } catch (_: Exception) { null }

    suspend fun create(name: String, title: String) = call(false, "/v1/groups", buildJsonObject { put("name", name); put("title", title) })
    suspend fun join(code: String, name: String) = call(false, "/v1/groups/join", buildJsonObject { put("code", code); put("name", name) })
    suspend fun leave(code: String) = call(false, "/v1/groups/leave", buildJsonObject { put("code", code) })
    suspend fun group(code: String, week: String) = call(true, "/v1/groups/$code?week=$week", null)
    suspend fun pushScore(codes: List<String>, week: String, points: Int, streak: Int, name: String) = try {
        client.post("$base/v1/groups/score") {
            header("x-install-id", ai.installId); contentType(ContentType.Application.Json)
            setBody(buildJsonObject {
                put("codes", buildJsonArray { codes.forEach { add(it) } }); put("week", week)
                put("points", points); put("streak", streak); put("name", name)
            }.toString())
        }.status.value == 200
    } catch (_: Exception) { false }

    private fun parse(j: JsonObject): FriendGroup {
        fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
        fun JsonObject.i(k: String) = (this[k] as? JsonPrimitive)?.intOrNull ?: 0
        val members = (j["members"] as? JsonArray).orEmpty().map { it.jsonObject }.map {
            FriendMember(it.s("name"), it.i("points"), it.i("streak"), (it["me"] as? JsonPrimitive)?.booleanOrNull == true, it.s("id"))
        }.sortedByDescending { it.points }
        return FriendGroup(j.s("code"), j.s("title"), members)
    }
}

@Composable
internal fun FriendsScreen(api: FriendsApi, store: LocalStore, today: Long, entries: List<LogEntry>, plan: Plan, saved: Saved) {
    val cheers = remember { CheersApi { api.installId } }
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(store.get("nickname").orEmpty()) }
    var codes by remember { mutableStateOf(store.get("groups").orEmpty().split(",").filter { it.isNotBlank() }) }
    val groups = remember { mutableStateMapOf<String, FriendGroup>() }
    var joinCode by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val week = weekKey(today)
    val weekStart = LocalDate.parse(week).toEpochDays().toLong()
    val points = remember(entries.size, today) { FriendPoints.week((weekStart..today).map { dayFacts(it, entries, plan, saved) }, true) }
    val streak = remember(entries.size, today) { streakOf(entries.map { it.day }.toSet(), today) }

    fun saveCodes(c: List<String>) { codes = c.distinct(); store.put("groups", codes.joinToString(",")) }
    fun errorText(r: Result<FriendGroup>?) = when {
        r == null -> l.pick("No internet, try again.", "مفيش نت، جرّب تاني.")
        r.exceptionOrNull()?.message == "404" -> l.pick("No group with this code.", "مفيش جروب بالكود ده.")
        else -> l.pick("This group is full.", "الجروب ده مليان.")
    }
    suspend fun refresh() {
        if (name.isNotBlank() && codes.isNotEmpty()) api.pushScore(codes, week, points, streak, name)
        codes.forEach { c -> api.group(c, week)?.getOrNull()?.let { groups[c] = it } }
    }
    LaunchedEffect(codes, points) { refresh() }

    androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            BentoHeader(l.pick("Friends' challenge", "تحدي الأصحاب"),
                l.pick("This week you have $points points · streak $streak days", "معاك $points نقطة الأسبوع ده · $streak يوم ورا بعض"))
        }
        item {
            AppCard {
                Text(l.pick("Only your nickname, weekly points and streak are shared. No food or weight.", "بيتشارك اسمك المستعار ونقطك وأيامك ورا بعض بس. مفيش أكل ولا وزن."),
                    style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(name, { name = it.take(20); store.put("nickname", name) }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                    label = { Text(l.pick("Your nickname", "اسمك المستعار")) })
            }
        }
        item {
            AppCard {
                Text(l.pick("Join with a code", "ادخل بكود"), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(joinCode, { joinCode = it.uppercase().take(8) }, Modifier.weight(1f), singleLine = true, placeholder = { Text("ABC123") })
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = !busy && name.isNotBlank() && joinCode.length >= 4, onClick = {
                        busy = true; msg = null
                        scope.launch {
                            val r = api.join(joinCode.trim(), name.trim())
                            r?.getOrNull()?.let { groups[it.code] = it; saveCodes(codes + it.code); joinCode = "" } ?: run { msg = errorText(r) }
                            busy = false
                        }
                    }) { Text(l.pick("Join", "ادخل")) }
                }
                Spacer(Modifier.height(8.dp))
                Text(l.pick("Or start a new group", "أو اعمل جروب جديد"), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(title, { title = it.take(30) }, Modifier.weight(1f), singleLine = true, placeholder = { Text(l.pick("Group name", "اسم الجروب")) })
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = !busy && name.isNotBlank() && title.isNotBlank(), onClick = {
                        busy = true; msg = null
                        scope.launch {
                            val r = api.create(name.trim(), title.trim())
                            r?.getOrNull()?.let { groups[it.code] = it; saveCodes(codes + it.code); title = "" } ?: run { msg = errorText(r) }
                            busy = false
                        }
                    }) { Text(l.pick("Create", "اعمل")) }
                }
                if (name.isBlank()) Text(l.pick("Write a nickname first.", "اكتب اسم مستعار الأول."), style = MaterialTheme.typography.bodySmall)
                msg?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        codes.forEach { c ->
            val g = groups[c]
            item(key = c) {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(g?.title ?: c, style = MaterialTheme.typography.titleMedium)
                            Text(l.pick("Code: $c", "الكود: $c"), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { shareText(l.pick("Join my Sahtein challenge group with code $c\n", "ادخل جروب التحدي بتاعي في صحتين بالكود $c\n") + com.nourgad.sahtein.domain.StoreLinks.text(l.arabic)) }) { Text(l.pick("Invite", "اعزم")) }
                    }
                    g?.members?.forEachIndexed { i, m ->
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(listOf("🥇", "🥈", "🥉").getOrElse(i) { "${i + 1}." }, modifier = Modifier.width(32.dp))
                            Text(m.name + if (m.me) l.pick(" (you)", " (إنت)") else "", Modifier.weight(1f), fontWeight = if (m.me) FontWeight.Bold else FontWeight.Normal)
                            Text("🔥${m.streak}  ${m.points}", fontWeight = FontWeight.SemiBold)
                            if (!m.me) CheerButton(cheers, c, m.id, m.name)
                        }
                    } ?: Text(l.pick("Loading…", "بيحمّل…"), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { scope.launch { api.leave(c); groups.remove(c); saveCodes(codes - c) } }) {
                        Text(l.pick("Leave group", "اخرج من الجروب"), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
internal fun HealthCard(saved: Saved) {
    if (!HealthData.available) return
    val l = LocalLang.current
    var steps by remember { mutableStateOf<Int?>(null) }
    var sleep by remember { mutableStateOf<Int?>(null) }
    var asked by remember { mutableStateOf(false) }
    AppCard {
        Text("❤️ " + l.pick("Apple Health", "Apple Health"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("Read-only: today's steps and last night's sleep. Stays on your phone.", "قراءة بس: خطوات النهارده ونوم امبارح. البيانات بتفضل على موبايلك."),
            style = MaterialTheme.typography.bodySmall)
        if (asked) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                (steps?.toString() ?: "—") to l.pick("steps today", "خطوة النهارده"),
                (sleep?.let { "${it / 60}h ${it % 60}m" } ?: "—") to l.pick("sleep", "نوم"),
            ).forEach { (v, label) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(v, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Text(label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        OutlinedButton(onClick = { HealthData.read { st, sl -> steps = st; sleep = sl; asked = true; saved.store.put("health_on", "1") } }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(if (asked) l.pick("Refresh", "حدّث") else l.pick("Connect Apple Health", "اربط Apple Health"))
        }
        if (asked && steps == null && sleep == null) Text(
            l.pick("No data yet. If you denied access, allow it in Settings › Health › Data Access › Sahtein.", "مفيش بيانات. لو رفضت الإذن، افتحه من الإعدادات › الصحة › الوصول للبيانات › صحتين."),
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun SetLogger(e: com.nourgad.sahtein.domain.Exercise, saved: Saved, today: Long, onSaved: () -> Unit) {
    val l = LocalLang.current
    val history = remember(e.id) { saved.sets(e.id) }
    val last = history.lastOrNull { it.first < today }?.second.orEmpty()
    val todays = history.firstOrNull { it.first == today }?.second.orEmpty()
    val perHand = com.nourgad.sahtein.domain.Progression.isDumbbell(e)
    val n = maxOf(e.sets, todays.size, last.size).coerceIn(1, 8)
    val reps = remember(e.id) { mutableStateListOf<String>().apply { repeat(n) { add(todays.getOrNull(it)?.reps?.toString().orEmpty()) } } }
    val kgs = remember(e.id) { mutableStateListOf<String>().apply { repeat(n) { add(todays.getOrNull(it)?.weightKg?.let(::fmt).orEmpty()) } } }
    var msg by remember { mutableStateOf<String?>(null) }
    val now = reps.indices.mapNotNull { i -> reps[i].toIntOrNull()?.takeIf { it > 0 }?.let { com.nourgad.sahtein.domain.SetEntry(it, kgs[i].toDoubleOrNull() ?: 0.0) } }

    Text("📝 " + l.pick("Log your sets", "سجّل مجموعاتك"), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
    if (last.isNotEmpty()) Text(l.pick("Last time (${dayLabel(history.last { it.first < today }.first)}): ", "آخر مرة (${dayLabel(history.last { it.first < today }.first)}): ") +
        last.joinToString("  ") { "${it.reps}×${fmt(it.weightKg)}" } + if (perHand) l.pick(" kg each hand", " كجم لكل إيد") else "",
        style = MaterialTheme.typography.bodySmall)
    SuggestionLine(e, last)
    reps.indices.forEach { i ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            Text("${i + 1}", Modifier.width(18.dp))
            NumberField(if (perHand) l.pick("kg/hand", "كجم/إيد") else l.pick("kg", "كجم"), kgs[i], { kgs[i] = it }, Modifier.weight(1f))
            Text("×")
            NumberField(l.pick("reps", "عدات"), reps[i], { reps[i] = it.substringBefore('.') }, Modifier.weight(1f))
        }
    }
    TextButton(onClick = { if (reps.size < 8) { reps.add(""); kgs.add(kgs.lastOrNull().orEmpty()) } }) { Text("+ " + l.pick("Add set", "مجموعة كمان")) }
    CompareLine(e, now, last)
    Button(enabled = now.isNotEmpty(), onClick = { saved.saveSets(e.id, today, now); msg = l.pick("Saved ✅", "اتحفظ ✅"); onSaved() }, modifier = Modifier.fillMaxWidth()) {
        Text(l.pick("Save sets", "احفظ المجموعات"))
    }
    msg?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    if (history.size >= 2) {
        Text(l.pick("History (top weight)", "السجل (أعلى وزن)"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
        Text(history.takeLast(6).joinToString("  ·  ") { (d, ss) -> "${dayLabel(d)}: ${fmt(ss.maxOfOrNull { it.weightKg } ?: 0.0)}" }, style = MaterialTheme.typography.bodySmall)
    }
}
