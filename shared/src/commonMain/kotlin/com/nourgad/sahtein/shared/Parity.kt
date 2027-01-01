package com.nourgad.sahtein.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.Plan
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
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.*
import kotlin.math.roundToInt

// ---------------- server calls (same endpoints as Android) ----------------

internal data class CoachMsg(val id: String, val text: String, val from: String)
internal data class MeInfo(val code: String, val admin: Boolean, val messages: List<CoachMsg>, val annId: String?, val annAr: String, val annEn: String)
internal data class AdminRow(val code: String, val name: String, val streak: Int, val lastSeen: Long, val aiBonus: Int, val sharing: Boolean)

internal class SocialApi(private val ai: AiApi) {
    private val base = "https://sahtein-ai-599950855353.europe-west1.run.app"
    private val client = HttpClient { install(HttpTimeout) { requestTimeoutMillis = 25_000 }; expectSuccess = false }

    private suspend fun call(method: String, path: String, body: JsonObject? = null): JsonObject? = try {
        val r = if (method == "GET") client.get(base + path) { header("x-install-id", ai.installId) }
        else client.post(base + path) { header("x-install-id", ai.installId); contentType(ContentType.Application.Json); setBody((body ?: JsonObject(emptyMap())).toString()) }
        if (r.status.value in 200..299) r.bodyAsText().let { if (it.isBlank()) JsonObject(emptyMap()) else Json.parseToJsonElement(it).jsonObject } else null
    } catch (_: Exception) { null }

    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun JsonObject.i(k: String) = (this[k] as? JsonPrimitive)?.intOrNull ?: 0
    private fun JsonObject.b(k: String) = (this[k] as? JsonPrimitive)?.booleanOrNull ?: false
    private fun JsonObject.l(k: String) = (this[k] as? JsonPrimitive)?.longOrNull ?: 0L
    private fun JsonObject.arr(k: String) = (this[k] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }

    suspend fun me(): MeInfo? = call("GET", "/v1/me")?.let { j ->
        val a = j["announcement"] as? JsonObject
        MeInfo(j.s("code"), j.b("admin"), j.arr("messages").map { CoachMsg(it.s("id"), it.s("text"), it.s("from")) }, a?.s("id"), a?.s("ar").orEmpty(), a?.s("en").orEmpty())
    }
    suspend fun sync(body: JsonObject) = call("POST", "/v1/me/sync", body) != null
    suspend fun markRead(ids: List<String>) = call("POST", "/v1/me/read", buildJsonObject { put("ids", buildJsonArray { ids.forEach { add(it) } }) }) != null
    suspend fun deleteShared() = call("POST", "/v1/me/delete") != null
    suspend fun claimAdmin(code: String) = call("POST", "/v1/admin/claim", buildJsonObject { put("code", code) }) != null
    suspend fun stats(): JsonObject? = call("GET", "/v1/admin/stats")
    suspend fun accounts(): JsonObject? = call("GET", "/v1/admin/accounts")
    suspend fun users(q: String): List<AdminRow>? = call("GET", "/v1/admin/users?q=" + com.nourgad.sahtein.domain.urlEncode(q))?.arr("users")?.map {
        AdminRow(it.s("code"), it.s("name"), it.i("streak"), it.l("lastSeen"), it.i("aiBonus"), it.b("shareAdmin"))
    }
    suspend fun updateUser(code: String, aiBonus: Int? = null, message: String? = null, coachDays: Int? = null) = call("POST", "/v1/admin/users/$code", buildJsonObject {
        aiBonus?.let { put("aiBonus", it) }; message?.let { put("message", it) }; coachDays?.let { put("coachDays", it) }
    }) != null
    suspend fun announce(ar: String, en: String) = call("POST", "/v1/admin/announce", buildJsonObject { put("ar", ar); put("en", en) }) != null
    /** Lets the AI pick one reviewed coach card; null = AI not available. */
    suspend fun coach(question: String): String? = call("POST", "/v1/coach", buildJsonObject { put("question", question) })?.s("topic")?.ifBlank { null }
}

