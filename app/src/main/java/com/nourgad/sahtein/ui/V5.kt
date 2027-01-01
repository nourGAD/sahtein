package com.nourgad.sahtein.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.data.FeedMeal
import com.nourgad.sahtein.data.FriendMember
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.slotName
import java.text.DateFormat
import java.util.Date

/** Food names are stored as "arabic|english". */
fun pickName(n: String, arabic: Boolean): String {
    val parts = n.split('|')
    return if (arabic) parts.first() else parts.getOrElse(1) { parts.first() }
}

// ---------------------------------------------------------------- Settings: sharing

@Composable
fun SharingCard(vm: AppVM) {
    val ctx = LocalContext.current
    var ask by remember { mutableStateOf<String?>(null) } // "admin" or "meals"
    val code = vm.me.value?.code
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🧑‍⚕️ ${tr(S.shareCoach)}", fontWeight = FontWeight.SemiBold)
                Text(tr(S.shareCoachSub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(vm.shareAdmin.value, { on -> if (on) ask = "admin" else vm.setSharing(false, vm.shareMeals.value) })
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🍽️ ${tr(S.shareGroups)}", fontWeight = FontWeight.SemiBold)
                Text(tr(S.shareGroupsSub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(vm.shareMeals.value, { on -> if (on) ask = "meals" else vm.setSharing(vm.shareAdmin.value, false) })
        }
        Spacer(Modifier.height(8.dp))
        Text(tr(S.shareNote), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (code != null) {
            Spacer(Modifier.height(6.dp))
            Text("${tr(S.yourCode)}: $code", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable {
                    val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                    Toast.makeText(ctx, code, Toast.LENGTH_SHORT).show()
                })
        }
    }
    ask?.let { which ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(if (which == "admin") tr(S.shareCoach) else tr(S.shareGroups)) },
            text = { Text(if (which == "admin") tr(S.shareCoachConsent) else tr(S.shareGroupsConsent)) },
            confirmButton = {
                Button(onClick = {
                    if (which == "admin") vm.setSharing(true, vm.shareMeals.value) else vm.setSharing(vm.shareAdmin.value, true)
                    ask = null
                }) { Text(tr(S.agree)) }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text(tr(S.cancel)) } },
        )
    }
}

// ---------------------------------------------------------------- Today: announcement & coach messages

@Composable
fun AnnouncementCard(vm: AppVM) {
    val lang = LocalLang.current
    val a = vm.me.value?.announcement ?: return
    if (a.id == vm.seenAnnouncement.value) return
    AppCard(color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(verticalAlignment = Alignment.Top) {
            Text("📣 ${if (lang.arabic) a.ar else a.en}", Modifier.weight(1f))
            TextButton(onClick = { vm.dismissAnnouncement(a.id) }) { Text("✕") }
        }
    }
}

