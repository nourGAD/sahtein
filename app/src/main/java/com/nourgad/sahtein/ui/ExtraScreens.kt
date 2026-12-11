package com.nourgad.sahtein.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nourgad.sahtein.data.Measurement
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.data.Recipe
import com.nourgad.sahtein.data.RecipeItem
import com.nourgad.sahtein.data.Supplement
import com.nourgad.sahtein.data.waterTarget
import com.nourgad.sahtein.domain.ChallengeProgress
import com.nourgad.sahtein.domain.Food
import com.nourgad.sahtein.domain.FoodDb
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.Units
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private fun pad(padding: PaddingValues) =
    PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp)

// ============================== Water ==============================
@Composable
fun WaterScreen(vm: AppVM, profile: Profile, padding: PaddingValues) {
    val logs by vm.water.collectAsStateWithLifecycle()
    val s = vm.settings.value
    val ctx = LocalContext.current
    val today = vm.today()
    val target = waterTarget(s, profile.currentWeight)
    val todayLogs = logs.filter { it.epochDay == today }
    var customTarget by remember(s.waterTargetMl) { mutableStateOf(if (s.waterTargetMl > 0) s.waterTargetMl.toString() else "") }
    LazyColumn(contentPadding = pad(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(LocalLang.current.pick("Hydration", "الترطيب"), LocalLang.current.pick("Your water log", "سجل الماية")) }
        item { WaterCard(todayLogs.sumOf { it.ml }, target, s, onAdd = { vm.addWater(it) }, onOpen = {}) }
        if (todayLogs.isNotEmpty()) item {
            AppCard {
                todayLogs.forEach { w ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(java.time.Instant.ofEpochMilli(w.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalTime()
                            .format(DateTimeFormatter.ofPattern("HH:mm")), Modifier.weight(1f))
                        Text("${w.ml} ${tr(S.ml)}", fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { vm.deleteWater(w) }) { Icon(Icons.Default.Delete, tr(S.delete)) }
                    }
                }
            }
        }
        item {
            AppCard {
                Text(tr(S.waterGoal), fontWeight = FontWeight.SemiBold)
                Segmented(listOf(true to tr(S.autoTarget), false to tr(S.customTarget)), s.waterTargetMl == 0, { auto ->
                    vm.updateSettings { it.copy(waterTargetMl = if (auto) 0 else target) }
                })
                if (s.waterTargetMl > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NumberField(tr(S.ml), customTarget, { customTarget = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Button(enabled = (customTarget.toIntOrNull() ?: 0) in 500..6000, onClick = {
                            vm.updateSettings { it.copy(waterTargetMl = customTarget.toInt()) }
                        }) { Text(tr(S.save)) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(tr(S.cupSize), fontWeight = FontWeight.SemiBold)
                Segmented(listOf(200 to "200", 250 to "250", 330 to "330", 500 to "500"), s.cupMl, { c -> vm.updateSettings { it.copy(cupMl = c) } })
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.wakeTime), Modifier.weight(1f))
                    OutlinedButton(onClick = { pickTime(ctx, s.wakeMinute) { m -> vm.updateSettings { it.copy(wakeMinute = m) } } }) {
                        Text(minuteLabel(s.wakeMinute))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.sleepTime), Modifier.weight(1f))
                    OutlinedButton(onClick = { pickTime(ctx, s.sleepMinute) { m -> vm.updateSettings { it.copy(sleepMinute = m) } } }) {
                        Text(minuteLabel(s.sleepMinute))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(tr(S.reminderTimes), fontWeight = FontWeight.SemiBold)
                Text(scheduleLabel(s, target), style = MaterialTheme.typography.bodySmall)
                if (s.ramadanOn) Text(tr(S.ramadanNote), style = MaterialTheme.typography.bodySmall, color = Purple)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr(S.reminder), Modifier.weight(1f))
                Switch(s.waterOn, { on -> vm.updateSettings { it.copy(waterOn = on) } })
            }
        }
    }
}

// ============================== Supplements ==============================
@Composable
fun SupplementsScreen(vm: AppVM, padding: PaddingValues) {
    val list by vm.supplements.collectAsStateWithLifecycle()
    val logs by vm.supplementLogs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Supplement?>(null) }
    val taken = takenToday(logs, vm.today())
    val lang = LocalLang.current
    LazyColumn(contentPadding = pad(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(LocalLang.current.pick("Supplements", "المكملات"), LocalLang.current.pick("Your supplement log", "سجل المكملات")) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr(S.reminder), Modifier.weight(1f))
                Switch(vm.settings.value.supplementsOn, { on -> vm.updateSettings { it.copy(supplementsOn = on) } })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                OutlinedButton(onClick = {
                    editing = Supplement(name = lang.t(S.creatine), kind = "creatine", dose = lang.pick("5 g", "٥ جم"), minuteOfDay = 9 * 60)
                }) { Text("+ ${tr(S.creatine)}") }
                OutlinedButton(onClick = {
                    editing = Supplement(name = lang.t(S.proteinShake), kind = "protein", dose = lang.pick("1 scoop", "سكوب"),
                        minuteOfDay = 18 * 60, foodId = "whey", qty = 1.0)
                }) { Text("+ ${tr(S.proteinShake)}") }
                OutlinedButton(onClick = { editing = Supplement(name = "", kind = "other", dose = "", minuteOfDay = 10 * 60) }) {
                    Text("+ ${tr(S.otherSupp)}")
                }
            }
        }
        items(list, key = { it.id }) { s ->
            AppCard(modifier = Modifier.clickable { editing = s }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${if (s.id in taken) "✅ " else ""}${s.name}", fontWeight = FontWeight.SemiBold)
                        Text("${minuteLabel(s.minuteOfDay)} · ${s.dose}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(s.enabled, { on -> vm.saveSupplement(s.copy(enabled = on)) })
                }
            }
        }
    }
    editing?.let { s -> SupplementDialog(s, onDismiss = { editing = null }, onSave = { vm.saveSupplement(it); editing = null },
        onDelete = if (s.id != 0L) ({ vm.deleteSupplement(s); editing = null }) else null) }
}