/** Sends the last 7 days to the server so the coach (and groups) can see them, only with the user's consent. */
internal suspend fun syncShared(api: SocialApi, store: LocalStore, saved: Saved, log: List<LogEntry>, plan: Plan, today: Long) {
    val admin = store.get("share_admin") == "1"; val meals = store.get("share_meals") == "1"
    val full = admin || store.get("coach_linked") == "1" // the server keeps details only for the admin (if allowed) or the linked coach
    val days = (today - 6..today).map { d ->
        val e = log.filter { it.day == d }
        buildJsonObject {
            put("d", LocalDate.fromEpochDays(d.toInt()).toString())
            put("kcal", e.sumOf { it.kcal }.roundToInt()); put("target", plan.targetKcal)
            put("protein", e.sumOf { it.p }.roundToInt()); put("proteinTarget", plan.proteinG)
            put("water", saved.water(d) * 250); put("onTarget", dayFacts(d, log, plan, saved).onTarget)
            put("workouts", buildJsonArray { saved.setsOn(d).forEach { (id, n) -> add(buildJsonObject { put("n", com.nourgad.sahtein.domain.ExerciseDb.byId[id]?.name?.en ?: id); put("sets", n) }) } })
            if (meals || full) put("meals", buildJsonArray { if (e.isNotEmpty()) add(buildJsonObject {
                put("slot", "Day"); put("kcal", e.sumOf { it.kcal }.roundToInt())
                put("items", buildJsonArray { e.take(12).forEach { add(buildJsonObject { put("n", it.nameEn.ifBlank { it.nameAr }); put("k", it.kcal.roundToInt()) }) } })
            }) })
            saved.weights().firstOrNull { it.epochDay == d }?.let { put("weight", it.kg) }
        }
    }
    api.sync(buildJsonObject {
        put("name", store.get("nickname").orEmpty().ifBlank { "Sahtein" }); put("level", 1); put("xp", 0)
        put("streak", streakOf(log.map { it.day }.toSet(), today)); put("shareAdmin", admin); put("shareMeals", meals)
        put("days", JsonArray(days))
    })
}

// ---------------- messages, announcements and sharing ----------------

@Composable
internal fun InboxCard(api: SocialApi, store: LocalStore) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var me by remember { mutableStateOf<MeInfo?>(null) }
    LaunchedEffect(Unit) { me = api.me() }
    val m = me ?: return
    val showAnn = m.annId != null && store.get("ann_seen") != m.annId && (m.annAr.isNotBlank() || m.annEn.isNotBlank())
    if (showAnn) AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Text("📢 " + (if (l.arabic) m.annAr.ifBlank { m.annEn } else m.annEn.ifBlank { m.annAr }))
        TextButton(onClick = { store.put("ann_seen", m.annId!!); me = m.copy(annId = null) }) { Text(l.pick("Got it", "تمام")) }
    }
    if (m.messages.isNotEmpty()) AppCard {
        Text("💬 " + l.pick("Messages", "رسايل ليك"), style = MaterialTheme.typography.titleMedium)
        m.messages.forEach { Text("• ${it.text}", modifier = Modifier.padding(top = 4.dp)) }
        TextButton(onClick = { scope.launch { api.markRead(m.messages.map { it.id }); me = m.copy(messages = emptyList()) } }) { Text(l.pick("Mark as read", "قريتها")) }
    }
}

