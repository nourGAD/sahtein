package com.nourgad.sahtein.ui

import androidx.compose.runtime.collectAsState
import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nourgad.sahtein.data.FoodLog
import com.nourgad.sahtein.data.MealSlot
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.data.Stats
import com.nourgad.sahtein.data.WorkoutSession
import com.nourgad.sahtein.data.dayTarget
import com.nourgad.sahtein.data.displayName
import com.nourgad.sahtein.data.info
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.Plan
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.slotName
import com.nourgad.sahtein.domain.Units
import com.nourgad.sahtein.domain.Verdicts
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    vm: AppVM, profile: Profile, padding: PaddingValues, onLog: (Long) -> Unit, onQuick: (Int) -> Unit, onSummary: () -> Unit,
    onOpen: (String) -> Unit, onFeature: (String) -> Unit = {},
) {
    val slots by vm.slots.collectAsStateWithLifecycle()
    val allLogs by vm.allLogs.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val lang = LocalLang.current
    val today = vm.today()
    val plan = remember(profile) { profile.plan() }
    val logs = allLogs.filter { it.epochDay == today }
    val todaySessions = sessions.filter { it.epochDay == today }
    val target = dayTarget(plan, profile, todaySessions.sumOf { it.kcal })
    val stats = remember(allLogs, slots, sessions, profile) { Stats.allDays(allLogs, slots, plan, profile, sessions) }
    val streak = Stats.streak(stats.filter { it.slotsLogged > 0 }.map { it.day }.toSet(), today)
    val waterForXp by vm.water.collectAsStateWithLifecycle()
    val bonusXp = remember(allLogs, slots, sessions, profile, waterForXp, vm.settings.value) {
        ChallengeCalc.totalXp(allLogs, slots, profile, sessions, waterForXp, vm.settings.value)
    }
    val xp = stats.sumOf { it.xp } + bonusXp
    val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
    val next = slots.firstOrNull { s -> s.minuteOfDay > nowMin && logs.none { it.slotId == s.id } }
    val settings = vm.settings.value
    val water by vm.water.collectAsStateWithLifecycle()
    val supplements by vm.supplements.collectAsStateWithLifecycle()
    val suppLogs by vm.supplementLogs.collectAsStateWithLifecycle()
    @Suppress("UNUSED_VARIABLE") val tick = vm.suggestionTick.value
    val suggestion = pendingSuggestion(settings) { vm.suggestionHidden(it) }
    val ideaSlot = slots.firstOrNull { s -> logs.none { it.slotId == s.id } && s.minuteOfDay >= nowMin - 60 }
    val ideaBudget = ideaSlot?.let {
        com.nourgad.sahtein.domain.Verdicts.budgetFor(it.info(), slots.map { s -> s.info() }, logs.map { l -> l.info(lang.arabic) }, target)
    } ?: 0.0
    val ideas = remember(ideaSlot?.id, ideaBudget.roundToInt()) {
        if (ideaSlot == null) emptyList()
        else com.nourgad.sahtein.domain.MealIdeas.suggest(ideaBudget, plan.proteinG - logs.sumOf { it.protein })
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMM", if (lang.arabic) java.util.Locale.forLanguageTag("ar-EG") else java.util.Locale.ENGLISH)), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(tr(S.hello), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Pill("🔥 $streak", Amber)
                    Spacer(Modifier.height(4.dp))
                    Pill("⭐ ${tr(S.levelLbl)} ${Stats.level(xp)}", Purple)
                }
            }
        }
        item {
            val logsNow by vm.allLogs.collectAsState()
            val sessionsNow by vm.sessions.collectAsState()
            val state = remember(logsNow, sessionsNow) { vm.avatarState() }
            var female by remember { mutableStateOf(vm.avatarFemale()) }
            var photoB64 by remember { mutableStateOf(vm.avatarPhoto()) }
            val photo = remember(photoB64) { photoB64?.let { com.nourgad.sahtein.shared.decodeBase64Image(it) } }
            val picker = com.nourgad.sahtein.shared.rememberPhotoPicker { b -> if (b != null) { photoB64 = b; vm.setAvatarPhoto(b) } }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AvatarCard(female, state, onGender = { female = it; vm.setAvatarFemale(it) }, photo = photo,
                    onPhoto = { picker.pick(false) }, onRemovePhoto = { photoB64 = null; vm.setAvatarPhoto(null) })
                OutlinedButton(onClick = { onOpen("community") }, modifier = Modifier.fillMaxWidth()) {
                    Text("👥 " + LocalLang.current.pick("Community: share and cheer each other on", "المجتمع: شارك وشجّع غيرك"))
                }
            }
        }
        item {
            val remote by rememberRemoteConfig(vm.configApi)
            var dismissed by remember { mutableStateOf(vm.seasonDismissed) }
            SeasonalCard(LocalDate.now().toString(), remote, dismissed, onDismiss = { vm.seasonDismissed = it; dismissed = it }, onAction = onFeature)
        }
        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            var seen by remember { mutableStateOf(com.nourgad.sahtein.data.Prefs.guideSeen(ctx)) }
            if (seen != GUIDE_VERSION) WhatsNewCard(
                onOpen = { com.nourgad.sahtein.data.Prefs.setGuideSeen(ctx, GUIDE_VERSION); seen = GUIDE_VERSION; onOpen("guide") },
                onDismiss = { com.nourgad.sahtein.data.Prefs.setGuideSeen(ctx, GUIDE_VERSION); seen = GUIDE_VERSION })
        }
        item { BentoCoach { onOpen("coach") } }
        item {
            HomeGoalCard(
                logs.sumOf { it.kcal }.roundToInt(), target,
                logs.sumOf { it.protein }, plan.proteinG, logs.sumOf { it.carbs }, plan.carbsG, logs.sumOf { it.fat }, plan.fatG,
                onAddMeal = { onQuick(1) },
            )
            if (next != null) {
                val mins = next.minuteOfDay - nowMin
                Text(
                    lang.pick("Next: ${next.name} in ${mins / 60}h ${mins % 60}m", "الجاية: ${next.name} بعد ${mins / 60} س ${mins % 60} د"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        item {
            ActivityCard(null, todaySessions.sumOf { it.kcal }.roundToInt(), todaySessions.size)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BentoTile(lang.pick("Meal plan", "خطة الأسبوع"), lang.pick("7 days + shopping list", "٧ أيام + قايمة مشتريات"), Icons.Default.CalendarMonth, Modifier.weight(1f)) { onOpen("mealplan") }
                BentoTile(lang.pick("My recipes", "وصفاتي"), lang.pick("Calories per plate", "سعرات الطبق"), Icons.Default.Restaurant, Modifier.weight(1f), alternate = true) { onOpen("recipes") }
            }
        }
        item {
            Button(onClick = { onQuick(0) }, modifier = Modifier.fillMaxWidth().height(58.dp), shape = MaterialTheme.shapes.large) {
                Icon(Icons.Default.CameraAlt, null)
                Spacer(Modifier.width(10.dp))
                Text(lang.pick("Scan a meal", "صوّر وجبتك"), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction("🎙️", tr(S.sayIt), Modifier.weight(1f)) { onQuick(2) }
                QuickAction("🔍", tr(S.find), Modifier.weight(1f)) { onQuick(1) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BentoTile(lang.pick("Training", "التمرين"), lang.pick("Plans & muscles", "خطط وعضلات"), Icons.Default.FitnessCenter, Modifier.weight(1f)) { onOpen("workouts") }
                BentoTile(lang.pick("Health", "الصحة"), lang.pick("Steps & sleep", "خطوات ونوم"), Icons.Default.Favorite, Modifier.weight(1f), alternate = true) { onOpen("health") }
            }
        }
        item {
            val ctx = LocalContext.current
            var rOn by remember { mutableStateOf(com.nourgad.sahtein.data.Prefs.ramadanOn(ctx)) }
            var rCity by remember { mutableStateOf(com.nourgad.sahtein.data.Prefs.ramadanCity(ctx)) }
            if (ramadanCardVisible(today, rOn)) RamadanCard(today, rOn, rCity, target,
                onToggle = { rOn = it; com.nourgad.sahtein.data.Prefs.setRamadan(ctx, it, rCity); vm.rescheduleAlarms() },
                onCity = { rCity = it; com.nourgad.sahtein.data.Prefs.setRamadan(ctx, rOn, it); vm.rescheduleAlarms() })
        }
        item { StudioBanner(onOpen) }
        item { AnnouncementCard(vm) }
        item { CoachMessagesCard(vm) }
        val loggedDays = stats.filter { it.slotsLogged > 0 }.map { it.day }.toSet()
        if (settings.motivationOn) item {
            MotivationCard(profile, loggedDays, stats.firstOrNull { it.day == today - 1 }?.onTarget == true, today)
        }
        if (settings.fastingOn || vm.fastStartedAt.value > 0) item { FastingCard(vm, onOpen = { onOpen("fasting") }) }
        if (vm.showRateCard(loggedDays.size)) item { RateCard(vm) }
        item {
            var shareOpen by remember { mutableStateOf(false) }
            androidx.compose.material3.OutlinedButton(onClick = { shareOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text("📤 ${tr(S.shareMyDay)}")
            }
            if (shareOpen) ShareReportDialog(vm, profile, java.time.LocalDate.ofEpochDay(today), ReportKind.DAY) { shareOpen = false }
        }
        if (suggestion != null) item {
            SuggestionCard(suggestion, onTurnOn = {
                when (suggestion) {
                    com.nourgad.sahtein.data.Extra.SUPPLEMENTS -> { vm.turnOn(suggestion); onOpen("supplements") }
                    com.nourgad.sahtein.data.Extra.MEASUREMENTS -> { vm.turnOn(suggestion); onOpen("measurements") }
                    com.nourgad.sahtein.data.Extra.RAMADAN -> onOpen("settings")
                    com.nourgad.sahtein.data.Extra.FASTING -> { vm.turnOn(suggestion); onOpen("fasting") }
                    else -> vm.turnOn(suggestion)
                }
            }, onNotNow = { vm.snoozeSuggestion(suggestion) })
        }
        if (settings.waterOn) item {
            WaterCard(waterToday(water, today), com.nourgad.sahtein.data.waterTarget(settings, profile.currentWeight), settings,
                onAdd = { vm.addWater(it) }, onOpen = { onOpen("water") })
        }
        if (settings.supplementsOn) item {
            SupplementsCard(supplements, takenToday(suppLogs, today), onToggle = { id, on -> vm.toggleSupplement(id, on) },
                onManage = { onOpen("supplements") })
        }
        if (ideaSlot != null && ideas.isNotEmpty()) item {
            IdeasCard(slotName(ideaSlot.name, lang), ideaBudget.roundToInt(), ideas, onLog = { vm.logIdea(today, ideaSlot.id, it) })
        }
        items(slots.size) { i ->
            MealCard(slots[i], slots, logs, target, plan, lang, onAdd = { onLog(slots[i].id) }, onDelete = { vm.deleteLog(it) },
                emoji = mealEmoji(i, slots.size))
        }
        item { OtherLogsCard(orphanLogs(logs, slots), lang, onDelete = { vm.deleteLog(it) }) }
        if (settings.tipsOn) item { TipCard(today) }
        if (todaySessions.isNotEmpty()) item {
            AppCard {
                Text("🏋️ ${tr(S.workoutsDone)}", fontWeight = FontWeight.SemiBold)
                todaySessions.forEach { StatRow(it.title, "${it.minutes} min · ${it.kcal.roundToInt()} ${tr(S.kcal)} ${tr(S.burned)}") }
            }
        }
        item {
            Button(onClick = onSummary, modifier = Modifier.fillMaxWidth()) { Text(tr(S.closeDay)) }
        }
    }
}

@Composable
fun MealCard(
    slot: MealSlot, slots: List<MealSlot>, logs: List<FoodLog>, target: Int, plan: Plan, lang: LangCtx,
    onAdd: () -> Unit, onDelete: (FoodLog) -> Unit, emoji: String = "🍽️",
) {
    val mine = logs.filter { it.slotId == slot.id }
    val verdict = Verdicts.verdict(slot.info(), slots.map { it.info() }, logs.map { it.info(lang.arabic) }, target, plan.proteinG)
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$emoji ${slotName(slot.name, lang)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${minuteLabel(slot.minuteOfDay)} · ${tr(S.budget)} ${verdict.budget} ${tr(S.kcal)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalIconButton(onClick = onAdd) { Icon(Icons.Default.Add, contentDescription = tr(S.add)) }
        }
        if (mine.isEmpty()) {
            Text(tr(S.notLogged), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Spacer(Modifier.height(6.dp))
            mine.forEach { LogRow(it, lang, onDelete) }
            MealMacros(mine.sumOf { it.kcal }, mine.sumOf { it.protein }, mine.sumOf { it.carbs }, mine.sumOf { it.fat })
            Spacer(Modifier.height(8.dp))
            VerdictView(verdict)
        }
    }
}

@Composable
fun LogRow(log: FoodLog, lang: LangCtx, onDelete: ((FoodLog) -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(log.displayName(lang.arabic), style = MaterialTheme.typography.bodyMedium)
            Text((if (log.foodId != "custom") "${fmt(log.qty)} ${Units.label(log.unit, lang)} · " else "") +
                lang.pick("P ${log.protein.roundToInt()} · C ${log.carbs.roundToInt()} · F ${log.fat.roundToInt()}",
                    "ب ${log.protein.roundToInt()} · ك ${log.carbs.roundToInt()} · د ${log.fat.roundToInt()}"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${log.kcal.roundToInt()}", fontWeight = FontWeight.SemiBold)
        if (onDelete != null) {
            Spacer(Modifier.width(4.dp))
            androidx.compose.material3.IconButton(onClick = { onDelete(log) }) {
                Icon(Icons.Default.Close, contentDescription = lang.t(S.delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

fun summaryText(
    day: Long, profile: Profile, plan: Plan, slots: List<MealSlot>, logs: List<FoodLog>, sessions: List<WorkoutSession>, lang: LangCtx, streak: Int,
): String {
    val st = Stats.day(day, logs, slots, plan, profile, sessions)
    val target = dayTarget(plan, profile, sessions.filter { it.epochDay == day }.sumOf { it.kcal })
    val sb = StringBuilder()
    sb.append("📋 ").append(lang.t(S.dailySummary)).append(" · ")
        .append(LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("d MMM"))).append("\n\n")
    slots.forEach { s ->
        val items = logs.filter { it.epochDay == day && it.slotId == s.id }
        sb.append("🍽️ ").append(slotName(s.name, lang)).append(": ").append(items.sumOf { it.kcal }.roundToInt()).append(" ").append(lang.t(S.kcal)).append("\n")
        items.forEach {
            sb.append("   • ").append(it.displayName(lang.arabic))
            if (it.foodId != "custom") sb.append(" (").append(fmt(it.qty)).append(" ").append(Units.label(it.unit, lang)).append(")")
            sb.append(" – ").append(it.kcal.roundToInt()).append("\n")
        }
    }
    sessions.filter { it.epochDay == day }.forEach {
        sb.append("🏋️ ").append(it.title).append(": ").append(it.minutes).append(" min, ").append(it.kcal.roundToInt()).append(" ")
            .append(lang.t(S.kcal)).append(" ").append(lang.t(S.burned)).append("\n")
    }
    sb.append("\n").append(lang.t(S.total)).append(": ").append(st.kcal.roundToInt()).append(" / ").append(target).append(" ").append(lang.t(S.kcal)).append("\n")
    sb.append(lang.t(S.protein)).append(" ").append(st.protein.roundToInt()).append("/").append(plan.proteinG)
        .append(" · ").append(lang.t(S.carbs)).append(" ").append(st.carbs.roundToInt()).append("/").append(plan.carbsG)
        .append(" · ").append(lang.t(S.fat)).append(" ").append(st.fat.roundToInt()).append("/").append(plan.fatG).append(" ").append(lang.t(S.g)).append("\n")
    if (st.kcal > 0) {
        val pPct = (st.protein * 4 / st.kcal * 100).roundToInt()
        sb.append(lang.pick("Protein share: $pPct% of calories", "نسبة البروتين: $pPct٪ من السعرات")).append("\n")
    }
    sb.append("⭐ +").append(st.xp).append(" XP · 🔥 ").append(streak).append(" ").append(lang.t(S.streakDays)).append("\n\n")
    sb.append(if (st.onTarget) lang.t(S.greatDay) else lang.t(S.tomorrowReset))
    return sb.toString()
}

@Composable
fun SummaryScreen(vm: AppVM, profile: Profile, day: Long, padding: PaddingValues) {
    val slots by vm.slots.collectAsStateWithLifecycle()
    val logs by vm.allLogs.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val lang = LocalLang.current
    val plan = remember(profile) { profile.plan() }
    val stats = Stats.allDays(logs, slots, plan, profile, sessions)
    val streak = Stats.streak(stats.filter { it.slotsLogged > 0 }.map { it.day }.toSet(), day)
    val text = summaryText(day, profile, plan, slots, logs, sessions, lang, streak)
    val ctx = LocalContext.current
    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp,
        bottom = padding.calculateBottomPadding() + 16.dp)) {
        item { BentoHeader(LocalLang.current.pick("Daily summary", "ملخص اليوم"), LocalLang.current.pick("Meals and activity", "الوجبات والنشاط")) }
        item {
            AppCard { Text(text, style = MaterialTheme.typography.bodyLarge) }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                ctx.startActivity(Intent.createChooser(send, lang.t(S.share)))
            }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Share, null); Spacer(Modifier.width(8.dp)); Text(tr(S.share))
            }
        }
    }
}

fun mealEmoji(index: Int, count: Int): String = when {
    index == 0 -> "🍳"
    index == count - 1 -> "🌙"
    count == 4 && index == 2 -> "🍎"
    else -> "🍲"
}

@Composable
fun QuickAction(emoji: String, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    androidx.compose.material3.FilledTonalButton(
        onClick = onClick, modifier = modifier.height(76.dp),
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
