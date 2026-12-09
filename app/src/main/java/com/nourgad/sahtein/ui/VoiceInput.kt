package com.nourgad.sahtein.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nourgad.sahtein.domain.LangCtx
import com.nourgad.sahtein.domain.S

/**
 * Speech to text inside the app (shows what it hears live). Uses Google's recogniser when installed, because
 * some phones' default voice service ignores Arabic or returns nothing; falls back to the system voice dialog.
 */
class VoiceController internal constructor(
    private val context: Context,
    private val lang: LangCtx,
    private val onText: (String) -> Unit,
) {
    var listening by mutableStateOf(false)
    var partial by mutableStateOf("")
    var level by mutableFloatStateOf(0f)
    var error by mutableStateOf<String?>(null)
    private var recognizer: SpeechRecognizer? = null
    internal var fallback: (() -> Unit)? = null

    private fun googleService(): ComponentName? {
        val cn = ComponentName("com.google.android.googlequicksearchbox", "com.google.android.voicesearch.serviceapi.GoogleRecognitionService")
        return try {
            context.packageManager.getServiceInfo(cn, 0); cn
        } catch (_: Exception) { null }
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (lang.arabic) "ar-EG" else "en-US")
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (lang.arabic) "ar-EG" else "en-US")
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, lang.t(S.speak))
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)

    internal fun systemIntent() = intent()

    internal fun startListening() {
        error = null
        partial = ""
        val google = googleService()
        if (google == null && !SpeechRecognizer.isRecognitionAvailable(context)) {
            fallback?.invoke(); return
        }
        recognizer?.destroy()
        val r = if (google != null) SpeechRecognizer.createSpeechRecognizer(context, google)
        else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { partial = it }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                listening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().ifBlank { partial }
                if (text.isNotBlank()) { onText(text); partial = "" } else error = lang.t(S.voiceNothing)
            }
            override fun onError(code: Int) {
                listening = false
                if (partial.isNotBlank()) { onText(partial); partial = ""; return }
                error = when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> lang.t(S.voiceNothing)
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> lang.t(S.voiceNetwork)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> lang.t(S.voicePermission)
                    else -> null
                }
                // Unknown failure of the in-app recogniser: use the system dialog instead.
                if (error == null) fallback?.invoke()
            }
        })
        listening = true
        r.startListening(intent())
    }

    fun stop() {
        recognizer?.stopListening()
    }

    fun cancel() {
        recognizer?.cancel()
        listening = false
        partial = ""
        error = null
    }

    internal fun destroy() {
        recognizer?.destroy()
        recognizer = null
    }
}

@Composable
fun rememberVoice(onText: (String) -> Unit): Pair<VoiceController, () -> Unit> {
    val ctx = LocalContext.current
    val lang = LocalLang.current
    val vc = remember(lang) { VoiceController(ctx, lang, onText) }
    val system = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onText)
        }
    }
    vc.fallback = {
        vc.cancel()
        try { system.launch(vc.systemIntent()) } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, lang.t(S.voiceUnavailable), Toast.LENGTH_LONG).show()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vc.startListening() else vc.fallback?.invoke()
    }
    DisposableEffect(vc) { onDispose { vc.destroy() } }
    val start = {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vc.startListening()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    if (vc.listening || vc.error != null) VoiceDialog(vc, onRetry = start)
    return vc to start
}

@Composable
private fun VoiceDialog(vc: VoiceController, onRetry: () -> Unit) {
    AlertDialog(
        onDismissRequest = { vc.cancel() },
        title = { Text(if (vc.listening) "🎤 ${tr(S.listening)}" else "🎤") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (vc.listening) {
                    LinearProgressIndicator(progress = { 0.15f + vc.level * 0.85f }, modifier = Modifier.fillMaxWidth())
                    Text(vc.partial.ifBlank { tr(S.voiceHint) }, style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                } else {
                    Text(vc.error.orEmpty())
                }
            }
        },
        confirmButton = {
            if (vc.listening) Button(onClick = { vc.stop() }) { Text(tr(S.voiceDone)) }
            else Button(onClick = onRetry) { Text(tr(S.tryAgain)) }
        },
        dismissButton = { TextButton(onClick = { vc.cancel() }) { Text(tr(S.cancel)) } },
    )
}