@Composable
internal fun SharingCard(api: SocialApi, store: LocalStore, onChanged: () -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var admin by remember { mutableStateOf(store.get("share_admin") == "1") }
    var meals by remember { mutableStateOf(store.get("share_meals") == "1") }
    var code by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { code = api.me()?.code.orEmpty() }
    fun save() {
        store.put("share_admin", if (admin) "1" else "0"); store.put("share_meals", if (meals) "1" else "0")
        if (!admin && !meals) scope.launch { api.deleteShared() } else onChanged()
    }
    AppCard {
        Text("🤝 " + l.pick("Share with your coach", "شارك مع الكوتش"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("Off by default. Shared days are kept 180 days and deleted when you turn sharing off.", "مقفول من الأول. الأيام المتشاركة بتتحفظ ١٨٠ يوم وبتتمسح لما تقفل المشاركة."), style = MaterialTheme.typography.bodySmall)
        if (code.isNotBlank()) Text(l.pick("Your code: $code", "كودك: $code"), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(l.pick("Coach can see my days (food, weight)", "الكوتش يشوف أيامي (الأكل والوزن)"), Modifier.weight(1f))
            Switch(admin, onCheckedChange = { admin = it; save() })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(l.pick("Friends in my groups can see my meals", "صحابي في الجروبات يشوفوا وجباتي"), Modifier.weight(1f))
            Switch(meals, onCheckedChange = { meals = it; save() })
        }
    }
}

@Composable
internal fun MoreToolsCard(api: SocialApi, onOpen: (String) -> Unit) {
    val l = LocalLang.current
    var admin by remember { mutableStateOf(false) }
    var taps by remember { mutableStateOf(0) }
    var code by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { admin = api.me()?.admin == true }
    val tools = buildList {
        add("coach" to "🤖 " + l.pick("Smart coach", "المدرب الذكي"))
        add("history" to "📅 " + l.pick("History", "السجل"))
        add("progress" to "📈 " + l.pick("Progress charts", "رسوم التقدم"))
        add("measure" to "📏 " + l.pick("Measurements", "المقاسات"))
        add("supps" to "💊 " + l.pick("Supplements", "المكملات"))
        add("community" to "👥 " + l.pick("Community", "المجتمع"))
        add("guide" to "📖 " + l.pick("Guide & new", "الدليل والجديد"))
        add("coachdash" to "🧑‍🏫 " + l.pick("Coach dashboard", "لوحة الكوتش"))
        add("admin" to "🛠️ " + l.pick("Admin", "الأدمن"))
    }.filter { it.first != "admin" || admin }
    AppCard {
        Text(l.pick("More tools", "أدوات أكتر"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { taps++ })
        if (taps >= 7 && !admin) Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(code, { code = it.trim() }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Admin code") })
            TextButton(onClick = { scope.launch { if (api.claimAdmin(code)) { admin = true; onOpen("admin") } else taps = 0 } }) { Text("OK") }
        }
        tools.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (id, label) -> OutlinedButton(onClick = { onOpen(id) }, Modifier.weight(1f)) { Text(label, maxLines = 1) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ---------------- smart coach ----------------

private val coachCards = mapOf(
    "meals" to ("Build regular, satisfying meals with a variety of foods. For example, try beans, bread, vegetables and yogurt; adjust to appetite and preferences." to "كُل وجبات منتظمة ومشبعة ومتنوعة. جرّب الفول والعيش والخضار والزبادي على حسب شهيتك."),
    "shopping" to ("Plan a grocery list around foods you enjoy: vegetables, fruit, grains, beans, eggs, dairy and other protein foods. Check labels for allergies." to "اعمل قايمة مشتريات من أكل بتحبه: خضار وفاكهة وحبوب وبقوليات وبيض وألبان وبروتين. وبص على الملصق لو عندك حساسية."),
    "recovery" to ("Make time for rest, regular meals and sleep. If you feel unusually tired or have ongoing pain, consider speaking to a healthcare professional." to "خلي فيه وقت للراحة والنوم والأكل في مواعيده. ولو حاسس بتعب مش طبيعي أو ألم مستمر، كلّم دكتور."),
    "strength" to ("Choose movements you can perform comfortably and use controlled technique. Rest between sessions, and stop if you experience pain." to "اختار حركات مريحة واعملها على مهلك. ريّح بين التمارين، ووقّف فورًا لو حسيت بألم."),
    "hydration" to ("Keep water accessible and drink regularly according to thirst and your circumstances. Follow your clinician's advice if you have fluid restrictions." to "خلي الماية جنبك واشرب على طول اليوم حسب عطشك. ولو دكتورك مقلل لك السوايل، امشي على كلامه."),
    "support" to ("Your health comes first. For symptoms, restrictive eating, rapid weight changes or individualized care, speak with a qualified healthcare professional. You deserve adequate food and rest." to "صحتك أهم حاجة. لو عندك أعراض، أو بتقلل أكلك جامد، أو وزنك بيتغير بسرعة، كلّم دكتور أو أخصائي تغذية. إنت تستاهل أكل كفاية وراحة."),
)

@Composable
internal fun CoachScreenIos(api: SocialApi) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf("meals") }
    var q by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(l.pick("AI wellness coach", "المدرب الذكي"), l.pick("Your daily companion", "رفيقك كل يوم")) }
        item {
            Text(l.pick("Choose a topic offline, or ask and the AI picks a reviewed card. Only your question is sent. Not medical advice.",
                "اختار موضوع من تحت (من غير نت)، أو اسأل والذكاء يختارلك النصيحة المناسبة. سؤالك بس اللي بيتبعت. ده مش بديل عن الدكتور."), style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(q, { q = it.take(400) }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text(l.pick("Your question", "سؤالك")) })
            Button(enabled = !busy && q.trim().length >= 2, onClick = {
                busy = true; status = null
                scope.launch {
                    val t = api.coach(q.trim()); busy = false
                    if (t != null && t in coachCards) { topic = t; status = l.pick("AI-selected topic", "الذكاء اختارلك ده") }
                    else status = l.pick("AI unavailable. Choose a topic below.", "الذكاء مش متاح دلوقتي. اختار موضوع من تحت.")
                }
            }, modifier = Modifier.padding(top = 6.dp)) { Text(if (busy) l.pick("Thinking…", "بيفكر…") else l.pick("Ask AI", "اسأل")) }
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        item {
            val topics = listOf("meals" to l.pick("Balanced meals", "وجبات متوازنة"), "shopping" to l.pick("Grocery list", "المشتريات"),
                "recovery" to l.pick("Recovery", "النوم والراحة"), "strength" to l.pick("Strength", "القوة"), "hydration" to l.pick("Hydration", "الماية"), "support" to l.pick("Support", "الدعم"))
            topics.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { (id, label) -> FilterChip(topic == id, onClick = { topic = id }, label = { Text(label) }) } }
            }
        }
        item { AppCard(color = MaterialTheme.colorScheme.primaryContainer) { val c = coachCards.getValue(topic); Text(if (l.arabic) c.second else c.first) } }
    }
}

