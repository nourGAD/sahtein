package com.nourgad.sahtein.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.nourgad.sahtein.data.AiAnswer
import com.nourgad.sahtein.data.AiClient
import com.nourgad.sahtein.data.AiItem
import com.nourgad.sahtein.data.AiResult
import com.nourgad.sahtein.domain.S
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private sealed interface AiUi {
    data object Idle : AiUi
    data class Loading(val photo: Boolean) : AiUi
    data class Questions(val answer: AiAnswer) : AiUi
    data class Result(val answer: AiAnswer) : AiUi
    data object Resting : AiUi
    data class Problem(val busy: Boolean) : AiUi
}

/**
 * Photo / free-text logging with Gemini through our server.
 * When the daily AI limit is used up it says "come back tomorrow" and sends the user to normal logging.
 */
@Composable
fun AiTab(vm: AppVM, day: Long, slotId: Long, mealName: String, onLogNormally: () -> Unit) {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    val scope = rememberCoroutineScope()
    var ui by remember { mutableStateOf<AiUi>(if (vm.ai.configured) AiUi.Idle else AiUi.Resting) }
    var text by rememberSaveable { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) } // base64 JPEG of the last photo
    var label by remember { mutableStateOf(false) } // last photo was a nutrition label
    val quota = vm.aiQuota.value

    LaunchedEffect(Unit) { vm.refreshQuota() }
    LaunchedEffect(quota) { if (quota != null && !quota.available && ui == AiUi.Idle) ui = AiUi.Resting }

    fun handle(r: AiResult) {
        ui = when (r) {
            is AiResult.Ok -> {
                vm.aiQuota.value = r.answer.quota
                when {
                    r.answer.items.isEmpty() && r.answer.questions.isEmpty() -> AiUi.Problem(busy = false)
                    r.answer.questions.isNotEmpty() -> AiUi.Questions(r.answer)
                    else -> AiUi.Result(r.answer)
                }
            }
            is AiResult.Resting -> { vm.aiQuota.value = r.quota; AiUi.Resting }
            AiResult.Busy -> AiUi.Problem(busy = true)
            AiResult.Offline -> AiUi.Problem(busy = false)
            AiResult.NotConfigured -> AiUi.Resting
        }
    }

    fun analyzePhoto(uri: Uri) {
        ui = AiUi.Loading(photo = true)
        scope.launch {
            val b64 = withContext(Dispatchers.IO) { runCatching { AiClient.encodePhoto(ctx, uri) }.getOrNull() }
            if (b64 == null) { ui = AiUi.Problem(busy = false); return@launch }
            photo = b64
            handle(vm.ai.analyzePhoto(b64, text, mealName, label))
        }
    }

    fun analyzeText() {
        if (text.isBlank()) return
        photo = null
        label = false
        ui = AiUi.Loading(photo = false)
        scope.launch { handle(vm.ai.analyzeText(text, mealName)) }
    }

    // Camera: full-size photo into our cache folder.
    val photoFile = remember { File(File(ctx.cacheDir, "photos").apply { mkdirs() }, "meal.jpg") }
    val photoUri = remember { FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", photoFile) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) analyzePhoto(photoUri) }
    val labelCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) { label = true; analyzePhoto(photoUri) } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) analyzePhoto(uri) }
    val startVoice = rememberVoice { text = it; analyzeText() }.second

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BentoHeader(LocalLang.current.pick("AI meal scanner", "ماسح الوجبات الذكي"), LocalLang.current.pick("Photo, gallery or text", "صورة أو معرض أو كتابة")) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr(S.aiLeft), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                if (quota != null) Pill("✨ ${(quota.limit - quota.used).coerceAtLeast(0)} / ${quota.limit}", Purple)
            }
        }
        when (val s = ui) {
            AiUi.Idle -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BigAction("📸", tr(S.takePhoto), Modifier.weight(1f)) {
                            label = false
                            try { camera.launch(photoUri) } catch (_: ActivityNotFoundException) {}
                        }
                        BigAction("🖼️", tr(S.fromGallery), Modifier.weight(1f)) {
                            label = false
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = { try { labelCamera.launch(photoUri) } catch (_: ActivityNotFoundException) {} }, modifier = Modifier.fillMaxWidth()) {
                        Text("🏷️ " + lang.pick("Scan a nutrition label", "صوّر ملصق القيم الغذائية"))
                    }
                    Text(lang.pick("For packaged food: photograph the nutrition table on the pack. Write how much you ate (e.g. \"half the pack\") for a better result.",
                        "للأكل المعلّب: صوّر جدول القيم الغذائية اللي على الباكو. واكتب أكلت قد إيه (مثلاً \"نص الباكو\") عشان النتيجة تبقى أدق."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    OutlinedTextField(
                        text, { text = it }, Modifier.fillMaxWidth(), minLines = 2,
                        placeholder = { Text(tr(S.describeMeal)) },
                        supportingText = { Text(tr(S.photoNote), style = MaterialTheme.typography.bodySmall) },
                        trailingIcon = {
                            IconButton(onClick = { startVoice() }) { Icon(Icons.Default.Mic, tr(S.speak)) }
                        },
                    )
                }
                item {
                    Button(onClick = { analyzeText() }, enabled = text.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        Text("✨ ${tr(S.analyse)}")
                    }
                }
            }
            is AiUi.Loading -> item { LoadingCard(if (s.photo) tr(S.looking) else tr(S.thinking)) }
            is AiUi.Questions -> item {
                QuestionsCard(s.answer, onSkip = { ui = AiUi.Result(s.answer) }, onAnswers = { answers ->
                    ui = AiUi.Loading(photo = photo != null)
                    scope.launch {
                        val r = vm.ai.refine(s.answer.session, photo, text, mealName, s.answer.items, answers, label)
                        // If refining fails, keep the first estimate rather than losing it.
                        if (r is AiResult.Ok) handle(r) else ui = AiUi.Result(s.answer)
                    }
                })
            }
            is AiUi.Result -> item {
                ResultCard(s.answer, onAdd = { items ->
                    vm.addAiItems(day, slotId, items, if (photo != null) "ai_photo" else "ai_text")
                    Toast.makeText(ctx, "✅ ${items.sumOf { it.kcal }.roundToInt()} ${lang.t(S.kcal)}", Toast.LENGTH_SHORT).show()
                    text = ""; photo = null; ui = AiUi.Idle
                }, onCancel = { ui = AiUi.Idle })
            }
            AiUi.Resting -> item {
                AppCard(color = Purple.copy(alpha = 0.10f)) {
                    Text("😴", style = MaterialTheme.typography.displayMedium)
                    Text(tr(S.restingTitle), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(tr(S.restingBody))
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onLogNormally, modifier = Modifier.fillMaxWidth()) { Text(tr(S.logNormally)) }
                }
            }
            is AiUi.Problem -> item {
                AppCard(color = Amber.copy(alpha = 0.12f)) {
                    Text(if (s.busy) tr(S.aiBusy) else tr(S.aiOffline))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { ui = AiUi.Idle }) { Text(tr(S.tryAgain)) }
                        Button(onClick = onLogNormally) { Text(tr(S.logNormally)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BigAction(emoji: String, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.height(110.dp), shape = MaterialTheme.shapes.extraLarge) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(emoji, style = MaterialTheme.typography.headlineMedium)
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LoadingCard(label: String) {
    val t = rememberInfiniteTransition(label = "pulse")
    val s by t.animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "scale")
    AppCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🍽️", style = MaterialTheme.typography.displayMedium, modifier = Modifier.scale(s))
            Spacer(Modifier.height(12.dp))
            Text(label, style = MaterialTheme.typography.titleMedium)
            var seconds by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); seconds++ } }
            Spacer(Modifier.height(6.dp))
            Text(
                if (seconds < 8) tr(S.aiWaitShort) else "${tr(S.aiWaitLong)} ($seconds s)",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (seconds >= 8) {
                Spacer(Modifier.height(10.dp))
                val tip = remember(seconds / 8) { com.nourgad.sahtein.domain.Tips.all.random() }
                Text("💡 ${tr(tip)}", style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun QuestionsCard(answer: AiAnswer, onSkip: () -> Unit, onAnswers: (List<Pair<String, String>>) -> Unit) {
    val lang = LocalLang.current
    val picks = remember(answer) { mutableStateMapOf<String, Int>() }
    AppCard(color = MaterialTheme.colorScheme.primaryContainer) {
        Text("🤔 ${tr(S.quickQuestions)}", fontWeight = FontWeight.Bold)
        answer.questions.forEach { q ->
            Spacer(Modifier.height(12.dp))
            Text(lang.pick(q.en, q.ar.ifBlank { q.en }), fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                q.options.forEachIndexed { i, o ->
                    FilterChip(selected = picks[q.id] == i, onClick = { picks[q.id] = i },
                        label = { Text(lang.pick(o.en, o.ar.ifBlank { o.en })) })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onSkip) { Text(tr(S.skip)) }
            Spacer(Modifier.weight(1f))
            Button(enabled = picks.isNotEmpty(), onClick = {
                onAnswers(answer.questions.mapNotNull { q -> picks[q.id]?.let { q.en to q.options[it].en } })
            }) { Text(tr(S.continueTx)) }
        }
    }
}

@Composable
private fun ResultCard(answer: AiAnswer, onAdd: (List<AiItem>) -> Unit, onCancel: () -> Unit) {
    val lang = LocalLang.current
    var items by remember(answer) { mutableStateOf(answer.items) }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("✨ ${tr(S.aiResult)}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
            IconButton(onClick = onCancel) { Icon(Icons.Default.Close, tr(S.cancel)) }
        }
        Text(tr(S.editHint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        items.forEachIndexed { i, it ->
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(lang.pick(it.nameEn, it.nameAr.ifBlank { it.nameEn }), fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val step = if (it.grams >= 100) 25.0 else 10.0
                        IconButton(onClick = { items = items.toMutableList().also { l -> l[i] = it.withGrams((it.grams - step).coerceAtLeast(step)) } }) {
                            Icon(Icons.Default.Remove, null)
                        }
                        Text("${it.grams.roundToInt()} ${tr(S.g)}")
                        IconButton(onClick = { items = items.toMutableList().also { l -> l[i] = it.withGrams(it.grams + step) } }) {
                            Icon(Icons.Default.Add, null)
                        }
                        if (it.confidence < 0.6) Pill("?", Amber)
                    }
                }
                Text("${it.kcal.roundToInt()}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = { items = items.filterIndexed { j, _ -> j != i } }) { Icon(Icons.Default.Close, tr(S.delete)) }
            }
        }
        val total = items.sumOf { it.kcal }.roundToInt()
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth()) {
            Column {
                Text("${tr(S.total)}: $total ${tr(S.kcal)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (answer.totalHigh > answer.totalLow && items.size == answer.items.size) {
                    Text("${tr(S.range)} ${answer.totalLow}–${answer.totalHigh}", style = MaterialTheme.typography.bodySmall)
                }
                val p = items.sumOf { it.protein }.roundToInt(); val c = items.sumOf { it.carbs }.roundToInt(); val f = items.sumOf { it.fat }.roundToInt()
                Text("${tr(S.protein)} $p · ${tr(S.carbs)} $c · ${tr(S.fat)} $f ${tr(S.g)}", style = MaterialTheme.typography.bodySmall)
                val note = lang.pick(answer.noteEn, answer.noteAr.ifBlank { answer.noteEn })
                if (note.isNotBlank()) Text("💡 $note", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onAdd(items) }, enabled = items.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Text("${tr(S.addAll)} · $total ${tr(S.kcal)}")
        }
    }
}
