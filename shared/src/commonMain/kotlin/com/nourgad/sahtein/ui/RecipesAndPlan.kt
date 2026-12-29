package com.nourgad.sahtein.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.DietStyle
import com.nourgad.sahtein.domain.FoodDb
import com.nourgad.sahtein.domain.Ingredient
import com.nourgad.sahtein.domain.MealPlanner
import com.nourgad.sahtein.domain.Recipe
import com.nourgad.sahtein.domain.RecipeBook
import com.nourgad.sahtein.domain.Units
import com.nourgad.sahtein.domain.fmt1
import kotlin.math.roundToInt

/**
 * "My recipes": build a home recipe from ingredients and servings, see calories per plate,
 * and save it so it shows up in food search. Shared by Android and iPhone.
 */
@Composable
fun RecipeBookScreen(recipes: List<Recipe>, onSave: (Recipe) -> Unit, onDelete: (Recipe) -> Unit, contentPadding: PaddingValues = PaddingValues(16.dp)) {
    val l = LocalLang.current
    var editing by remember { mutableStateOf<Recipe?>(null) }
    val e = editing
    if (e != null) { RecipeEditor(e, onDone = { r -> if (r != null) onSave(r); editing = null }); return }
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            BentoHeader(l.pick("My recipes", "وصفاتي"), l.pick("Home cooking with exact calories per plate", "أكلك البيتي بسعرات الطبق بالظبط"))
        }
        item {
            Button(onClick = { editing = Recipe(RecipeBook.newId(recipes), "", 4, emptyList()) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("+ " + l.pick("New recipe", "وصفة جديدة"))
            }
            Text(l.pick("Add the ingredients of the whole pot and how many plates it makes. Saved recipes appear in food search.",
                "ضيف مكونات الحلة كلها وهي بتعمل كام طبق. الوصفات المحفوظة بتظهر في البحث عن الأكل."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        }
        items(recipes, key = { it.id }) { r ->
            AppCard(Modifier.clickable { editing = r }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, fontWeight = FontWeight.SemiBold)
                        Text(l.pick("${r.perServingKcal.roundToInt()} kcal per plate · ${r.servings} plates", "${r.perServingKcal.roundToInt()} سعرة للطبق · ${r.servings} أطباق"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { onDelete(r) }) { Text(l.pick("Delete", "امسح"), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun RecipeEditor(start: Recipe, onDone: (Recipe?) -> Unit) {
    val l = LocalLang.current
    var name by remember { mutableStateOf(start.name) }
    var servings by remember { mutableStateOf(start.servings.toString()) }
    val items = remember { mutableStateListOf<Ingredient>().apply { addAll(start.ingredients) } }
    var q by remember { mutableStateOf("") }
    val results = remember(q) { if (q.isBlank()) emptyList() else FoodDb.search(q, 8).filter { !it.id.startsWith("recipe_") } }
    val n = servings.toIntOrNull()?.coerceIn(1, 50) ?: 1
    val r = Recipe(start.id, name.trim(), n, items.toList())
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(l.pick("Recipe", "الوصفة"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { onDone(null) }) { Text(l.pick("Cancel", "إلغاء")) }
            }
            OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(l.pick("Name (e.g. Mom's mahshi)", "الاسم (مثلاً محشي ماما)")) })
            NumberField(l.pick("Number of plates", "عدد الأطباق"), servings, { servings = it.substringBefore('.').take(2) }, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        item {
            AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(l.pick("Per plate", "للطبق الواحد"), style = MaterialTheme.typography.labelLarge)
                MealMacros(r.totalKcal / n, r.totalP / n, r.totalC / n, r.totalF / n)
                Text(l.pick("Whole pot: ${r.totalKcal.roundToInt()} kcal · ${r.totalGrams.roundToInt()} g", "الحلة كلها: ${r.totalKcal.roundToInt()} سعرة · ${r.totalGrams.roundToInt()} جم"),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        item { SectionTitle(l.pick("Ingredients", "المكونات")) }
        items(items.indices.toList()) { i ->
            val ing = items[i]
            val f = ing.food ?: return@items
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f.name(l), fontWeight = FontWeight.SemiBold)
                    Text("${(f.kcal * ing.grams / 100).roundToInt()} ${l.pick("kcal", "سعرة")}", style = MaterialTheme.typography.bodySmall)
                }
                NumberField(Units.label(ing.unit, l), fmt(ing.qty), { v -> v.toDoubleOrNull()?.let { items[i] = ing.copy(qty = it) } }, Modifier.width(110.dp))
                TextButton(onClick = { items.removeAt(i) }) { Text("✕") }
            }
        }
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text(l.pick("Add an ingredient: rice, oil, chicken…", "ضيف مكوّن: رز، زيت، فراخ…")) })
        }
        items(results, key = { "r_" + it.id }) { f ->
            Text("+ " + f.name(l), Modifier.fillMaxWidth().clickable {
                val unit = f.units.firstOrNull { it.first == "g" }?.let { "g" } ?: f.units.first().first
                items.add(Ingredient(f.id, unit, if (unit == "g") 100.0 else 1.0)); q = ""
            }.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.primary)
        }
        item {
            Button(enabled = name.isNotBlank() && items.isNotEmpty(), onClick = { onDone(r) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(l.pick("Save recipe", "احفظ الوصفة"))
            }
        }
    }
}

/** 7-day meal plan around the daily target, with a shopping list. Shared by Android and iPhone. */
@Composable
fun MealPlanScreen(targetKcal: Int, style: DietStyle, onShare: (String) -> Unit, contentPadding: PaddingValues = PaddingValues(16.dp)) {
    val l = LocalLang.current
    var seed by remember { mutableStateOf(0) }
    var day by remember { mutableStateOf(0) }
    var shopping by remember { mutableStateOf(false) }
    val week = remember(targetKcal, style, seed) { MealPlanner.week(targetKcal, style, seed) }
    val dayNames = listOf("السبت" to "Sat", "الأحد" to "Sun", "الاتنين" to "Mon", "التلات" to "Tue", "الأربع" to "Wed", "الخميس" to "Thu", "الجمعة" to "Fri")
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            BentoHeader(l.pick("Weekly meal plan", "خطة الأكل الأسبوعية"),
                l.pick("Around $targetKcal kcal a day · ${l.t(style.label)}", "حوالي $targetKcal سعرة في اليوم · ${l.t(style.label)}"))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { seed++ }, Modifier.weight(1f)) { Text("🔄 " + l.pick("New plan", "خطة تانية")) }
                Button(onClick = { shopping = !shopping }, Modifier.weight(1f)) { Text("🛒 " + if (shopping) l.pick("Back to plan", "ارجع للخطة") else l.pick("Shopping list", "قايمة المشتريات")) }
            }
        }
        if (shopping) {
            val list = MealPlanner.shopping(week)
            item {
                AppCard {
                    list.forEach { (f, g) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(f.name(l), Modifier.weight(1f))
                            Text(if (g >= 1000) "${fmt1(g / 1000)} ${l.pick("kg", "كجم")}" else "${g.roundToInt()} ${l.pick("g", "جم")}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = {
                    onShare(l.pick("Sahtein shopping list 🛒\n", "قايمة مشتريات صحتين 🛒\n") + list.joinToString("\n") { (f, g) ->
                        "• ${f.name(l)}: " + if (g >= 1000) "${fmt1(g / 1000)} ${l.pick("kg", "كجم")}" else "${g.roundToInt()} ${l.pick("g", "جم")}" })
                }, modifier = Modifier.fillMaxWidth()) { Text(l.pick("Share list", "شارك القايمة")) }
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayNames.forEachIndexed { i, (ar, en) ->
                        FilterChip(day == i, onClick = { day = i }, label = { Text(if (l.arabic) ar.take(3) else en, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.weight(1f))
                    }
                }
            }
            val d = week[day]
            items(d.meals) { m ->
                AppCard {
                    Row {
                        Text(l.t(m.name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("${m.kcal.roundToInt()} ${l.pick("kcal", "سعرة")}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                    m.items.forEach { it2 -> Text("• ${it2.food.name(l)} — ${it2.grams.roundToInt()} ${l.pick("g", "جم")}", style = MaterialTheme.typography.bodyMedium) }
                    MealMacros(m.kcal, m.items.sumOf { it.p }, m.items.sumOf { it.c }, m.items.sumOf { it.f })
                }
            }
            item {
                Text(l.pick("Day total: ${d.kcal.roundToInt()} kcal. Portions are suggestions; swap foods you don't like.",
                    "إجمالي اليوم: ${d.kcal.roundToInt()} سعرة. الكميات اقتراح، وبدّل أي أكلة مش بتحبها."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
