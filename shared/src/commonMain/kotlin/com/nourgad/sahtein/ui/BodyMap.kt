package com.nourgad.sahtein.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.MuscleAnatomy
import com.nourgad.sahtein.domain.S
import kotlin.math.min

private data class PaintedMuscle(val muscle: Muscle, val path: Path, val hit: List<Offset>)

/** Samples a closed path into a polygon so taps can be hit-tested on every platform. */
private fun polygonOf(path: Path): List<Offset> {
    val m = PathMeasure(); m.setPath(path, true)
    val len = m.length
    if (len <= 0f) return emptyList()
    val n = (len / 2f).toInt().coerceIn(24, 400)
    return List(n) { i -> m.getPosition(len * i / n) }
}

private fun List<Offset>.contains(x: Float, y: Float): Boolean {
    var inside = false
    var j = size - 1
    for (i in indices) {
        val a = this[i]; val b = this[j]
        if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) inside = !inside
        j = i
    }
    return inside
}
private fun parsePath(value: String): Path = PathParser().parsePathString(value).toPath()

@Composable
fun BodyMap(onMuscle: (Muscle) -> Unit, modifier: Modifier = Modifier, trained: Set<Muscle> = emptySet()) {
    val l = LocalLang.current
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = Muscle.entries.firstOrNull { it.name == selectedName }
    AppCard(modifier) {
        Text(l.pick("Interactive muscle map", "خريطة العضلات التفاعلية"), style = MaterialTheme.typography.titleLarge)
        Text(l.pick("Tap a muscle to light it up, then explore exercises.", "اضغط على العضلة عشان تنوّر، وبعدها شوف التمارين."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MuscleFigures(selected, { selectedName = it.name }, trained)
        if (trained.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = .55f)))
            Spacer(Modifier.width(8.dp))
            Text(l.pick("Trained in the last 7 days (${trained.size})", "اتمرنت عليها آخر ٧ أيام (${trained.size})"),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // A text alternative for screen readers and for precise selection on small screens.
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Muscle.entries.forEach { muscle ->
                FilterChip(selected == muscle, onClick = { selectedName = muscle.name }, label = { Text((if (muscle in trained) "✓ " else "") + tr(muscle.label)) })
            }
        }
        if (selected != null) {
            Text(tr(selected.label), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            Text(location(selected), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { onMuscle(selected) }, modifier = Modifier.fillMaxWidth()) {
                Text(l.pick("View exercises", "شوف تمارين العضلة"))
            }
        }
    }
}

@Composable
private fun location(muscle: Muscle): String {
    val l = LocalLang.current
    return when {
        MuscleAnatomy.appearsInFront(muscle) && MuscleAnatomy.appearsInBack(muscle) -> l.pick("Front & back view", "من الأمام والخلف")
        MuscleAnatomy.appearsInFront(muscle) -> l.pick("Front view", "من الأمام")
        else -> l.pick("Back view", "من الخلف")
    }
}

@Composable
fun MuscleFocusCard(muscle: Muscle) {
    val l = LocalLang.current
    AppCard {
        Text(l.pick("Target muscle", "العضلة المستهدفة"), style = MaterialTheme.typography.labelLarge)
        Text(tr(muscle.label), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(location(muscle), style = MaterialTheme.typography.bodySmall)
        MuscleFigures(muscle, null)
    }
}

@Composable
private fun MuscleFigures(selected: Muscle?, onSelect: ((Muscle) -> Unit)?, trained: Set<Muscle> = emptySet()) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(RoundedCornerShape(18.dp)).background(c.surfaceVariant.copy(alpha = .42f)).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Figure(false, selected, onSelect, Modifier.weight(1f), trained)
        Figure(true, selected, onSelect, Modifier.weight(1f), trained)
    }
}

@Composable
private fun Figure(back: Boolean, selected: Muscle?, onSelect: ((Muscle) -> Unit)?, modifier: Modifier, trained: Set<Muscle> = emptySet()) {
    val label = if (back) tr(S.backSide) else tr(S.front)
    val c = MaterialTheme.colorScheme
    val dark = bentoDark()
    val skeletal = if (dark) Color(0xFF56675C) else Color(0xFFCDD9D1)
    val neutral = if (dark) Color(0xFF819589) else Color(0xFF95AB9D)
    val edge = if (dark) Color(0xFF3A4A40) else Color(0xFF607C6A)
    val active = if (dark) Color(0xFFD0FF69) else Color(0xFF0BAE71)
    val activeEdge = if (dark) Color(0xFFEDFFBC) else Color(0xFF07684E)
    val strength by animateFloatAsState(if (selected == null) 0f else 1f, tween(240), label = "muscle-highlight")
    val shapes = remember(back) {
        (if (back) MuscleAnatomy.back else MuscleAnatomy.front).map {
            val path = parsePath(it.path)
            PaintedMuscle(it.muscle, path, polygonOf(path))
        }
    }
    val silhouette = remember { parsePath(MuscleAnatomy.silhouette) }
    val details = remember(back) { (if (back) MuscleAnatomy.backDetails else MuscleAnatomy.frontDetails).map(::parsePath) }
    val currentSelect by rememberUpdatedState(onSelect)
    val description = label + if (selected != null && shapes.any { it.muscle == selected }) " · " + tr(selected.label) else ""
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val touch = if (onSelect == null) Modifier else Modifier.pointerInput(shapes) {
            detectTapGestures { pos ->
                val x = pos.x * 200f / size.width
                val y = pos.y * 400f / size.height
                shapes.firstOrNull { it.hit.contains(min(x, 200f - x), y) }?.let { currentSelect?.invoke(it.muscle) }
            }
        }
        Canvas(Modifier.widthIn(max = 150.dp).fillMaxWidth().aspectRatio(.5f).semantics { contentDescription = description }.then(touch)) {
            val k = size.width / 200f
            withTransform({ scale(k, k, pivot = Offset.Zero) }) {
                drawPath(silhouette, skeletal)
                drawPath(silhouette, edge, style = Stroke(1.25f))
                for (side in 0..1) {
                    withTransform({ if (side == 1) scale(-1f, 1f, pivot = Offset(100f, 0f)) }) {
                        shapes.forEach { m ->
                            val lit = selected == m.muscle
                            if (lit) drawPath(m.path, active.copy(alpha = .24f * strength), style = Stroke(9f))
                            drawPath(m.path, when { lit -> active; m.muscle in trained -> active.copy(alpha = .5f).compositeOver(neutral); else -> neutral })
                            drawPath(m.path, if (lit) activeEdge else edge, style = Stroke(if (lit) 2.1f else 1.1f))
                        }
                        details.forEach { drawPath(it, edge.copy(alpha = .64f), style = Stroke(.9f)) }
                    }
                }
                if (!back) {
                    drawLine(edge, Offset(92f, 38f), Offset(95f, 38f), 1f)
                    drawLine(edge, Offset(105f, 38f), Offset(108f, 38f), 1f)
                    drawLine(edge, Offset(96f, 49f), Offset(104f, 49f), 1f)
                }
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}
