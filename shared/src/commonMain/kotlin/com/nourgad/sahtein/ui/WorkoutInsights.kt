package com.nourgad.sahtein.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.Exercise
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.Progression
import com.nourgad.sahtein.domain.SetEntry
import com.nourgad.sahtein.domain.fmt1

/** "Next time: 40 kg × 8" with the reason, from the last session. */
@Composable
fun SuggestionLine(e: Exercise, last: List<SetEntry>) {
    val l = LocalLang.current
    val perHand = Progression.isDumbbell(e)
    val s = Progression.suggest(last, Progression.repRange(e.reps), perHand) ?: return
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Column(Modifier.padding(8.dp)) {
            Text("🎯 " + l.pick("Today's target: ", "هدف النهارده: ") +
                (if (s.weightKg > 0) "${fmt(s.weightKg)} ${l.pick("kg", "كجم")}${if (perHand) l.pick(" each hand", " لكل إيد") else ""} × " else "") +
                "${s.repsTarget} ${l.pick("reps", "عدة")}", fontWeight = FontWeight.SemiBold)
            Text(l.t(s.why), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Compares the sets done now with last time: volume and top weight, with ⬆️/⬇️. */
@Composable
fun CompareLine(e: Exercise, now: List<SetEntry>, last: List<SetEntry>) {
    if (now.isEmpty() || last.isEmpty()) return
    val l = LocalLang.current
    val c = Progression.compare(now, last, Progression.isDumbbell(e))
    val pct = c.volumeDiffPct
    val color = when { pct == null -> MaterialTheme.colorScheme.onSurfaceVariant; pct > 0 -> Green; pct < 0 -> Red; else -> MaterialTheme.colorScheme.onSurfaceVariant }
    Text(
        buildString {
            append(l.pick("vs last time: ", "مقارنة بآخر مرة: "))
            if (pct != null) append(if (pct > 0) "⬆️ +$pct% " else if (pct < 0) "⬇️ $pct% " else "= ")
            append(l.pick("volume", "الحجم"))
            if (c.topDiff != 0.0) append(" · " + l.pick("top weight ", "أعلى وزن ") + (if (c.topDiff > 0) "+" else "") + fmt1(c.topDiff) + l.pick(" kg", " كجم"))
        },
        style = MaterialTheme.typography.bodySmall, color = color, fontWeight = FontWeight.SemiBold,
    )
}

/** Sets per muscle for this session, as bars. */
@Composable
fun MuscleLoadCard(load: List<Pair<Muscle, Int>>, modifier: Modifier = Modifier) {
    if (load.isEmpty()) return
    val l = LocalLang.current
    val max = load.maxOf { it.second }.coerceAtLeast(1)
    val colors = listOf(Blue, Amber, Purple, Green, Red, Color(0xFF2BB3A3))
    AppCard(modifier) {
        Text("💪 " + l.pick("Muscle load", "توزيع الحمل العضلي"), style = MaterialTheme.typography.titleMedium)
        load.forEachIndexed { i, (m, sets) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(l.t(m.label), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text("$sets ${l.pick("sets", "مجموعات")}")
            }
            LinearProgressIndicator(progress = { sets / max.toFloat() }, modifier = Modifier.fillMaxWidth().height(8.dp), color = colors[i % colors.size])
        }
        Text(l.pick("Counts the sets you ticked as done.", "بيحسب المجموعات اللي علّمت إنك خلصتها."), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Target muscle, steps, mistakes and alternatives in a compact block. */
@Composable
fun ExerciseInfo(e: Exercise) {
    val l = LocalLang.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(l.pick("Target: ", "الاستهداف: ") + l.t(e.muscle.label) + " · " + "${e.sets} × ${e.reps} · " + l.pick("rest ${e.restSec}s", "راحة ${e.restSec} ث"),
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        e.steps.forEachIndexed { i, s -> Text("${i + 1}. ${l.t(s)}", style = MaterialTheme.typography.bodySmall) }
        e.avoid.forEach { Text("⚠️ ${l.t(it)}", style = MaterialTheme.typography.bodySmall) }
        val alt = Progression.alternatives(e)
        if (alt.isNotEmpty()) Text(l.pick("Alternatives: ", "البديل: ") + alt.joinToString(" · ") { l.t(it.name) }, style = MaterialTheme.typography.bodySmall)
    }
}