@Composable
fun CoachMessagesCard(vm: AppVM) {
    val msgs = vm.me.value?.messages.orEmpty()
    if (msgs.isEmpty()) return
    AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Text("💬 " + LocalLang.current.pick("Messages for you", "رسايل ليك"), fontWeight = FontWeight.SemiBold)
        msgs.forEach { m ->
            Spacer(Modifier.height(6.dp))
            Text(m.text)
            Text("— ${m.from}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { vm.readMessages() }) { Text(tr(S.gotIt)) }
    }
}

// ---------------------------------------------------------------- Friends: profile & meals feed

@Composable
fun MemberDialog(m: FriendMember, feed: List<FeedMeal>, onDismiss: () -> Unit) {
    val lang = LocalLang.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${m.name}${if (m.me) " (${tr(S.you)})" else ""}") },
        text = {
            Column {
                StatRow(tr(S.level), "${m.level}")
                StatRow(tr(S.streak), "🔥 ${m.streak}")
                StatRow(tr(S.weekPoints), "${m.points}")
                StatRow(tr(S.onTargetDays7), "${m.onTarget7} / 7")
                StatRow(tr(S.workouts7), "${m.workouts7}")
                Spacer(Modifier.height(8.dp))
                val mine = feed.filter { it.name == m.name }
                if (!m.sharesMeals) {
                    Text(tr(S.mealsHidden), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (mine.isEmpty()) {
                    Text(tr(S.noMealsYet), style = MaterialTheme.typography.bodySmall)
                } else {
                    mine.take(6).forEach { FeedMealRow(it, lang, showName = false) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr(S.close)) } },
    )
}

@Composable
fun FeedMealRow(f: FeedMeal, lang: LangCtx, showName: Boolean = true) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row {
            Text(
                (if (showName) "${f.name}${if (f.me) " (${lang.t(S.you)})" else ""} · " else "") + slotName(f.slot, lang),
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
            )
            Text("${f.kcal} ${lang.t(S.kcal)}", style = MaterialTheme.typography.labelMedium)
        }
        Text(f.items.joinToString(" · ") { pickName(it.first, lang.arabic) },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(f.day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun GroupFeedSection(vm: AppVM, code: String) {
    val lang = LocalLang.current
    val feed = vm.feeds.value[code]
    var open by rememberSaveable(code) { mutableStateOf(false) }
    TextButton(onClick = { open = !open; if (open) vm.loadFeed(code) }) {
        Text(if (open) "▲ ${tr(S.groupMeals)}" else "▼ ${tr(S.groupMeals)}")
    }
    if (open) {
        when {
            feed == null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            feed.isEmpty() -> Text(tr(S.groupMealsEmpty), style = MaterialTheme.typography.bodySmall)
            else -> feed.take(20).forEach { FeedMealRow(it, lang) }
        }
        if (!vm.shareMeals.value) {
            Text(tr(S.shareYourMealsHint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

// ---------------------------------------------------------------- Admin

@Composable
fun AdminClaimDialog(vm: AppVM, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🛡️ ${tr(S.adminPanel)}") },
        text = { OutlinedTextField(code, { code = it }, singleLine = true, label = { Text(tr(S.adminCode)) }) },
        confirmButton = {
            Button(enabled = code.length >= 8 && !busy, onClick = {
                busy = true
                vm.claimAdmin(code) { ok ->
                    busy = false
                    Toast.makeText(ctx, if (ok) "✅" else "❌", Toast.LENGTH_SHORT).show()
                    if (ok) onDismiss()
                }
            }) { Text(tr(S.confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(S.cancel)) } },
    )
}

@Composable
fun AdminScreen(vm: AppVM, padding: PaddingValues, onUser: (String) -> Unit, onRemoteConfig: () -> Unit = {}, onCommunity: () -> Unit = {}) {
    val ctx = LocalContext.current
    var q by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("all") }
    var ar by rememberSaveable { mutableStateOf("") }
    var en by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.loadAdmin() }
    val st = vm.adminStats.value
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { BentoHeader(LocalLang.current.pick("Admin dashboard", "لوحة الإدارة"), LocalLang.current.pick("Users and app management", "المستخدمين وإدارة التطبيق")) }
        item { androidx.compose.material3.OutlinedButton(onClick = onCommunity, modifier = Modifier.fillMaxWidth()) { Text("👥 " + LocalLang.current.pick("Community review (reports)", "مراجعة المجتمع (البلاغات)")) } }
        item { androidx.compose.material3.Button(onClick = onRemoteConfig, modifier = Modifier.fillMaxWidth()) { Text("🎉 " + LocalLang.current.pick("Seasons, banners & social links", "المناسبات والبانرات ولينكات السوشيال")) } }
        item {
            AppCard {
                Text("📊 ${tr(S.adminStats)}", fontWeight = FontWeight.SemiBold)
                if (st == null) {
                    if (vm.adminBusy.value) CircularProgressIndicator() else Text(tr(S.friendsOffline))
                } else {
                    val ll = LocalLang.current
                    StatRow(tr(S.adminUsers), "${st.users}")
                    StatRow(tr(S.adminActive1), "${st.active1}")
                    StatRow(tr(S.adminActive7), "${st.active7}")
                    StatRow(ll.pick("Active in 30 days", "نشطين آخر ٣٠ يوم"), "${st.active30}")
                    StatRow(ll.pick("New this week", "جداد الأسبوع ده"), "${st.new7}")
                    StatRow(ll.pick("Android / iPhone (30 days)", "أندرويد / آيفون (٣٠ يوم)"), "${st.android} / ${st.ios}")
                    StatRow(ll.pick("Using Arabic", "بيستخدموا العربي"), "${st.arabic}")
                    st.versions.forEach { (v, n) -> StatRow(ll.pick("Version $v", "نسخة $v"), "$n") }
                    StatRow(tr(S.adminSharing), "${st.sharing}")
                    StatRow(tr(S.adminAiToday), "${st.aiToday} / ${st.aiDailyLimit}")
                    StatRow(tr(S.adminAdmins), "${st.admins}")
                    val l = LocalLang.current
                    val usage = if (st.aiDailyLimit > 0) (st.aiToday.toFloat() / st.aiDailyLimit).coerceIn(0f, 1f) else 0f
                    Spacer(Modifier.height(8.dp))
                    Text(l.pick("AI capacity", "استهلاك الذكاء النهارده"))
                    androidx.compose.material3.LinearProgressIndicator(progress = { usage }, modifier = Modifier.fillMaxWidth())
                    Text(l.pick("Active in last 7 days: ${st.active7} / ${st.users}", "نشطين آخر ٧ أيام: ${st.active7} / ${st.users}"))
                    TextButton(onClick = { vm.loadAdmin(q) }) { Text(l.pick("Refresh dashboard", "حدّث اللوحة")) }
                    val actx = androidx.compose.ui.platform.LocalContext.current
                    var accts by remember { mutableStateOf<Pair<Int, List<List<String>>>?>(null) }
                    LaunchedEffect(Unit) { accts = com.nourgad.sahtein.data.SocialClient(actx).accounts() }
                    accts?.let { (total, list) ->
                        Spacer(Modifier.height(6.dp))
                        Text(l.pick("Signed-in accounts: $total", "الحسابات المسجّلة: $total"), fontWeight = FontWeight.SemiBold)
                        list.take(50).forEach { a ->
                            val ago = ((System.currentTimeMillis() - (a[4].toLongOrNull() ?: 0)) / 86_400_000L).toInt()
                            Text("• ${a[0].ifBlank { "—" }} · ${a[1]} · ${a[3]} · " + l.pick("${ago}d ago", "من $ago يوم"), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (st.topFoods.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(tr(S.adminTopFoods), fontWeight = FontWeight.SemiBold)
                        st.topFoods.forEach { (n, c) -> StatRow(n, "×$c") }
                    }
                }
            }
        }
        item {
            AppCard {
                Text("📣 ${tr(S.adminAnnounce)}", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(ar, { ar = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("عربي") })
                OutlinedTextField(en, { en = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("English") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Button(enabled = ar.isNotBlank() || en.isNotBlank(), onClick = {
                        vm.announce(ar, en) { ok -> Toast.makeText(ctx, if (ok) "✅" else "❌", Toast.LENGTH_SHORT).show() }
                    }) { Text(tr(S.send)) }
                    OutlinedButton(onClick = {
                        vm.announce("", "") { ok -> Toast.makeText(ctx, if (ok) "✅" else "❌", Toast.LENGTH_SHORT).show() }
                    }) { Text(tr(S.adminClearAnnounce)) }
                }
            }
        }
        item {
            OutlinedTextField(q, { q = it; vm.searchUsers(it) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(tr(S.adminSearch)) })
        }
        item {
            val l = LocalLang.current
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all" to l.pick("All", "الكل"), "sharing" to l.pick("Sharing", "مشاركين"), "admins" to l.pick("Admins", "إدارة")).forEach { (value, name) ->
                    androidx.compose.material3.FilterChip(selected = filter == value, onClick = { filter = value }, label = { Text(name) })
                }
            }
        }
        items(vm.adminUsers.value.filter { when (filter) { "sharing" -> it.shareAdmin; "admins" -> it.admin; else -> true } }, key = { it.code }) { u ->
            AppCard(modifier = Modifier.clickable { onUser(u.code) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${if (u.admin) "🛡️ " else ""}${u.name}", fontWeight = FontWeight.SemiBold)
                        Text("${u.code} · ${tr(S.level)} ${u.level} · 🔥${u.streak}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (u.shareAdmin) Text("🧑‍⚕️", style = MaterialTheme.typography.labelMedium)
                        if (u.aiBonus > 0) Text("✨+${u.aiBonus}", style = MaterialTheme.typography.labelSmall)
                        Text(ago(u.lastSeen), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

private fun ago(ms: Long): String =
    if (ms <= 0) "—" else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ms))

@Composable
fun AdminUserScreen(vm: AppVM, code: String, padding: PaddingValues) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    LaunchedEffect(code) { vm.loadAdminUser(code) }
    val d = vm.adminUser.value
    var bonus by remember(d?.user?.aiBonus) { mutableIntStateOf(d?.user?.aiBonus ?: 0) }
    var msg by rememberSaveable { mutableStateOf("") }
    if (d == null || d.user.code != code) {
        Box(Modifier.fillMaxWidth().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { BentoHeader(LocalLang.current.pick("User dashboard", "لوحة المستخدم"), LocalLang.current.pick("User details", "تفاصيل المستخدم")) }
        item {
            AppCard {
                Text("${if (d.user.admin) "🛡️ " else ""}${d.user.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StatRow(tr(S.yourCode), d.user.code)
                StatRow(tr(S.level), "${d.user.level}")
                StatRow(tr(S.streak), "🔥 ${d.user.streak}")
                StatRow(tr(S.adminLastSeen), ago(d.user.lastSeen))
                StatRow(tr(S.shareCoach), if (d.user.shareAdmin) "✅" else "—")
                StatRow(tr(S.shareGroups), if (d.user.shareMeals) "✅" else "—")
            }
        }
        item {
            AppCard {
                Text("✨ ${tr(S.adminAiLimit)}: ${d.aiLimit}", fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { bonus = (bonus - 1).coerceAtLeast(0) }) { Text("−") }
                    Text("+$bonus", fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { bonus = (bonus + 1).coerceAtMost(200) }) { Text("+") }
                    OutlinedButton(onClick = { bonus = (bonus + 10).coerceAtMost(200) }) { Text("+10") }
                    Spacer(Modifier.width(4.dp))
                    Button(enabled = bonus != d.user.aiBonus, onClick = {
                        vm.updateAdminUser(code, aiBonus = bonus) { ok -> Toast.makeText(ctx, if (ok) "✅" else "❌", Toast.LENGTH_SHORT).show() }
                    }) { Text(tr(S.save)) }
                }
                Text(tr(S.adminAiLimitNote), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🛡️ ${tr(S.adminMakeAdmin)}", Modifier.weight(1f))
                    Switch(d.user.admin, { on -> vm.updateAdminUser(code, admin = on) })
                }
                // Coach plan (paid outside the app for now): days from today; 0 ends it.
                Text("🧑‍🏫 " + LocalLang.current.pick("Coach plan", "اشتراك الكوتش"), Modifier.padding(top = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 90, 365).forEach { days ->
                        OutlinedButton(onClick = { vm.updateAdminUser(code, coachDays = days) { ok -> Toast.makeText(ctx, if (ok) "✅ $days" else "❌", Toast.LENGTH_SHORT).show() } }) { Text("$days") }
                    }
                    TextButton(onClick = { vm.updateAdminUser(code, coachDays = 0) { ok -> Toast.makeText(ctx, if (ok) "✅" else "❌", Toast.LENGTH_SHORT).show() } }) { Text(LocalLang.current.pick("End", "إنهاء")) }
                }
            }
        }
        item {
            AppCard {
                Text("💬 ${tr(S.adminSendMessage)}", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(msg, { msg = it.take(500) }, Modifier.fillMaxWidth(), minLines = 2)
                Button(enabled = msg.isNotBlank(), modifier = Modifier.padding(top = 6.dp), onClick = {
                    vm.updateAdminUser(code, message = msg) { ok ->
                        Toast.makeText(ctx, if (ok) "✅" else "❌", Toast.LENGTH_SHORT).show()
                        if (ok) msg = ""
                    }
                }) { Text(tr(S.send)) }
                d.messages.takeLast(5).reversed().forEach {
                    Text("${if (it.text.isNotBlank()) "• " else ""}${it.text}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (!d.user.shareAdmin) {
            item { Text(tr(S.adminNotShared), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(d.days, key = { it.day }) { day ->
                AppCard {
                    Row {
                        Text(day.day, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(if (day.onTarget) "🎯" else "", style = MaterialTheme.typography.labelLarge)
                    }
                    StatRow(tr(S.kcal), "${day.kcal} / ${day.target}")
                    StatRow(tr(S.protein), "${day.protein} / ${day.proteinTarget} ${tr(S.g)}")
                    StatRow(tr(S.water), "${day.water} ml")
                    day.weight?.let { StatRow(tr(S.weight), "$it ${tr(S.kg)}") }
                    day.workouts.forEach { (n, sets) -> StatRow("🏋️ $n", "$sets ${tr(S.sets)}") }
                    day.meals.forEach { FeedMealRow(it, lang, showName = false) }
                }
            }
        }
    }
}
