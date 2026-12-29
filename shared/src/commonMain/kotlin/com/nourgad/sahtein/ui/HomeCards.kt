package com.nourgad.sahtein.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Calorie ring made of short segments that light up as the day fills. */
@Composable
fun SegmentRing(eaten: Int, target: Int, modifier: Modifier = Modifier.size(170.dp)) {
    val l = LocalLang.current
    val accent = MaterialTheme.colorScheme.primary
    val over = eaten > target
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val frac = if (target > 0) (eaten.toFloat() / target).coerceIn(0f, 1f) else 0f
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val n = 40
            val r = size.minDimension / 2 - 10.dp.toPx()
            val len = 12.dp.toPx()
            val lit = (frac * n).roundToInt()
            for (i in 0 until n) {
                val a = (-90.0 + i * 360.0 / n) * PI / 180
                val c = Offset(size.width / 2, size.height / 2)
                val o = Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat())
                val inner = Offset(c.x + ((r - len) * cos(a)).toFloat(), c.y + ((r - len) * sin(a)).toFloat())
                drawLine(if (i < lit) (if (over) Red else accent) else track, inner, o, strokeWidth = 7.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$eaten", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = if (over) Red else accent)
            HorizontalDivider(Modifier.width(60.dp).padding(vertical = 2.dp))
            Text("$target", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(l.pick("kcal / day", "سعرة يومياً"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MacroLine(label: String, now: Double, goal: Int, color: Color) {
    val l = LocalLang.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text("${now.roundToInt()}/$goal ${l.pick("g", "جم")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { if (goal > 0) (now / goal).toFloat().coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 3.dp), color = color,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), strokeCap = StrokeCap.Round,
        )
    }
}

/** "Your way to your goal": segment ring, macro bars and a big add-meal button. Shared by Android and iPhone. */
@Composable
fun HomeGoalCard(
    eaten: Int, target: Int, protein: Double, proteinG: Int, carbs: Double, carbsG: Int, fat: Double, fatG: Int,
    onAddMeal: () -> Unit, modifier: Modifier = Modifier,
) {
    val l = LocalLang.current
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(18.dp)) {
            Text(l.pick("Your way to your goal", "طريقك إلى هدفك"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    MacroLine(l.pick("Protein", "البروتين"), protein, proteinG, Blue)
                    MacroLine(l.pick("Carbs", "الكربوهيدرات"), carbs, carbsG, Amber)
                    MacroLine(l.pick("Fat", "الدهون"), fat, fatG, Color(0xFFE57399))
                }
                SegmentRing(eaten, target, Modifier.size(150.dp))
            }
            val left = target - eaten
            Text(if (left >= 0) l.pick("$left kcal left today", "فاضلك $left سعرة النهارده") else l.pick("${-left} kcal over today", "زودت ${-left} سعرة النهارده"),
                style = MaterialTheme.typography.bodyMedium, color = if (left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else Red,
                modifier = Modifier.padding(top = 6.dp))
            Button(onClick = onAddMeal, modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 6.dp), shape = RoundedCornerShape(28.dp)) {
                Text(l.pick("Add a meal", "إضافة وجبة"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Steps and calories burned side by side. */
@Composable
fun ActivityCard(steps: Int?, burnedKcal: Int, workouts: Int, modifier: Modifier = Modifier) {
    val l = LocalLang.current
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(18.dp)) {
            Text(l.pick("Daily activity", "النشاط اليومي"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(
                    Triple(steps?.toString() ?: "—", l.pick("steps", "خطوة"), Color(0xFFFF9F43)),
                    Triple("$burnedKcal", l.pick("kcal burned", "سعرة محروقة"), Blue),
                    Triple("$workouts", l.pick("exercises", "تمرين"), MaterialTheme.colorScheme.primary),
                ).forEach { (v, label, c) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = c)
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