// ---------------- history and progress ----------------

@Composable
internal fun HistoryScreenIos(log: List<LogEntry>, plan: Plan, saved: Saved, today: Long) {
    val l = LocalLang.current
    var open by remember { mutableStateOf<Long?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { BentoHeader(l.pick("History", "السجل"), l.pick("Your last 60 days", "آخر ٦٠ يوم")) }
        items((0 until 60).map { today - it }) { d ->
            val e = log.filter { it.day == d }
            val kcal = e.sumOf { it.kcal }.roundToInt()
            val on = e.isNotEmpty() && dayFacts(d, log, plan, saved).onTarget
            AppCard(Modifier.clickable { open = if (open == d) null else d }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text((if (d == today) l.pick("Today", "النهارده") else dayLabel(d)), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(if (e.isEmpty()) "—" else "$kcal / ${plan.targetKcal}" + if (on) "  ✅" else "", color = if (on) Green else MaterialTheme.colorScheme.onSurface)
                }
                if (open == d) {
                    e.forEach { Text("• ${it.name(l)} (${it.detail}) — ${it.kcal.roundToInt()}", style = MaterialTheme.typography.bodySmall) }
                    if (e.isNotEmpty()) MealMacros(e.sumOf { it.kcal }, e.sumOf { it.p }, e.sumOf { it.c }, e.sumOf { it.f })
                    Text(l.pick("Water ${saved.water(d)} · Exercises ${saved.workouts(d)}", "ماية ${saved.water(d)} · تمارين ${saved.workouts(d)}"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun LineChart(values: List<Double>, color: Color, modifier: Modifier = Modifier.fillMaxWidth().height(160.dp)) {
    if (values.size < 2) return
    val min = values.min(); val max = values.max(); val span = (max - min).takeIf { it > 0 } ?: 1.0
    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    Canvas(modifier) {
        val stepX = size.width / (values.size - 1)
        repeat(4) { i -> val y = size.height * i / 3; drawLine(grid, Offset(0f, y), Offset(size.width, y)) }
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX; val y = (size.height - ((v - min) / span * size.height * 0.85 + size.height * 0.075)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(color, 4.dp.toPx(), Offset(x, y))
        }
        drawPath(path, color, style = Stroke(3.dp.toPx()))
    }
}

@Composable
private fun BarChart(values: List<Double>, target: Double, modifier: Modifier = Modifier.fillMaxWidth().height(160.dp)) {
    val accent = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
    val max = (values.maxOrNull() ?: 0.0).coerceAtLeast(target * 1.2).coerceAtLeast(1.0)
    Canvas(modifier) {
        val w = size.width / values.size
        values.forEachIndexed { i, v ->
            val h = (v / max * size.height).toFloat()
            drawRect(if (v > target * 1.1) Red else accent, Offset(i * w + w * 0.15f, size.height - h), Size(w * 0.7f, h))
        }
        val ty = (size.height - target / max * size.height).toFloat()
        drawLine(line, Offset(0f, ty), Offset(size.width, ty), strokeWidth = 2.dp.toPx())
    }
}

@Composable
internal fun ProgressScreenIos(log: List<LogEntry>, plan: Plan, saved: Saved, today: Long, startKg: Double) {
    val l = LocalLang.current
    val weights = saved.weights()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(l.pick("Progress", "التقدم"), l.pick("Weight and calories over time", "الوزن والسعرات مع الوقت")) }
        item {
            AppCard {
                Text(l.pick("Weight", "الوزن"), style = MaterialTheme.typography.titleMedium)
                val ws = (listOf(startKg) + weights.map { it.kg }).takeLast(30)
                if (ws.size >= 2) {
                    LineChart(ws, MaterialTheme.colorScheme.primary)
                    Text(l.pick("Start ${fmt(startKg)} → now ${fmt(ws.last())} kg (${fmt1(ws.last() - startKg)})", "البداية ${fmt(startKg)} ← دلوقتي ${fmt(ws.last())} كجم (${fmt1(ws.last() - startKg)})"),
                        style = MaterialTheme.typography.bodySmall)
                } else Text(l.pick("Log your weight on the home screen to see the chart.", "سجّل وزنك من الرئيسية عشان الرسم يظهر."), style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            AppCard {
                Text(l.pick("Calories (last 14 days)", "السعرات (آخر ١٤ يوم)"), style = MaterialTheme.typography.titleMedium)
                val days = (today - 13..today).toList()
                BarChart(days.map { d -> log.filter { it.day == d }.sumOf { it.kcal } }, plan.targetKcal.toDouble())
                Text(l.pick("Line = your target · red = more than 10% over", "الخط = هدفك · الأحمر = أكتر من ١٠٪ فوق الهدف"), style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            val on = (today - 29..today).count { dayFacts(it, log, plan, saved).onTarget }
            val logged = (today - 29..today).count { d -> log.any { it.day == d } }
            AppCard {
                Text(l.pick("Last 30 days", "آخر ٣٠ يوم"), style = MaterialTheme.typography.titleMedium)
                StatRow(l.pick("Days logged", "أيام سجّلت فيها"), "$logged")
                StatRow(l.pick("Days on target", "أيام في الهدف"), "$on")
                StatRow(l.pick("Exercises done", "تمارين خلصتها"), "${(today - 29..today).sumOf { saved.workouts(it) }}")
            }
        }
    }
}

// ---------------- measurements and supplements ----------------

@Composable
internal fun MeasurementsScreenIos(store: LocalStore, today: Long) {
    val l = LocalLang.current
    val parts = listOf("waist" to l.pick("Waist", "الوسط"), "chest" to l.pick("Chest", "الصدر"), "hips" to l.pick("Hips", "الأرداف"), "arm" to l.pick("Arm", "الدراع"), "thigh" to l.pick("Thigh", "الفخذ"))
    fun history(k: String) = store.get("meas_$k").orEmpty().split(";").mapNotNull { e -> e.split(":").takeIf { it.size == 2 }?.let { it[0].toLongOrNull()?.let { d -> it[1].toDoubleOrNull()?.let { v -> d to v } } } }
    val inputs = remember { mutableStateMapOf<String, String>() }
    var tick by remember { mutableStateOf(0) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(l.pick("Body measurements", "مقاسات الجسم"), l.pick("Track inches lost, not just kilos", "تابع السنتيمترات مش الكيلوهات بس")) }
        items(parts) { (k, label) ->
            key(tick) {
                val h = history(k)
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(label, fontWeight = FontWeight.SemiBold)
                            Text(h.lastOrNull()?.let { (d, v) -> "${fmt(v)} cm · ${dayLabel(d)}" + (h.firstOrNull()?.let { f -> if (h.size > 1) "  (${fmt1(v - f.second)})" else "" } ?: "") }
                                ?: l.pick("No entries yet", "لسه مفيش قياس"), style = MaterialTheme.typography.bodySmall)
                        }
                        NumberField(l.pick("cm", "سم"), inputs[k].orEmpty(), { inputs[k] = it }, Modifier.width(100.dp))
                        TextButton(enabled = (inputs[k]?.toDoubleOrNull() ?: 0.0) in 10.0..300.0, onClick = {
                            val v = inputs[k]!!.toDouble()
                            store.put("meas_$k", (h.filter { it.first != today } + (today to v)).takeLast(100).joinToString(";") { "${it.first}:${it.second}" })
                            inputs[k] = ""; tick++
                        }) { Text(l.pick("Save", "احفظ")) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SupplementsScreenIos(store: LocalStore, today: Long) {
    val l = LocalLang.current
    var list by remember { mutableStateOf(store.get("supps").orEmpty().split("|").filter { it.isNotBlank() }) }
    var newName by remember { mutableStateOf("") }
    var taken by remember { mutableStateOf(store.get("supps_$today").orEmpty().split("|").filter { it.isNotBlank() }.toSet()) }
    fun saveList(v: List<String>) { list = v; store.put("supps", v.joinToString("|")) }
    fun saveTaken(v: Set<String>) { taken = v; store.put("supps_$today", v.joinToString("|")) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(l.pick("Supplements", "المكملات"), l.pick("Creatine, protein, vitamins…", "كرياتين، بروتين، فيتامينات…")) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newName, { newName = it.take(30) }, Modifier.weight(1f), singleLine = true, placeholder = { Text(l.pick("e.g. Creatine 5 g", "مثلاً كرياتين ٥ جم")) })
                Spacer(Modifier.width(8.dp))
                Button(enabled = newName.isNotBlank() && "|" !in newName, onClick = { saveList(list + newName.trim()); newName = "" }) { Text(l.pick("Add", "ضيف")) }
            }
        }
        items(list) { s ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(s in taken, onCheckedChange = { saveTaken(if (it) taken + s else taken - s) })
                    Text(s, Modifier.weight(1f))
                    TextButton(onClick = { saveList(list - s) }) { Text("✕") }
                }
            }
        }
        if (list.isNotEmpty()) item {
            Text(l.pick("Ticked ${taken.size} of ${list.size} today. Ask a doctor or pharmacist before starting a supplement.", "علّمت ${taken.size} من ${list.size} النهارده. اسأل دكتور أو صيدلي قبل ما تبدأ أي مكمّل."), style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ---------------- admin ----------------

@Composable
internal fun AdminScreenIos(api: SocialApi, onCommunity: () -> Unit = {}, onRemoteConfig: () -> Unit = {}) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var stats by remember { mutableStateOf<JsonObject?>(null) }
    var accounts by remember { mutableStateOf<JsonObject?>(null) }
    var users by remember { mutableStateOf<List<AdminRow>>(emptyList()) }
    var q by remember { mutableStateOf("") }
    var annAr by remember { mutableStateOf("") }; var annEn by remember { mutableStateOf("") }
    var msgFor by remember { mutableStateOf<AdminRow?>(null) }
    var msg by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    suspend fun load() { stats = api.stats(); accounts = api.accounts(); users = api.users(q).orEmpty() }
    LaunchedEffect(Unit) { load() }
    fun JsonObject.n(k: String) = (this[k] as? JsonPrimitive)?.intOrNull ?: 0
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(l.pick("Admin", "لوحة الأدمن"), l.pick("Users, AI limits and messages", "المستخدمين وحدود الذكاء والرسايل")) }
        item { OutlinedButton(onClick = onCommunity, modifier = Modifier.fillMaxWidth()) { Text("👥 " + l.pick("Community review (reports)", "مراجعة المجتمع (البلاغات)")) } }
        item { Button(onClick = onRemoteConfig, modifier = Modifier.fillMaxWidth()) { Text("🎉 " + l.pick("Seasons, banners & social links", "المناسبات والبانرات ولينكات السوشيال")) } }
        item {
            AppCard {
                val s = stats
                if (s == null) Text(l.pick("Loading… (or not an admin)", "بيحمّل… (أو مش أدمن)")) else {
                    StatRow(l.pick("Users", "المستخدمين"), "${s.n("users")}")
                    StatRow(l.pick("Active today / 7 / 30 days", "نشطين النهارده / ٧ / ٣٠ يوم"), "${s.n("active1")} / ${s.n("active7")} / ${s.n("active30")}")
                    StatRow(l.pick("New this week", "جداد الأسبوع ده"), "${s.n("new7")}")
                    val bp = s["byPlatform"] as? JsonObject
                    StatRow(l.pick("Android / iPhone", "أندرويد / آيفون"), "${bp?.n("android") ?: 0} / ${bp?.n("ios") ?: 0}")
                    StatRow(l.pick("AI today", "الذكاء النهارده"), "${s.n("aiToday")} / ${s.n("aiDailyLimit")}")
                    StatRow(l.pick("Sharing with coach", "مشاركين مع الكوتش"), "${s.n("sharing")}")
                    accounts?.let { a -> StatRow(l.pick("Signed-in accounts", "الحسابات المسجّلة"), "${a.n("total")}") }
                }
                TextButton(onClick = { scope.launch { load() } }) { Text(l.pick("Refresh", "حدّث")) }
            }
        }
        accounts?.let { a ->
            item {
                AppCard {
                    Text(l.pick("Recent accounts", "آخر الحسابات"), style = MaterialTheme.typography.titleMedium)
                    (a["accounts"] as? JsonArray).orEmpty().take(30).mapNotNull { it as? JsonObject }.forEach { x ->
                        fun s(k: String) = (x[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
                        Text("• ${s("name").ifBlank { "—" }} · ${s("email")} · ${s("platform")}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            AppCard {
                Text(l.pick("Announcement to everyone", "إعلان لكل المستخدمين"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(annAr, { annAr = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("عربي") })
                OutlinedTextField(annEn, { annEn = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("English") })
                Button(enabled = annAr.isNotBlank() || annEn.isNotBlank(), onClick = { scope.launch { note = if (api.announce(annAr, annEn)) l.pick("Sent ✅", "اتبعت ✅") else l.pick("Failed", "ماتبعتش") } }) {
                    Text(l.pick("Publish", "انشر"))
                }
                note?.let { Text(it) }
            }
        }
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(l.pick("Search name or code", "دوّر بالاسم أو الكود")) },
                trailingIcon = { TextButton(onClick = { scope.launch { users = api.users(q).orEmpty() } }) { Text(l.pick("Go", "دوّر")) } })
        }
        items(users, key = { it.code }) { u ->
            AppCard {
                Text("${u.name.ifBlank { "—" }} · ${u.code}" + if (u.sharing) " · 🤝" else "", fontWeight = FontWeight.SemiBold)
                Text(l.pick("Streak ${u.streak} · AI bonus ${u.aiBonus}", "أيام ورا بعض ${u.streak} · زيادة الذكاء ${u.aiBonus}"), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { scope.launch { if (api.updateUser(u.code, aiBonus = u.aiBonus + 5)) users = api.users(q).orEmpty() } }) { Text("+5 AI") }
                    OutlinedButton(enabled = u.aiBonus > 0, onClick = { scope.launch { if (api.updateUser(u.code, aiBonus = 0)) users = api.users(q).orEmpty() } }) { Text(l.pick("Reset", "صفّر")) }
                    Button(onClick = { msgFor = u; msg = "" }) { Text(l.pick("Message", "رسالة")) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("🧑‍🏫", Modifier.align(Alignment.CenterVertically))
                    listOf(30, 90, 365).forEach { days -> OutlinedButton(onClick = { scope.launch { note = if (api.updateUser(u.code, coachDays = days)) "✅ ${u.name}: $days" else "❌" } }) { Text("$days") } }
                    TextButton(onClick = { scope.launch { note = if (api.updateUser(u.code, coachDays = 0)) "✅" else "❌" } }) { Text(l.pick("End", "إنهاء")) }
                }
            }
        }
    }
    msgFor?.let { u ->
        AlertDialog(onDismissRequest = { msgFor = null }, title = { Text(l.pick("Message to ${u.name}", "رسالة لـ ${u.name}")) },
            text = { OutlinedTextField(msg, { msg = it.take(500) }, Modifier.fillMaxWidth(), minLines = 3) },
            confirmButton = { Button(enabled = msg.isNotBlank(), onClick = { scope.launch { api.updateUser(u.code, message = msg); msgFor = null } }) { Text(l.pick("Send", "ابعت")) } },
            dismissButton = { TextButton(onClick = { msgFor = null }) { Text(l.pick("Cancel", "إلغاء")) } })
    }
}

// ---------------- PDF report ----------------

internal fun reportHtml(title: String, body: String, l: LangCtx): String {
    val dir = if (l.arabic) "rtl" else "ltr"
    val lines = body.lines().joinToString("") { line ->
        val esc = line.replace("&", "&amp;").replace("<", "&lt;")
        if (line.startsWith("•")) "<li>${esc.removePrefix("•").trim()}</li>" else if (line.isBlank()) "<br/>" else "<p>$esc</p>"
    }
    return "<html dir=\"$dir\"><body style=\"font-family:-apple-system,Helvetica;font-size:13px;color:#111;padding:24px\">" +
        "<h1 style=\"color:#2f7d32\">$title</h1>$lines<hr/><p style=\"color:#777;font-size:11px\">Sahtein · صحتين</p></body></html>"
}
