package com.nourgad.sahtein.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.data.AppSettings
import com.nourgad.sahtein.data.Extra
import com.nourgad.sahtein.data.FoodLog
import com.nourgad.sahtein.data.MealSlot
import com.nourgad.sahtein.data.Supplement
import com.nourgad.sahtein.data.SupplementLog
import com.nourgad.sahtein.data.WaterLog
import com.nourgad.sahtein.data.waterSchedule
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.MealIdea
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.Tips
import kotlin.math.roundToInt

/** Water progress with quick "+1 glass" and custom amount. */
@Composable
fun WaterCard(drunk: Int, target: Int, settings: AppSettings, onAdd: (Int) -> Unit, onOpen: () -> Unit) {
    var custom by remember { mutableStateOf(false) }
    val lang = LocalLang.current
    AppCard(modifier = Modifier.clickable(onClick = onOpen), color = Blue.copy(alpha = 0.10f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("💧 ${tr(S.water)}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text("$drunk / $target ${tr(S.ml)}", fontWeight = FontWeight.Bold, color = Blue)
        }
        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.LinearProgressIndicator(
            progress = { (drunk.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(10.dp), color = Blue, trackColor = Blue.copy(alpha = 0.15f),
            drawStopIndicator = {},
        )
        val glasses = (drunk / settings.cupMl.coerceAtLeast(1))
        val totalGlasses = (target / settings.cupMl.coerceAtLeast(1))
        Text("🥛".repeat(glasses.coerceAtMost(12)) + "▫️".repeat((totalGlasses - glasses).coerceIn(0, 12 - glasses.coerceAtMost(12))),
            Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { onAdd(settings.cupMl) }) { Text("+${settings.cupMl} ${tr(S.ml)}") }
            OutlinedButton(onClick = { onAdd(500) }) { Text("+500") }
            TextButton(onClick = { custom = true }) { Text(tr(S.otherAmount)) }
        }
    }
    if (custom) AmountDialog(lang.t(S.otherAmount), onDismiss = { custom = false }) { ml -> onAdd(ml); custom = false }
}

@Composable
fun AmountDialog(title: String, onDismiss: () -> Unit, onDone: (Int) -> Unit) {
    var v by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { NumberField(tr(S.ml), v, { v = it.filter(Char::isDigit).take(4) }) },
        confirmButton = { Button(enabled = (v.toIntOrNull() ?: 0) in 1..3000, onClick = { onDone(v.toInt()) }) { Text(tr(S.add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(S.cancel)) } },
    )
}

/** Today's supplements with a tick box each. */
@Composable
fun SupplementsCard(list: List<Supplement>, takenIds: Set<Long>, onToggle: (Long, Boolean) -> Unit, onManage: () -> Unit) {
    AppCard(color = Purple.copy(alpha = 0.08f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("💊 ${tr(S.supplements)}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onManage) { Text(tr(S.settings)) }
        }
        if (list.isEmpty()) {
            TextButton(onClick = onManage) { Text("+ ${tr(S.addSupplement)}") }
        }
        list.filter { it.enabled }.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = s.id in takenIds, onCheckedChange = { onToggle(s.id, it) })
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontWeight = FontWeight.Medium)
                    Text("${minuteLabel(s.minuteOfDay)}${if (s.dose.isNotBlank()) " · ${s.dose}" else ""}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun TipCard(day: Long) {
    AppCard(color = Amber.copy(alpha = 0.10f)) {
        Text("💡 ${tr(S.tipOfDay)}", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(tr(Tips.forDay(day)))
    }
}

@Composable
fun IdeasCard(slotName: String, budget: Int, ideas: List<MealIdea>, onLog: (MealIdea) -> Unit) {
    if (ideas.isEmpty()) return
    val lang = LocalLang.current
    AppCard {
        Text("✨ ${tr(S.nextMealIdeas)} · $slotName", fontWeight = FontWeight.SemiBold)
        Text("≈ $budget ${tr(S.kcal)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ideas.forEach { idea ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(idea.emoji, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(lang.t(idea.name), fontWeight = FontWeight.Medium)
                    Text("${idea.kcal.roundToInt()} ${tr(S.kcal)} · ${tr(S.protein)} ${idea.protein.roundToInt()} ${tr(S.g)}",
                        style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { onLog(idea) }) { Text(tr(S.logIt)) }
            }
        }
    }
}

/** "Try this feature?" card for optional features that are off. */
@Composable
fun SuggestionCard(extra: Extra, onTurnOn: () -> Unit, onNotNow: () -> Unit) {
    val (emoji, text) = when (extra) {
        Extra.WATER -> "💧" to S.suggestWater
        Extra.SUPPLEMENTS -> "💊" to S.suggestSupp
        Extra.MEASUREMENTS -> "📏" to S.suggestMeasure
        Extra.RAMADAN -> "🌙" to S.suggestRamadan
        Extra.TIPS -> "💡" to S.suggestTips
        Extra.CHALLENGES -> "🏆" to S.suggestChallenges
        Extra.FASTING -> "⏱️" to S.suggestFasting
        Extra.MOTIVATION -> "☀️" to S.suggestMotivation
    }
    AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.Top) {
            Text(emoji, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(10.dp))
            Text(tr(text), Modifier.weight(1f))
            IconButton(onClick = onNotNow) { Icon(Icons.Default.Close, tr(S.notNow)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onTurnOn) { Text(tr(S.turnOn)) }
            TextButton(onClick = onNotNow) { Text(tr(S.notNow)) }
        }
    }
}

/** Logged items whose meal no longer exists (e.g. after switching Ramadan mode). */
@Composable
fun OtherLogsCard(logs: List<FoodLog>, lang: LangCtx, onDelete: (FoodLog) -> Unit) {
    if (logs.isEmpty()) return
    AppCard {
        Text("🍽️ ${tr(S.otherItems)}", fontWeight = FontWeight.SemiBold)
        logs.forEach { LogRow(it, lang, onDelete) }
    }
}

fun orphanLogs(logs: List<FoodLog>, slots: List<MealSlot>): List<FoodLog> {
    val ids = slots.map { it.id }.toSet()
    return logs.filter { it.slotId !in ids }
}

/** Optional features that are off and not snoozed, in the order we suggest them. */
fun pendingSuggestion(s: AppSettings, hidden: (Extra) -> Boolean): Extra? = listOf(
    Extra.WATER to s.waterOn, Extra.TIPS to s.tipsOn, Extra.SUPPLEMENTS to s.supplementsOn,
    Extra.MEASUREMENTS to s.measurementsOn, Extra.CHALLENGES to s.challengesOn, Extra.MOTIVATION to s.motivationOn,
    Extra.FASTING to s.fastingOn, Extra.RAMADAN to s.ramadanOn,
).firstOrNull { (e, on) -> !on && !hidden(e) }?.first

fun takenToday(logs: List<SupplementLog>, day: Long): Set<Long> = logs.filter { it.epochDay == day }.map { it.supplementId }.toSet()

fun waterToday(logs: List<WaterLog>, day: Long): Int = logs.filter { it.epochDay == day }.sumOf { it.ml }

fun scheduleLabel(s: AppSettings, target: Int): String = waterSchedule(s, target).joinToString("  ") { minuteLabel(it) }
