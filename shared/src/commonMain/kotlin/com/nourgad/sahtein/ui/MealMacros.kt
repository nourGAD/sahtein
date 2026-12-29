package com.nourgad.sahtein.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Meal totals: calories plus protein, carbs and fat chips. Shared by Android and iPhone. */
@Composable
fun MealMacros(kcal: Double, protein: Double, carbs: Double, fat: Double, modifier: Modifier = Modifier) {
    val l = LocalLang.current
    Row(modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${kcal.roundToInt()} ${l.pick("kcal", "سعرة")}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        MacroChip(l.pick("Protein", "بروتين"), protein, Blue)
        MacroChip(l.pick("Carbs", "كارب"), carbs, Amber)
        MacroChip(l.pick("Fat", "دهون"), fat, Purple)
    }
}

@Composable
private fun MacroChip(label: String, grams: Double, color: androidx.compose.ui.graphics.Color) {
    Surface(color = color.copy(alpha = 0.15f), shape = MaterialTheme.shapes.small) {
        Text("$label ${grams.roundToInt()}g", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = color)
    }
}
