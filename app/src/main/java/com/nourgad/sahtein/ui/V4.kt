package com.nourgad.sahtein.ui

import kotlinx.datetime.toJavaLocalDate
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nourgad.sahtein.data.FriendGroup
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.data.WeightEntry
import com.nourgad.sahtein.domain.FastPlan
import com.nourgad.sahtein.domain.Fasting
import com.nourgad.sahtein.domain.Goal
import com.nourgad.sahtein.domain.Motivation
import com.nourgad.sahtein.domain.MotivationFacts
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.Tx
import com.nourgad.sahtein.domain.WeighIn
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter
import kotlin.math.abs

const val PLAY_URL = "https://play.google.com/store/apps/details?id=com.nourgad.sahtein"
const val WHATSAPP_URL = "https://wa.me/201040056434"
const val PORTFOLIO_URL = "https://nourgad.github.io"
const val PRIVACY_URL = "https://nourgad.github.io/portfolio/sahtein/privacy.html"

fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, url, Toast.LENGTH_SHORT).show()
    }
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Google Play in-app review sheet; falls back to the Play Store page. */
fun launchReview(context: Context, onDone: () -> Unit = {}) {
    val activity = context.findActivity()
    if (activity == null) { openUrl(context, PLAY_URL); onDone(); return }
    val manager = com.google.android.play.core.review.ReviewManagerFactory.create(activity)
    manager.requestReviewFlow().addOnCompleteListener { req ->
        if (req.isSuccessful) {
            manager.launchReviewFlow(activity, req.result).addOnCompleteListener { onDone() }
        } else {
            openUrl(context, PLAY_URL)
            onDone()
        }
    }
}

fun shareApp(context: Context, lang: com.nourgad.sahtein.domain.LangCtx) {
    val text = lang.pick(
        "I'm tracking my food and workouts with Sahtein 🍽️💪 Free and in Arabic:\n${com.nourgad.sahtein.domain.StoreLinks.text(false)}",
        "بسجل أكلي وتمريني على صحتين 🍽️💪 مجاني وبالعربي:\n${com.nourgad.sahtein.domain.StoreLinks.text(true)}",
    )
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), lang.t(S.share)))
}

// ---------------------------------------------------------------- Goal forecast