@Composable
private fun SupplementDialog(s: Supplement, onDismiss: () -> Unit, onSave: (Supplement) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(s.name) }
    var dose by remember { mutableStateOf(s.dose) }
    var minute by remember { mutableStateOf(s.minuteOfDay) }
    var logCal by remember { mutableStateOf(s.foodId.isNotBlank()) }
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💊 ${tr(S.supplements)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(tr(S.foodName)) }, singleLine = true)
                OutlinedTextField(dose, { dose = it }, label = { Text(tr(S.dose)) }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.time), Modifier.weight(1f))
                    OutlinedButton(onClick = { pickTime(ctx, minute) { minute = it } }) { Text(minuteLabel(minute)) }
                }
                if (s.kind == "protein") Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(S.logCalories), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Switch(logCal, { logCal = it })
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = {
                onSave(s.copy(name = name.trim(), dose = dose.trim(), minuteOfDay = minute,
                    foodId = if (s.kind == "protein" && logCal) "whey" else ""))
            }) { Text(tr(S.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text(tr(S.delete), color = Red) }
                TextButton(onClick = onDismiss) { Text(tr(S.cancel)) }
            }
        },
    )
}

// ============================== Measurements ==============================
@Composable
fun MeasurementsScreen(vm: AppVM, padding: PaddingValues) {
    val list by vm.measurements.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val today = vm.today()
    val existing = list.firstOrNull { it.epochDay == today }
    var waist by remember(existing) { mutableStateOf(existing?.waistCm?.let(::fmt) ?: "") }
    var chest by remember(existing) { mutableStateOf(existing?.chestCm?.let(::fmt) ?: "") }
    var arm by remember(existing) { mutableStateOf(existing?.armCm?.let(::fmt) ?: "") }
    var hip by remember(existing) { mutableStateOf(existing?.hipCm?.let(::fmt) ?: "") }
    var thigh by remember(existing) { mutableStateOf(existing?.thighCm?.let(::fmt) ?: "") }
    var photoPath by remember(existing) { mutableStateOf(existing?.photoPath) }
    val photoFile = remember(today) { File(File(ctx.filesDir, "progress").apply { mkdirs() }, "$today.jpg") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) photoPath = photoFile.absolutePath }
    val s = vm.settings.value

    LazyColumn(contentPadding = pad(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(LocalLang.current.pick("Measurements", "القياسات"), LocalLang.current.pick("Your measurement history", "سجل القياسات")) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr(S.everyFriday), Modifier.weight(1f))
                Switch(s.measurementsOn, { on -> vm.updateSettings { it.copy(measurementsOn = on) } })
            }
        }
        item {
            AppCard {
                Text("📏 ${LocalDate.ofEpochDay(today).format(DateTimeFormatter.ofPattern("d MMM yyyy"))} (cm)", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(tr(S.waist), waist, { waist = it.take(5) }, Modifier.weight(1f))
                    NumberField(tr(S.hip), hip, { hip = it.take(5) }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(tr(S.chest), chest, { chest = it.take(5) }, Modifier.weight(1f))
                    NumberField(tr(S.arm), arm, { arm = it.take(5) }, Modifier.weight(1f))
                    NumberField(tr(S.thigh), thigh, { thigh = it.take(5) }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        val uri: Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", photoFile)
                        camera.launch(uri)
                    }) { Text("📸 ${tr(S.progressPhoto)}") }
                    Spacer(Modifier.width(8.dp))
                    photoPath?.let { PhotoThumb(it, 64) }
                }
                Text(tr(S.photoPrivate), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    vm.saveMeasurement(Measurement(today, waist.toDoubleOrNull(), chest.toDoubleOrNull(), arm.toDoubleOrNull(),
                        hip.toDoubleOrNull(), thigh.toDoubleOrNull(), photoPath))
                }, modifier = Modifier.fillMaxWidth()) { Text(tr(S.addMeasurement)) }
            }
        }
        val history = list.sortedByDescending { it.epochDay }
        items(history, key = { it.epochDay }) { m ->
            val prev = list.filter { it.epochDay < m.epochDay }.maxByOrNull { it.epochDay }
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(LocalDate.ofEpochDay(m.epochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy")), Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold)
                    m.photoPath?.let { PhotoThumb(it, 48) }
                    IconButton(onClick = { vm.deleteMeasurement(m) }) { Icon(Icons.Default.Delete, tr(S.delete)) }
                }
                listOf(S.waist to (m.waistCm to prev?.waistCm), S.hip to (m.hipCm to prev?.hipCm), S.chest to (m.chestCm to prev?.chestCm),
                    S.arm to (m.armCm to prev?.armCm), S.thigh to (m.thighCm to prev?.thighCm)).forEach { (label, pair) ->
                    val (v, p) = pair
                    if (v != null) {
                        val d = if (p != null) v - p else null
                        StatRow(tr(label), "${fmt(v)} cm" + (d?.let { if (it == 0.0) "" else "  (${if (it > 0) "+" else ""}${fmt(it)})" } ?: ""))
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoThumb(path: String, sizeDp: Int) {
    val bmp = remember(path) {
        runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 8 }) }.getOrNull()
    } ?: return
    Image(bmp.asImageBitmap(), null, Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
}

// ============================== Recipes ==============================
@Composable
fun RecipesScreen(vm: AppVM, padding: PaddingValues, onEdit: (Long) -> Unit) {
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    val items by vm.recipeItems.collectAsStateWithLifecycle()
    LazyColumn(contentPadding = pad(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(LocalLang.current.pick("Recipe studio", "استوديو الوصفات"), LocalLang.current.pick("Create and manage recipes", "صمّم وادِر وصفاتك")) }
        item { Button(onClick = { onEdit(0) }, modifier = Modifier.fillMaxWidth()) { Text("+ ${tr(S.newRecipe)}") } }
        if (recipes.isEmpty()) item { Text(tr(S.noRecipes), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(recipes, key = { it.id }) { r ->
            val mine = items.filter { it.recipeId == r.id }
            val per = mine.sumOf { it.kcal } / r.servings.coerceAtLeast(1)
            AppCard(modifier = Modifier.clickable { onEdit(r.id) }) {
                Text("🍲 ${r.name}", fontWeight = FontWeight.SemiBold)
                Text("${per.roundToInt()} ${tr(S.kcal)} ${tr(S.perServing)} · ${r.servings} ${tr(S.servings)}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private data class DraftIngredient(val food: Food, val qty: Double, val unit: String) {
    val grams get() = food.gramsFor(unit, qty)
    val kcal get() = food.kcal * grams / 100
}

@Composable
fun RecipeEditor(vm: AppVM, recipeId: Long, padding: PaddingValues, onDone: () -> Unit) {
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    val allItems by vm.recipeItems.collectAsStateWithLifecycle()
    val existing = recipes.firstOrNull { it.id == recipeId }
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var servings by rememberSaveable(existing?.id) { mutableStateOf(existing?.servings ?: 4) }
    var ingredients by remember(existing?.id, allItems.size) {
        mutableStateOf(allItems.filter { it.recipeId == recipeId }.mapNotNull { ri ->
            FoodDb.byId[ri.foodId]?.let { DraftIngredient(it, ri.qty, ri.unit) }
        })
    }
    var query by remember { mutableStateOf("") }
    val lang = LocalLang.current
    LazyColumn(contentPadding = pad(padding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { BentoHeader(LocalLang.current.pick("Your recipe", "وصفتك"), LocalLang.current.pick("Ingredients & details", "المكونات والتفاصيل")) }
        item {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(tr(S.recipeName)) }, singleLine = true)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr(S.servings), Modifier.weight(1f))
                IconButton(onClick = { servings = (servings - 1).coerceAtLeast(1) }) { Icon(Icons.Default.Remove, null) }
                Text("$servings", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { servings = (servings + 1).coerceAtMost(50) }) { Icon(Icons.Default.Add, null) }
            }
        }
        item { SectionTitle(tr(S.ingredients)) }
        items(ingredients.size) { i ->
            val d = ingredients[i]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(d.food.name(lang), fontWeight = FontWeight.Medium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        val step = if (d.unit == "g") 50.0 else 0.5
                        IconButton(onClick = { ingredients = ingredients.toMutableList().also { it[i] = d.copy(qty = (d.qty - step).coerceAtLeast(step)) } }) {
                            Icon(Icons.Default.Remove, null)
                        }
                        Text(fmt(d.qty))
                        IconButton(onClick = { ingredients = ingredients.toMutableList().also { it[i] = d.copy(qty = d.qty + step) } }) {
                            Icon(Icons.Default.Add, null)
                        }
                        d.food.units.forEach { (u, _) ->
                            FilterChip(selected = d.unit == u, onClick = { ingredients = ingredients.toMutableList().also { it[i] = d.copy(unit = u) } },
                                label = { Text(Units.label(u, lang)) }, modifier = Modifier.padding(end = 4.dp))
                        }
                    }
                }
                Text("${d.kcal.roundToInt()}", fontWeight = FontWeight.Bold)
                IconButton(onClick = { ingredients = ingredients.filterIndexed { j, _ -> j != i } }) { Icon(Icons.Default.Delete, tr(S.delete)) }
            }
            HorizontalDivider()
        }
        item {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("+ ${tr(S.addIngredient)}") }, singleLine = true)
        }
        if (query.isNotBlank()) items(FoodDb.search(query, 8), key = { "s_" + it.id }) { f ->
            Text(f.name(lang), Modifier.fillMaxWidth().clickable {
                ingredients = ingredients + DraftIngredient(f, 1.0, f.units.first().first); query = ""
            }.padding(vertical = 10.dp))
        }
        item {
            val total = ingredients.sumOf { it.kcal }
            AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
                StatRow(tr(S.total), "${total.roundToInt()} ${tr(S.kcal)}")
                StatRow(tr(S.perServing), "${(total / servings).roundToInt()} ${tr(S.kcal)}")
            }
            Spacer(Modifier.height(8.dp))
            Button(enabled = name.isNotBlank() && ingredients.isNotEmpty(), modifier = Modifier.fillMaxWidth(), onClick = {
                val items = ingredients.map { d ->
                    val k = d.grams / 100
                    RecipeItem(recipeId = recipeId, foodId = d.food.id, name = d.food.ar + "|" + d.food.en, qty = d.qty, unit = d.unit,
                        grams = d.grams, kcal = d.food.kcal * k, protein = d.food.p * k, carbs = d.food.c * k, fat = d.food.f * k)
                }
                vm.saveRecipe(Recipe(id = recipeId, name = name.trim(), servings = servings), items) { onDone() }
            }) { Text(tr(S.save)) }
            if (existing != null) TextButton(onClick = { vm.deleteRecipe(existing.id); onDone() }) { Text(tr(S.delete), color = Red) }
        }
    }
}

// ============================== Challenges ==============================
@Composable
fun ChallengesCard(list: List<ChallengeProgress>) {
    AppCard {
        Text("🏆 ${tr(S.challengesTitle)}", fontWeight = FontWeight.SemiBold)
        list.forEach { c ->
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${c.def.emoji} ${tr(c.def.name)}", Modifier.weight(1f))
                Text(if (c.complete) "✅ +${c.def.xp} XP" else "${c.done}/${c.def.goal}", fontWeight = FontWeight.SemiBold)
            }
            androidx.compose.material3.LinearProgressIndicator(
                progress = { c.done.toFloat() / c.def.goal }, modifier = Modifier.fillMaxWidth().height(6.dp),
                color = if (c.complete) Green else Amber, drawStopIndicator = {},
            )
        }
    }
}
