package com.nourgad.sahtein.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.DietStyle
import com.nourgad.sahtein.domain.KetoGuide
import com.nourgad.sahtein.domain.Plan

/** Pick a diet style (balanced, high protein, low carb, keto) and see the keto guide. Shared by Android and iPhone. */
@Composable
fun DietStyleCard(style: DietStyle, plan: Plan, under18: Boolean, onPick: (DietStyle) -> Unit, modifier: Modifier = Modifier) {
    val l = LocalLang.current
    var guide by remember { mutableStateOf(false) }
    AppCard(modifier) {
        Text("🍽️ " + l.pick("Your eating style", "نظام أكلك"), style = MaterialTheme.typography.titleMedium)
        Text(l.pick("Changes how your calories split into protein, carbs and fat.", "بيغيّر توزيع سعراتك على البروتين والكارب والدهون."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        DietStyle.entries.forEach { s ->
            val locked = under18 && s != DietStyle.BALANCED
            Row(Modifier.fillMaxWidth().clickable(enabled = !locked) { onPick(s) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(style == s, onClick = { if (!locked) onPick(s) }, enabled = !locked)
                Column(Modifier.weight(1f)) {
                    Text((if (s == DietStyle.KETO) "🥑 " else "") + l.t(s.label), fontWeight = FontWeight.SemiBold)
                    Text(l.t(s.note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (under18) Text(l.pick("Under 18: only the balanced style is available.", "تحت ١٨ سنة: النظام المتوازن بس هو المتاح."), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Text(l.pick("Daily: protein ${plan.proteinG} g · carbs ${plan.carbsG} g · fat ${plan.fatG} g",
            "يومياً: بروتين ${plan.proteinG} جم · كارب ${plan.carbsG} جم · دهون ${plan.fatG} جم"), fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary)
        if (style == DietStyle.KETO || style == DietStyle.LOW_CARB) {
            TextButton(onClick = { guide = !guide }, contentPadding = PaddingValues(0.dp)) {
                Text(if (guide) l.pick("Hide the keto guide ▴", "اخفي دليل الكيتو ▴") else l.pick("Keto guide: what to eat ▾", "دليل الكيتو: تاكل إيه ▾"))
            }
            if (guide) KetoGuideContent()
        }
    }
}

@Composable
fun KetoGuideContent() {
    val l = LocalLang.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("✅ " + l.pick("Eat", "كُل"), fontWeight = FontWeight.Bold)
        KetoGuide.eat.forEach { Text("• " + l.t(it), style = MaterialTheme.typography.bodyMedium) }
        Text("⛔ " + l.pick("Avoid", "ابعد عن"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        KetoGuide.avoid.forEach { Text("• " + l.t(it), style = MaterialTheme.typography.bodyMedium) }
        Text("💡 " + l.pick("Tips", "نصايح"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        KetoGuide.tips.forEach { Text("• " + l.t(it), style = MaterialTheme.typography.bodyMedium) }
        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.padding(top = 6.dp)) {
            Text("⚠️ " + l.t(KetoGuide.warning), Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer)
        }
        Text(l.pick("Tip: foods with 🥑 in search are keto friendly (≤ 5 g carbs per 100 g).", "نصيحة: الأكلات اللي جنبها 🥑 في البحث مناسبة للكيتو (٥ جم كارب أو أقل لكل ١٠٠ جم)."),
            style = MaterialTheme.typography.bodySmall)
    }
}
