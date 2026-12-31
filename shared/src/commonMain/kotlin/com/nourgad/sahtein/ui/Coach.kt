package com.nourgad.sahtein.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.fmt1
import com.nourgad.sahtein.shared.ClientDetail
import com.nourgad.sahtein.shared.ClientSummary
import com.nourgad.sahtein.shared.CoachApi
import com.nourgad.sahtein.shared.CoachClients
import com.nourgad.sahtein.shared.CoachLink
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

private const val CONTACT_WHATSAPP = "https://wa.me/201040056434"
private fun nowMs() = Clock.System.now().toEpochMilliseconds()
private fun daysAgo(ms: Long) = if (ms <= 0) 999 else ((nowMs() - ms) / 86_400_000L).toInt()

/** The user's side: link to a coach with the code the coach gave them. */
@Composable
fun MyCoachCard(api: CoachApi, onLinkedChanged: (Boolean) -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var coach by remember { mutableStateOf<CoachLink?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { api.me()?.let { coach = it.coach; onLinkedChanged(it.coach != null) }; loaded = true }
    AppCard {
        Text("🧑‍🏫 " + l.pick("My coach", "الكوتش بتاعي"), style = MaterialTheme.typography.titleMedium)
        val c = coach
        if (c != null) {
            Text(l.pick("Linked to ${c.name.ifBlank { c.code }}. Your coach sees your last 7 days (food, weight, workouts) and can message you.",
                "مربوط بـ ${c.name.ifBlank { c.code }}. الكوتش بيشوف آخر ٧ أيام (الأكل والوزن والتمارين) ويقدر يبعتلك رسايل."), style = MaterialTheme.typography.bodySmall)
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch { val (_, err) = api.link(""); busy = false; if (err == null) { coach = null; onLinkedChanged(false) } else msg = l.pick("No connection", "مفيش نت") }
            }) { Text(l.pick("Stop sharing with this coach", "اقفل المشاركة مع الكوتش")) }
        } else if (loaded) {
            Text(l.pick("Working with a trainer or nutritionist? Enter their Sahtein code. They will see your last 7 days (food, weight, workouts) until you stop.",
                "شغال مع كوتش أو أخصائي تغذية؟ اكتب كوده في صحتين. هيشوف آخر ٧ أيام (الأكل والوزن والتمارين) لحد ما تقفل المشاركة."), style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(code, { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(8) }, Modifier.weight(1f), singleLine = true,
                    placeholder = { Text(l.pick("Coach code", "كود الكوتش")) })
                Spacer(Modifier.width(8.dp))
                Button(enabled = code.length == 8 && !busy, onClick = {
                    busy = true; msg = null
                    scope.launch {
                        val (link, err) = api.link(code); busy = false
                        if (link != null) { coach = link; code = ""; onLinkedChanged(true) }
                        else msg = when (err) {
                            "no_coach" -> l.pick("No active coach with this code.", "مفيش كوتش شغال بالكود ده.")
                            "coach_full" -> l.pick("This coach has no free places.", "الكوتش ده مكانه كامل.")
                            else -> l.pick("No connection, try again.", "مفيش نت، جرّب تاني.")
                        }
                    }
                }) { Text(l.pick("Link", "اربط")) }
            }
        }
        msg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

/** The coach's side: all clients, who needs attention, and each client's week. */
@Composable
fun CoachDashboardScreen(api: CoachApi, contentPadding: PaddingValues = PaddingValues(16.dp)) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<CoachClients?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var myCode by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) {
        val (d, e) = api.clients(); data = d; error = e
        if (d == null) myCode = api.me()?.code.orEmpty()
    }
    open?.let { code -> ClientScreen(api, code, contentPadding, onBack = { open = null; tick++ }); return }
    val uri = LocalUriHandler.current
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { BentoHeader(l.pick("Coach dashboard", "لوحة الكوتش"), l.pick("Follow all your clients in one place", "تابع كل عملائك في مكان واحد")) }
        val d = data
        if (d == null) {
            item {
                AppCard {
                    if (error == "not_coach") {
                        Text(l.pick("Are you a trainer or nutritionist?", "إنت كوتش أو أخصائي تغذية؟"), style = MaterialTheme.typography.titleMedium)
                        Text(l.pick("""With a coach plan you get:
• All your clients' food, calories, protein and weight for the last 7 days
• Who is on track and who needs a message
• Messages to each client inside the app, and private notes
Clients join with your code, for free.""", """مع اشتراك الكوتش هتاخد:
• أكل وسعرات وبروتين ووزن كل عملائك آخر ٧ أيام
• مين ماشي كويس ومين محتاج رسالة
• رسايل لكل عميل جوه التطبيق وملاحظات خاصة بيك
والعملاء بيدخلوا بكودك ببلاش."""))
                        if (myCode.isNotBlank()) Text(l.pick("Your code: $myCode", "كودك: $myCode"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                        Button(onClick = { runCatching { uri.openUri("$CONTACT_WHATSAPP?text=" + com.nourgad.sahtein.domain.urlEncode("Sahtein coach plan - code $myCode")) } },
                            modifier = Modifier.padding(top = 6.dp)) { Text(l.pick("Subscribe on WhatsApp", "اشترك على واتساب")) }
                    } else {
                        Text(l.pick("No connection. Pull to retry.", "مفيش نت."))
                        TextButton(onClick = { tick++ }) { Text(l.pick("Retry", "جرّب تاني")) }
                    }
                }
            }
            return@LazyColumn
        }
        item {
            AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                val left = ((d.coachUntil - nowMs()) / 86_400_000L).toInt()
                Text(l.pick("${d.clients.size} clients · plan ends in $left days", "${d.clients.size} عميل · الاشتراك فاضل له $left يوم"), fontWeight = FontWeight.SemiBold)
                val behind = d.clients.count { needsAttention(it) }
                if (behind > 0) Text(l.pick("⚠️ $behind need attention", "⚠️ $behind محتاجين متابعة"))
                Text(l.pick("Clients add you from: My plan/Settings → My coach → your code.", "العملاء بيضيفوك من: الإعدادات/خطتي ← الكوتش بتاعي ← كودك."), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { tick++ }) { Text(l.pick("Refresh", "حدّث")) }
            }
        }
        if (d.clients.isEmpty()) item { Text(l.pick("No clients yet. Share your code with them.", "لسه مفيش عملاء. ابعتلهم كودك."), style = MaterialTheme.typography.bodyMedium) }
        items(d.clients.sortedByDescending { needsAttention(it) }, key = { it.code }) { c ->
            AppCard(Modifier.clickable { open = c.code }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text((if (needsAttention(c)) "⚠️ " else "✅ ") + c.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(syncLabel(c.lastSync, l), style = MaterialTheme.typography.bodySmall)
                }
                Text(l.pick("Logged ${c.daysLogged}/7 · on target ${c.onTarget}/7 · avg ${c.avgKcal}/${c.target} kcal",
                    "سجّل ${c.daysLogged}/٧ · في الهدف ${c.onTarget}/٧ · متوسط ${c.avgKcal}/${c.target} سعرة"), style = MaterialTheme.typography.bodySmall)
                Text(l.pick("Protein ${c.avgProtein}/${c.proteinTarget} g", "بروتين ${c.avgProtein}/${c.proteinTarget} جم") +
                    (if (c.weight > 0) l.pick(" · ${fmt1(c.weight)} kg (${sign(c.weightChange)})", " · ${fmt1(c.weight)} كجم (${sign(c.weightChange)})") else "") +
                    l.pick(" · ${c.workouts} workouts", " · ${c.workouts} تمرين"), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun needsAttention(c: ClientSummary) = daysAgo(c.lastSync) >= 3 || c.daysLogged < 4 || c.onTarget < 3
private fun sign(v: Double) = if (v > 0) "+${fmt1(v)}" else fmt1(v)
private fun syncLabel(ms: Long, l: com.nourgad.sahtein.domain.LangCtx) = when (val d = daysAgo(ms)) {
    0 -> l.pick("today", "النهارده"); 1 -> l.pick("yesterday", "امبارح"); 999 -> "—"; else -> l.pick("$d days ago", "من $d يوم")
}

@Composable
private fun ClientScreen(api: CoachApi, code: String, contentPadding: PaddingValues, onBack: () -> Unit) {
    val l = LocalLang.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<ClientDetail?>(null) }
    var message by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(tick) { detail = api.client(code); note = detail?.summary?.note.orEmpty() }
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { TextButton(onClick = onBack) { Text(l.pick("‹ All clients", "‹ كل العملاء")) } }
        val d = detail ?: run { item { Text(l.pick("Loading…", "بيحمّل…")) }; return@LazyColumn }
        val s = d.summary
        item { BentoHeader(s.name, l.pick("Last sync: ${syncLabel(s.lastSync, l)}", "آخر تحديث: ${syncLabel(s.lastSync, l)}")) }
        item {
            AppCard {
                StatRow(l.pick("Days logged", "أيام سجّل فيها"), "${s.daysLogged}/7")
                StatRow(l.pick("Days on target", "أيام في الهدف"), "${s.onTarget}/7")
                StatRow(l.pick("Average calories", "متوسط السعرات"), "${s.avgKcal} / ${s.target}")
                StatRow(l.pick("Average protein", "متوسط البروتين"), "${s.avgProtein} / ${s.proteinTarget} ${l.pick("g", "جم")}")
                if (s.weight > 0) StatRow(l.pick("Weight", "الوزن"), "${fmt1(s.weight)} (${sign(s.weightChange)})")
                StatRow(l.pick("Workouts", "التمارين"), "${s.workouts}")
            }
        }
        item {
            AppCard {
                Text(l.pick("Message to ${s.name}", "رسالة لـ ${s.name}"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(message, { message = it.take(500) }, Modifier.fillMaxWidth(), minLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    listOf(l.pick("Great week 👏", "أسبوع ممتاز 👏"), l.pick("Don't forget to log 🙏", "متنساش تسجل 🙏"), l.pick("More protein 🍗", "زوّد البروتين 🍗")).forEach { q ->
                        AssistChip(onClick = { message = q }, label = { Text(q, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Button(enabled = message.isNotBlank(), onClick = {
                    scope.launch { status = if (api.send(code, message = message.trim())) { message = ""; tick++; l.pick("Sent ✅", "اتبعت ✅") } else l.pick("Not sent", "ماتبعتش") }
                }) { Text(l.pick("Send", "ابعت")) }
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                d.messages.takeLast(5).reversed().forEach { (t, _) -> Text("• $t", style = MaterialTheme.typography.bodySmall) }
            }
        }
        item {
            AppCard {
                Text(l.pick("Private note (only you see it)", "ملاحظة خاصة (إنت بس اللي بتشوفها)"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(note, { note = it.take(1000) }, Modifier.fillMaxWidth(), minLines = 2)
                TextButton(onClick = { scope.launch { status = if (api.send(code, note = note)) l.pick("Note saved", "الملاحظة اتحفظت") else l.pick("Not saved", "ماتحفظتش") } }) { Text(l.pick("Save note", "احفظ")) }
            }
        }
        items(d.days, key = { it.date }) { day ->
            var expanded by remember { mutableStateOf(false) }
            AppCard(Modifier.clickable { expanded = !expanded }) {
                Row {
                    Text(day.date.takeLast(5).replace('-', '/'), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${day.kcal} / ${day.target}" + if (day.onTarget) " ✅" else "")
                }
                Text(l.pick("Protein ${day.protein}/${day.proteinTarget} g · water ${day.water} ml", "بروتين ${day.protein}/${day.proteinTarget} جم · ماية ${day.water} مل") +
                    (if (day.weight > 0) " · ${fmt1(day.weight)} ${l.pick("kg", "كجم")}" else ""), style = MaterialTheme.typography.bodySmall)
                if (expanded) {
                    day.meals.forEach { m ->
                        Text("${m.slot} — ${m.kcal}", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                        m.items.forEach { (n, k) -> Text("  • $n ($k)", style = MaterialTheme.typography.bodySmall) }
                    }
                    day.workouts.forEach { (n, sets) -> Text("🏋️ $n · $sets ${l.pick("sets", "جولة")}", style = MaterialTheme.typography.bodySmall) }
                    if (day.meals.isEmpty() && day.workouts.isEmpty()) Text(l.pick("Nothing logged", "مفيش تسجيل"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
