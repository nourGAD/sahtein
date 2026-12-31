package com.nourgad.sahtein.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.data.Profile
import com.nourgad.sahtein.domain.Exercise
import com.nourgad.sahtein.domain.ExerciseDb
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.MuscleGroup
import com.nourgad.sahtein.domain.Place
import com.nourgad.sahtein.domain.S
import com.nourgad.sahtein.domain.WorkoutPlans
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun WorkoutsScreen(
    profile: Profile, padding: PaddingValues, place: Place, onPlace: (Place) -> Unit,
    onMuscle: (Muscle) -> Unit, onPlan: (String) -> Unit, hasActive: Boolean, onResume: () -> Unit, onCustom: () -> Unit,
    trained: Set<Muscle> = emptySet(),
    custom: com.nourgad.sahtein.domain.CustomExerciseStore? = null, onExercise: (String) -> Unit = {},
) {
    val rec = WorkoutPlans.recommended(profile.female, place)
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Segmented(listOf(Place.GYM to "🏋️ ${tr(S.gym)}", Place.HOME to "🏠 ${tr(S.home)}"), place, onPlace) }
        if (hasActive) item {
            Button(onClick = onResume, modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.large) {
                Text("▶  " + LocalLang.current.pick("Resume your workout", "كمّل تمرينك"), style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            val l = LocalLang.current
            AppCard(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.clickable { onPlan(rec.id) }) {
                Text(tr(S.recommended), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(tr(rec.name), style = MaterialTheme.typography.headlineSmall)
                Text("${rec.perWeek}× / ${l.pick("week", "أسبوع")} · ${rec.days.size} ${l.pick("day types", "أنواع أيام")}",
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onPlan(rec.id) }, modifier = Modifier.fillMaxWidth()) { Text(l.pick("Open plan", "افتح البرنامج")) }
            }
        }
        item {
            val l = LocalLang.current
            val c = MaterialTheme.colorScheme
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    "${trained.size}/${Muscle.entries.size}" to l.pick("muscles this week", "عضلات الأسبوع"),
                    "${ExerciseDb.all.count { it.place == place }}" to l.pick("exercises", "تمرين"),
                    "${WorkoutPlans.all.count { it.place == place }}" to l.pick("programs", "برنامج"),
                ).forEach { (v, label) ->
                    Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(c.surfaceVariant).padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v, style = MaterialTheme.typography.titleLarge, color = c.primary)
                        Text(label, style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                    }
                }
            }
        }
        item { BodyMap(onMuscle = onMuscle, trained = trained) }
        item { OutlinedButton(onClick = onCustom, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(LocalLang.current.pick("Build my own workout", "صمّم تمرينك بنفسك")) } }
        if (custom != null) item { MyExercisesCard(custom, place, onExercise) }
        item { SectionTitle(tr(S.plans)) }
        WorkoutPlans.all.filter { it.place == place && it.id != rec.id }.forEach { p ->
            item {
                AppCard(modifier = Modifier.clickable { onPlan(p.id) }) {
                    Text(tr(p.name), fontWeight = FontWeight.SemiBold)
                    Text("${p.perWeek}× / ${LocalLang.current.pick("week", "أسبوع")}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { SectionTitle(tr(S.muscles)) }
        MuscleGroup.entries.forEach { g ->
            item { Text(tr(g.label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
            val ms = Muscle.entries.filter { it.group == g }
            ms.chunked(2).forEach { pair ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { m ->
                            AppCard(modifier = Modifier.weight(1f).clickable { onMuscle(m) }) {
                                Text(m.emoji, style = MaterialTheme.typography.headlineSmall)
                                Text(tr(m.label), fontWeight = FontWeight.SemiBold)
                                Text("${ExerciseDb.forMuscle(m, place).size} ${LocalLang.current.pick("exercises", "تمارين")}",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun MuscleScreen(muscle: Muscle, place: Place, padding: PaddingValues, onExercise: (String) -> Unit) {
    val lang = LocalLang.current
    val list = ExerciseDb.forMuscle(muscle, place)
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("${muscle.emoji} ${tr(muscle.label)} · ${if (place == Place.GYM) tr(S.gym) else tr(S.home)}",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item { MuscleFocusCard(muscle) }
        list.forEach { e ->
            item {
                AppCard(modifier = Modifier.clickable { onExercise(e.id) }) {
                    Text(tr(e.name), fontWeight = FontWeight.SemiBold)
                    Text("${tr(e.equipment)} · ${levelLabel(e.level, lang.arabic)} · ${e.sets} × ${e.reps}",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

fun levelLabel(level: Int, arabic: Boolean) = when (level) {
    1 -> if (arabic) "مبتدئ" else "Beginner"
    2 -> if (arabic) "متوسط" else "Intermediate"
    else -> if (arabic) "متقدم" else "Advanced"
}

fun openYoutube(context: android.content.Context, e: Exercise, arabic: Boolean = false, search: Boolean = false, uiArabic: Boolean = arabic) {
    val fallback = if (arabic) e.arabicSearchUrl() else e.englishSearchUrl()
    val urls = if (arabic || search) listOf(fallback) else listOf(e.youtubeUrl(), fallback).distinct()
    for (url in urls) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isSuccess) return
    }
    // No YouTube or browser handler: keep the search accessible through the clipboard.
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("YouTube", fallback))
    val message = if (clipboard != null) { if (uiArabic) "تم نسخ رابط البحث" else "Video search link copied" } else { if (uiArabic) "مش متاح تطبيق لفتح الفيديو" else "No app can open this video" }
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

@Composable
fun ExerciseScreen(id: String, padding: PaddingValues, onLogThis: (Exercise) -> Unit, custom: com.nourgad.sahtein.domain.CustomExerciseStore? = null) {
    val e = ExerciseDb.byId[id] ?: return
    val ctx = LocalContext.current
    val lang = LocalLang.current
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BentoHeader(tr(e.name), tr(e.muscle.label), Icons.Default.FitnessCenter)
        }
        if (custom != null && com.nourgad.sahtein.domain.CustomExerciseStore.isCustom(e.id)) item {
            ExercisePhoto(custom, e.id, 220.dp)
            e.steps.firstOrNull()?.let { Text("📝 " + tr(it)) }
            androidx.compose.material3.Button(onClick = { onLogThis(e) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(lang.pick("Log my sets", "سجّل جولاتي"))
            }
        }
        item {
            Button(onClick = { openYoutube(ctx, e, uiArabic = lang.arabic) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(tr(S.watchYoutube))
            }
            androidx.compose.material3.OutlinedButton(onClick = { openYoutube(ctx, e, arabic = true, uiArabic = lang.arabic) }, modifier = Modifier.fillMaxWidth()) {
                Text("🇪🇬 ${tr(S.arabicVideos)}")
            }
            TextButton(onClick = { openYoutube(ctx, e, search = true, uiArabic = lang.arabic) }, modifier = Modifier.fillMaxWidth()) {
                Text(lang.pick("Find another tutorial", "دور على فيديو بديل"))
            }
        }
        item { MuscleFocusCard(e.muscle) }
        com.nourgad.sahtein.domain.Progression.alternatives(e).takeIf { it.isNotEmpty() }?.let { alt ->
            item {
                AppCard {
                    Text(lang.pick("Alternatives", "البدائل"), fontWeight = FontWeight.SemiBold)
                    alt.forEach { Text("• ${tr(it.name)} · ${tr(it.equipment)}", Modifier.padding(top = 4.dp)) }
                }
            }
        }
        item {
            AppCard {
                StatRow(tr(S.equipment), tr(e.equipment))
                StatRow(tr(S.level), levelLabel(e.level, lang.arabic))
                StatRow(tr(S.setsReps), "${e.sets} × ${e.reps}")
                StatRow(tr(S.rest), "${e.restSec} s")
            }
        }
        item {
            AppCard {
                Text(tr(S.steps), fontWeight = FontWeight.SemiBold)
                e.steps.forEachIndexed { i, s -> Text("${i + 1}. ${tr(s)}", Modifier.padding(top = 6.dp)) }
            }
        }
        item {
            AppCard(color = Red.copy(alpha = 0.08f)) {
                Text("⚠️ ${tr(S.mistakes)}", fontWeight = FontWeight.SemiBold)
                e.avoid.forEach { Text("• ${tr(it)}", Modifier.padding(top = 6.dp)) }
            }
        }
        item {
            OutlinedButton(onClick = { onLogThis(e) }, modifier = Modifier.fillMaxWidth()) { Text(tr(S.logThis)) }
        }
    }
}

@Composable
fun PlanScreen(planId: String, padding: PaddingValues, onStart: (String, List<String>) -> Unit, onExercise: (String) -> Unit) {
    val plan = WorkoutPlans.byId[planId] ?: return
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BentoHeader(tr(plan.name), "${plan.perWeek}× / ${LocalLang.current.pick("week", "أسبوع")}", Icons.Default.FitnessCenter)
        }
        plan.days.forEach { d ->
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(d.title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val title = "${tr(plan.name)} · ${tr(d.title)}"
                        Button(onClick = { onStart(title, d.exerciseIds) }) { Text(tr(S.startWorkout)) }
                    }
                    d.exerciseIds.mapNotNull { ExerciseDb.byId[it] }.forEach { e ->
                        Row(Modifier.fillMaxWidth().clickable { onExercise(e.id) }.padding(vertical = 6.dp)) {
                            Text(tr(e.name), Modifier.weight(1f))
                            Text("${e.sets} × ${e.reps}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveWorkoutScreen(vm: AppVM, padding: PaddingValues, onDone: () -> Unit) {
    val lang = LocalLang.current
    val ctx = LocalContext.current
    var restLeft by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(restLeft) {
        if (restLeft > 0) { delay(1000); restLeft-- }
    }
    val groups = vm.activeSets.groupBy { it.exerciseId }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { BentoHeader(LocalLang.current.pick("Workout session", "جلسة التمرين"), LocalLang.current.pick("Sets, rest & video tutorials", "مجموعات وراحة وفيديوهات")) }
        item {
            Text(vm.activeTitle.value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⏱ ${tr(S.restTimer)}: ", Modifier.weight(1f))
                if (restLeft > 0) Text("${restLeft}s", style = MaterialTheme.typography.titleLarge, color = Green)
                TextButton(onClick = { restLeft = 60 }) { Text("60s") }
                TextButton(onClick = { restLeft = 90 }) { Text("90s") }
            }
        }
        groups.forEach { (exId, rows) ->
            val e = ExerciseDb.byId[exId] ?: return@forEach
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(e.name), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { openYoutube(ctx, e, uiArabic = lang.arabic) }) { Icon(Icons.Default.PlayArrow, tr(S.watchYoutube)) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(e.muscle.label), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        TextButton(onClick = { openYoutube(ctx, e, arabic = lang.arabic, search = true) }) { Text(lang.pick("Other videos", "فيديوهات بديلة")) }
                    }
                    val last = vm.lastSets.value[exId].orEmpty()
                    val perHand = com.nourgad.sahtein.domain.Progression.isDumbbell(e)
                    var info by rememberSaveable(exId) { androidx.compose.runtime.mutableStateOf(false) }
                    TextButton(onClick = { info = !info }, contentPadding = PaddingValues(0.dp)) {
                        Text(if (info) lang.pick("Hide exercise info ▴", "اخفي معلومات التمرين ▴") else lang.pick("Exercise info ▾", "معلومات التمرين ▾"))
                    }
                    if (info) ExerciseInfo(e)
                    if (last.isNotEmpty()) Text("${tr(S.previous)}: " + last.joinToString("  ") { "${it.reps}×${fmt(it.weightKg)}" } +
                        if (perHand) lang.pick(" (kg each hand)", " (كجم لكل إيد)") else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val lastEntries = last.map { com.nourgad.sahtein.domain.SetEntry(it.reps, it.weightKg) }
                    SuggestionLine(e, lastEntries)
                    val doneNow = rows.filter { it.done.value }.mapNotNull { r -> r.reps.value.toIntOrNull()?.let { com.nourgad.sahtein.domain.SetEntry(it, r.kg.value.toDoubleOrNull() ?: 0.0) } }
                    CompareLine(e, doneNow, lastEntries)
                    rows.forEachIndexed { i, s ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${i + 1}", Modifier.width(20.dp))
                            OutlinedTextField(s.reps.value, { v -> s.reps.value = v.filter { it.isDigit() }.take(3); vm.persistWorkoutDraft() }, Modifier.weight(1f),
                                label = { Text(tr(S.reps)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            OutlinedTextField(s.kg.value, { v -> s.kg.value = v.filter { it.isDigit() || it == '.' }.take(5); vm.persistWorkoutDraft() }, Modifier.weight(1f),
                                label = { Text(if (perHand) lang.pick("kg/hand", "كجم/إيد") else tr(S.kg)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                            Checkbox(checked = s.done.value, onCheckedChange = {
                                s.done.value = it
                                vm.persistWorkoutDraft()
                                if (it) restLeft = e.restSec
                            })
                        }
                    }
                    TextButton(onClick = { vm.addSet(exId) }) { Text("+ ${tr(S.addSet)}") }
                }
            }
        }
        item {
            MuscleLoadCard(com.nourgad.sahtein.domain.Progression.muscleLoad(
                vm.activeSets.filter { it.done.value }.groupingBy { it.exerciseId }.eachCount()))
        }
        item {
            Spacer(Modifier.height(4.dp))
            Button(onClick = {
                vm.finishWorkout { kcal ->
                    Toast.makeText(ctx, "${lang.t(S.workoutSaved)} · ${kcal.roundToInt()} ${lang.t(S.kcal)} ${lang.t(S.burned)}", Toast.LENGTH_LONG).show()
                    onDone()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(tr(S.finish)) }
        }
    }
}
