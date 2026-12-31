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
import com.nourgad.sahtein.domain.PriceDb
import com.nourgad.sahtein.domain.Food
import com.nourgad.sahtein.domain.Restaurants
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
fun MealPlanScreen(
    targetKcal: Int, style: DietStyle, onShare: (String) -> Unit, contentPadding: PaddingValues = PaddingValues(16.dp),
    initialBudget: Int? = null, onBudget: (Int?) -> Unit = {},
) {
    val l = LocalLang.current
    var budgetText by remember { mutableStateOf(initialBudget?.toString().orEmpty()) }
    val budget = budgetText.toIntOrNull()?.takeIf { it in 20..5000 }
    var seed by remember { mutableStateOf(0) }
    var day by remember { mutableStateOf(0) }
    var shopping by remember { mutableStateOf(false) }
    val week = remember(targetKcal, style, seed, budget) { MealPlanner.week(targetKcal, style, seed, budget) }
    fun egp(v: Double) = "${v.roundToInt()} ${l.pick("EGP", "جنيه")}"
    val dayNames = listOf("السبت" to "Sat", "الأحد" to "Sun", "الاتنين" to "Mon", "التلات" to "Tue", "الأربع" to "Wed", "الخميس" to "Thu", "الجمعة" to "Fri")
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            BentoHeader(l.pick("Weekly meal plan", "خطة الأكل الأسبوعية"),
                l.pick("Around $targetKcal kcal a day · ${l.t(style.label)}", "حوالي $targetKcal سعرة في اليوم · ${l.t(style.label)}"))
        }
        item {
            AppCard {
                Text("💰 " + l.pick("Plan on a budget", "خطة على قد الميزانية"), style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(budgetText, { v -> budgetText = v.filter { it.isDigit() }.take(4); onBudget(budgetText.toIntOrNull()?.takeIf { it in 20..5000 }) },
                        Modifier.weight(1f), singleLine = true, label = { Text(l.pick("EGP per day (optional)", "جنيه في اليوم (اختياري)")) })
                    Spacer(Modifier.width(8.dp))
                    listOf(100, 150, 250).forEach { b -> TextButton(onClick = { budgetText = "$b"; onBudget(b) }) { Text("$b") } }
                }
                val avg = week.sumOf { it.cost } / 7
                Text(l.pick("About ${egp(avg)} a day · ${egp(avg * 7)} a week", "حوالي ${egp(avg)} في اليوم · ${egp(avg * 7)} في الأسبوع"), fontWeight = FontWeight.SemiBold)
                if (budget != null && week.any { it.cost > budget * 1.05 })
                    Text(l.pick("Some days go over this budget at your calories. Try a bit more, or swap to cheaper foods.",
                        "بعض الأيام بتعدّي الميزانية دي على قد سعراتك. زوّد شوية أو بدّل بأكل أرخص."), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Text(l.pick("Approximate Cairo prices (${PriceDb.UPDATED}); your area may differ.", "أسعار تقريبية في القاهرة (${PriceDb.UPDATED})، وممكن تختلف في منطقتك."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
                            Text("  ~" + egp(PriceDb.cost(f.id, g)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(l.pick("Total about ", "الإجمالي حوالي ") + egp(list.sumOf { (f, g) -> PriceDb.cost(f.id, g) }), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                }
            }
            item {
                OutlinedButton(onClick = {
                    onShare(l.pick("Sahtein shopping list 🛒\n", "قايمة مشتريات صحتين 🛒\n") + list.joinToString("\n") { (f, g) ->
                        "• ${f.name(l)}: " + (if (g >= 1000) "${fmt1(g / 1000)} ${l.pick("kg", "كجم")}" else "${g.roundToInt()} ${l.pick("g", "جم")}") + " (~${egp(PriceDb.cost(f.id, g))})" } +
                        "\n" + l.pick("Total about ", "الإجمالي حوالي ") + egp(list.sumOf { (f, g) -> PriceDb.cost(f.id, g) }))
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
                        Text("${m.kcal.roundToInt()} ${l.pick("kcal", "سعرة")} · ~${egp(m.cost)}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                    m.items.forEach { it2 -> Text("• ${it2.food.name(l)} — ${it2.grams.roundToInt()} ${l.pick("g", "جم")}", style = MaterialTheme.typography.bodyMedium) }
                    MealMacros(m.kcal, m.items.sumOf { it.p }, m.items.sumOf { it.c }, m.items.sumOf { it.f })
                }
            }
            item {
                Text(l.pick("Day total: ${d.kcal.roundToInt()} kcal, about ${egp(d.cost)}. Portions are suggestions; swap foods you don't like.",
                    "إجمالي اليوم: ${d.kcal.roundToInt()} سعرة، وحوالي ${egp(d.cost)}. الكميات اقتراح، وبدّل أي أكلة مش بتحبها."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}


/** Restaurant menus with approximate calories; tap an item to log it. */
@Composable
fun RestaurantsScreen(onPick: (Food) -> Unit, contentPadding: PaddingValues = PaddingValues(16.dp)) {
    val l = LocalLang.current
    var sel by remember { mutableStateOf(Restaurants.all.first().id) }
    val rest = Restaurants.all.first { it.id == sel }
    LazyColumn(contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { BentoHeader(l.pick("Restaurants", "المطاعم"), l.pick("Popular orders in Egypt", "أشهر الطلبات في مصر")) }
        item {
            Text(l.pick("Approximate values for a standard portion, not from the restaurant. Sizes vary by branch.",
                "قيم تقريبية لحجم عادي، مش من المطعم نفسه. الحجم بيختلف من فرع للتاني."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Restaurants.all.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { r -> FilterChip(sel == r.id, onClick = { sel = r.id }, label = { Text("${r.emoji} " + l.pick(r.en, r.ar), maxLines = 1) }) }
                }
            }
        }
        items(rest.items, key = { it.id }) { f ->
            val (unit, g) = f.units.first()
            AppCard(Modifier.clickable { onPick(f) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(f.name(l).substringBefore(" ("), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${(f.kcal * g / 100).roundToInt()} ${l.pick("kcal", "سعرة")}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
                Text(l.pick("1 ${Units.label(unit, l)} · P ${(f.p * g / 100).roundToInt()} · C ${(f.c * g / 100).roundToInt()} · F ${(f.f * g / 100).roundToInt()} g",
                    "١ ${Units.label(unit, l)} · بروتين ${(f.p * g / 100).roundToInt()} · كارب ${(f.c * g / 100).roundToInt()} · دهون ${(f.f * g / 100).roundToInt()} جم"),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