@Composable
fun GoalCard(profile: Profile, weights: List<WeightEntry>, today: Long) {
    val lang = LocalLang.current
    val plan = remember(profile) { profile.plan() }
    val points = remember(weights) { weights.map { WeighIn(it.epochDay, it.kg) } }
    val f = remember(points, profile, today) {
        Goal.forecast(profile.startWeight, profile.currentWeight, profile.goalWeight, points, today, plan.paceKgWeek)
    }
    if (abs(profile.startWeight - profile.goalWeight) < 0.1) return
    AppCard {
        Text("🎯 ${tr(S.goalTitle)}", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { f.progress.toFloat() },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)), drawStopIndicator = {})
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text("${fmt(profile.startWeight)} ${tr(S.kg)}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text("${(f.progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("${fmt(profile.goalWeight)} ${tr(S.kg)}", style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Spacer(Modifier.height(6.dp))
        if (f.reached) {
            Text(tr(S.goalReached), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            return@AppCard
        }
        StatRow(tr(S.goalLeft), "${fmt(Math.round(f.remainingKg * 10) / 10.0)} ${tr(S.kg)}")
        f.trendKgWeek?.let {
            StatRow(tr(S.goalTrend), "${if (it > 0) "+" else ""}${"%.2f".format(it)} ${tr(S.kg)} / ${lang.pick("week", "أسبوع")}")
        }
        if ((f.trendKgWeek ?: 0.0) < -0.9) {
            Text(lang.pick("Your recent weight change is faster than expected. Consider discussing it with a qualified clinician.",
                "تغير وزنك مؤخرًا أسرع من المتوقع. يُفضل مناقشته مع طبيب أو أخصائي تغذية."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!plan.under18) f.eta?.let {
            StatRow(if (f.etaFromTrend) tr(S.goalEta) else tr(S.goalEtaPlan),
                etaLabel(it, lang.arabic))
        }
        if (f.trendKgWeek == null) {
            Text(tr(S.goalNeedWeights), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!plan.under18 && (f.plateau || f.wrongWay) && (f.trendKgWeek ?: 0.0) >= -0.9) {
            Spacer(Modifier.height(8.dp))
            AppCard(color = Amber.copy(alpha = 0.15f)) {
                Text(if (f.plateau) tr(S.plateauTitle) else tr(S.wrongWayTitle), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Goal.plateauTips.forEach { Text("• ${tr(it)}", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

// ---------------------------------------------------------------- Motivation

@Composable
fun MotivationCard(profile: Profile, loggedDays: Set<Long>, yesterdayOnTarget: Boolean, today: Long) {
    val losing = profile.goalWeight < profile.startWeight
    val done = if (losing) profile.startWeight - profile.currentWeight else profile.currentWeight - profile.startWeight
    val reached = profile.goalWeight != profile.startWeight &&
        (if (losing) profile.currentWeight <= profile.goalWeight + 0.05 else profile.currentWeight >= profile.goalWeight - 0.05)
    val msg = Motivation.forDay(today, MotivationFacts(
        streak = com.nourgad.sahtein.data.Stats.streak(loggedDays, today), yesterdayLogged = (today - 1) in loggedDays,
        yesterdayOnTarget = yesterdayOnTarget, kgDone = done.coerceAtLeast(0.0),
        kgLeft = abs(profile.currentWeight - profile.goalWeight), losing = losing, goalReached = reached,
    ))
    AppCard(color = Amber.copy(alpha = 0.12f)) {
        Text(tr(msg.title), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(tr(msg.body), style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------------------------------------------------------- Fasting

@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(30_000); now = System.currentTimeMillis() }
    }
    return now
}

@Composable
fun FastingCard(vm: AppVM, onOpen: () -> Unit) {
    val s = vm.settings.value
    val now = rememberNow()
    val st = Fasting.state(vm.fastStartedAt.value, s.fastHours, now)
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { st.progress }, modifier = Modifier.size(64.dp), strokeWidth = 6.dp,
                    color = if (st.goalReached) Green else MaterialTheme.colorScheme.primary)
                Text(if (st.fasting) Fasting.format(st.elapsedMs) else "⏱️", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${tr(S.fasting)} · ${FastPlan.of(s.fastHours).label}", fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        !st.fasting -> tr(S.fastNotStarted)
                        st.goalReached -> tr(S.fastGoalReached)
                        else -> "${tr(S.fastLeft)} ${Fasting.format(st.remainingMs)} · ${tr(st.stage)}"
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (st.fasting) Button(onClick = { vm.endFast() }) { Text(tr(S.fastEnd)) }
            else Button(onClick = { vm.startFast() }) { Text(tr(S.fastStart)) }
            TextButton(onClick = onOpen) { Text(tr(S.more)) }
        }
    }
}

@Composable
fun FastingScreen(vm: AppVM, padding: PaddingValues) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    val s = vm.settings.value
    val now = rememberNow()
    val st = Fasting.state(vm.fastStartedAt.value, s.fastHours, now)
    val history = vm.fastHistory.value
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { BentoHeader(LocalLang.current.pick("Fasting log", "سجل الصيام"), LocalLang.current.pick("Your recorded sessions", "جلساتك المسجلة")) }
        item {
            AppCard {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { st.progress }, modifier = Modifier.size(180.dp), strokeWidth = 12.dp,
                        color = if (st.goalReached) Green else MaterialTheme.colorScheme.primary)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (st.fasting) Fasting.format(st.elapsedMs) else "0:00", style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold)
                        Text("/ ${s.fastHours}:00", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(if (st.fasting) tr(st.stage) else tr(S.fastNotStarted), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                if (st.fasting) {
                    Button(onClick = { vm.endFast() }, modifier = Modifier.fillMaxWidth()) { Text(tr(S.fastEnd)) }
                } else {
                    Button(onClick = { if (!s.fastingOn) vm.updateSettings { it.copy(fastingOn = true) }; vm.startFast() },
                        modifier = Modifier.fillMaxWidth()) { Text(tr(S.fastStart)) }
                    OutlinedButton(onClick = {
                        val nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
                        pickTime(ctx, s.fastStartMinute) { m ->
                            val back = ((nowMin - m) + 1440) % 1440
                            if (!s.fastingOn) vm.updateSettings { it.copy(fastingOn = true) }
                            vm.startFast(System.currentTimeMillis() - back * 60_000L)
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(tr(S.fastStartedEarlier)) }
                }
            }
        }
        item {
            AppCard {
                Text(tr(S.fastPlan), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Segmented(FastPlan.entries.map { it to it.label }, FastPlan.of(s.fastHours), { p ->
                    vm.updateSettings { it.copy(fastHours = p.fastHours) }
                    com.nourgad.sahtein.notify.Alarms.scheduleFasting(ctx)
                })
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.fastReminder), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { pickTime(ctx, s.fastStartMinute) { m -> vm.updateSettings { it.copy(fastStartMinute = m) } } }) {
                        Text(minuteLabel(s.fastStartMinute))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.fastRemindersOn), Modifier.weight(1f))
                    androidx.compose.material3.Switch(s.fastingOn, { on -> vm.updateSettings { it.copy(fastingOn = on) } })
                }
            }
        }
        if (history.isNotEmpty()) {
            item {
                AppCard {
                    Text(tr(S.fastHistory), fontWeight = FontWeight.SemiBold)
                    val avg = history.take(7).map { it.second }.average()
                    StatRow(lang.pick("Average (last 7)", "المتوسط (آخر ٧)"), "${fmt(Math.round(avg * 10) / 10.0)} ${lang.pick("h", "س")}")
                    StatRow(lang.pick("Goal reached", "وصلت للهدف"), "${history.count { it.second >= s.fastHours }} / ${history.size}")
                    history.take(10).forEach { (end, h) ->
                        val date = java.time.Instant.ofEpochMilli(end).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        StatRow(date.format(DateTimeFormatter.ofPattern("EEE d MMM")),
                            "${if (h >= s.fastHours) "✅" else "⏱️"} ${fmt(Math.round(h * 10) / 10.0)} ${lang.pick("h", "س")}")
                    }
                }
            }
        }
        item {
            Text(tr(S.fastWarning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------- Friends' challenge

@Composable
fun FriendsScreen(vm: AppVM, padding: PaddingValues) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    var name by rememberSaveable { mutableStateOf(vm.nickname.value) }
    var code by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    val groups = vm.groupData.value
    val codes = vm.groupCodes.value
    val busy = vm.friendsBusy.value
    LaunchedEffect(codes) { vm.refreshGroups() }
    val hasName = vm.nickname.value.isNotBlank()

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { BentoHeader(LocalLang.current.pick("Friends & coaching", "الأصدقاء والتدريب"), LocalLang.current.pick("Private sharing and connections", "المشاركة الخاصة والتواصل")) }
        item {
            AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                Text("🏁 ${tr(S.friendsTitle)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(tr(S.friendsHow), style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            AppCard {
                Text(tr(S.nickname), fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it.take(20) }, Modifier.weight(1f), singleLine = true)
                    Button(enabled = name.isNotBlank() && name.trim() != vm.nickname.value, onClick = { vm.setNickname(name) }) { Text(tr(S.save)) }
                }
                Text(tr(S.friendsPrivacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        vm.friendsError.value?.let { err ->
            item {
                Text(
                    when (err) {
                        "not_found" -> tr(S.friendsNotFound)
                        "full" -> tr(S.friendsFull)
                        else -> tr(S.friendsOffline)
                    },
                    color = Red,
                )
            }
        }
        codes.forEach { c ->
            item(key = c) {
                GroupCard(vm, c, groups[c], onShare = {
                    val text = lang.pick(
                        "Join my Sahtein challenge 🏁 Code: $c\nGet the app:\n${com.nourgad.sahtein.domain.StoreLinks.text(false)}",
                        "تعالى نتحدى بعض على صحتين 🏁 الكود: $c\nحمّل التطبيق:\n${com.nourgad.sahtein.domain.StoreLinks.text(true)}",
                    )
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
                        lang.t(S.share)))
                }, onLeave = { vm.leaveGroup(c) })
            }
        }
        if (busy) item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        if (codes.size < 5) {
            item {
                AppCard {
                    Text(tr(S.friendsJoin), fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(code, { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) }, Modifier.weight(1f),
                            singleLine = true, placeholder = { Text("ABC123") })
                        Button(enabled = hasName && code.length == 6 && !busy, onClick = { vm.joinGroup(code); code = "" }) { Text(tr(S.join)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(tr(S.friendsCreate), fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(title, { title = it.take(20) }, Modifier.weight(1f), singleLine = true,
                            placeholder = { Text(lang.pick("Gym crew", "شلة الجيم")) })
                        Button(enabled = hasName && !busy, onClick = { vm.createGroup(title); title = "" }) { Text(tr(S.create)) }
                    }
                    if (!hasName) Text(tr(S.friendsNeedName), style = MaterialTheme.typography.bodySmall, color = Red)
                }
            }
        }
        item {
            AppCard {
                Text(tr(S.friendsPointsTitle), fontWeight = FontWeight.SemiBold)
                listOf(
                    S.ptsLogged to "+5", S.ptsAllMeals to "+5", S.ptsTarget to "+10", S.ptsProtein to "+5", S.ptsWater to "+5", S.ptsWorkout to "+10",
                ).forEach { (t, v) -> StatRow(tr(t), v) }
            }
        }
    }
}

@Composable
private fun GroupCard(vm: AppVM, code: String, g: FriendGroup?, onShare: () -> Unit, onLeave: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    var member by remember { mutableStateOf<com.nourgad.sahtein.data.FriendMember?>(null) }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g?.title?.takeIf { it.isNotBlank() } ?: tr(S.friendsTitle), fontWeight = FontWeight.SemiBold)
                Text("${tr(S.code)}: $code", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onShare) { Text(tr(S.invite)) }
        }
        if (g == null) {
            Text("…")
        } else {
            g.members.forEachIndexed { i, m ->
                val medal = when (i) { 0 -> "🥇"; 1 -> "🥈"; 2 -> "🥉"; else -> "${i + 1}." }
                Row(Modifier.fillMaxWidth().clickable { member = m; vm.loadFeed(code) }.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("$medal  ${m.name}${if (m.me) " (${tr(S.you)})" else ""}  ·  ${tr(S.levelShort)}${m.level}", Modifier.weight(1f),
                        fontWeight = if (m.me) FontWeight.Bold else FontWeight.Normal)
                    if (m.streak > 0) Text("🔥${m.streak}  ", style = MaterialTheme.typography.labelSmall)
                    Text("${m.points}", fontWeight = FontWeight.SemiBold)
                    if (!m.me) CheerButton(vm.cheersApi, code, m.id, m.name)
                }
            }
        }
        GroupFeedSection(vm, code)
        TextButton(onClick = { confirm = true }) { Text(tr(S.leave), color = Red) }
    }
    member?.let { m -> MemberDialog(m, vm.feeds.value[code].orEmpty()) { member = null } }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(tr(S.leave)) },
        text = { Text(tr(S.leaveConfirm)) },
        confirmButton = { Button(onClick = { confirm = false; onLeave() }) { Text(tr(S.leave)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr(S.cancel)) } },
    )
}

// ---------------------------------------------------------------- Rating & contact

@Composable
fun RateCard(vm: AppVM) {
    val ctx = LocalContext.current
    AppCard(color = Purple.copy(alpha = 0.10f)) {
        Text("⭐ ${tr(S.rateTitle)}", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(tr(S.rateBody), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(onClick = { launchReview(ctx) { vm.markRated() } }) { Text(tr(S.rateNow)) }
            TextButton(onClick = { vm.rateLater() }) { Text(tr(S.notNow)) }
        }
    }
}

@Composable
fun ContactCard(onSecret: () -> Unit = {}) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    var taps by remember { mutableStateOf(0) }
    AppCard {
        ContactRow("💬", tr(S.contactWhatsapp)) {
            openUrl(ctx, WHATSAPP_URL + "?text=" + Uri.encode(lang.pick("Hi, about Sahtein app: ", "أهلاً، بخصوص تطبيق صحتين: ")))
        }
        ContactRow("🌐", tr(S.contactPortfolio)) { openUrl(ctx, PORTFOLIO_URL) }
        ContactRow("⭐", tr(S.rateApp)) { launchReview(ctx) }
        ContactRow("📤", tr(S.shareApp)) { shareApp(ctx, lang) }
        ContactRow("🔒", tr(S.privacyPolicy)) { openUrl(ctx, PRIVACY_URL) }
        val version = remember {
            try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (_: Exception) { "" }
        }
        Text("${tr(S.appName)} $version", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp).clickable { taps++; if (taps >= 7) { taps = 0; onSecret() } })
    }
}

@Composable
private fun ContactRow(emoji: String, title: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text("$emoji  $title", Modifier.weight(1f))
        Text("›", style = MaterialTheme.typography.titleLarge)
    }
}

@Suppress("unused")
private fun tx(en: String, ar: String, arF: String = ar) = Tx(en, ar, arF)
