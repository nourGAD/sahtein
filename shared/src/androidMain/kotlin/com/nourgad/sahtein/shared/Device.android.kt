package com.nourgad.sahtein.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

// The Android app has its own camera and reminder code; these are only here so the shared module compiles.
@Composable
actual fun rememberPhotoPicker(onPhoto: (String?) -> Unit): PhotoPicker = remember {
    object : PhotoPicker {
        override val cameraAvailable = false
        override fun pick(camera: Boolean) = onPhoto(null)
    }
}

actual object Reminders {
    actual fun schedule(items: List<Reminder>, onResult: (granted: Boolean) -> Unit) = onResult(false)
    actual fun cancelAll() {}
}

actual fun shareText(text: String) {}
actual fun shareFile(fileName: String, content: String) {}

@Composable
actual fun rememberFilePicker(onText: (String?) -> Unit): FilePicker = remember { object : FilePicker { override fun pick() = onText(null) } }

@Composable
actual fun rememberBarcodeScanner(onCode: (String?) -> Unit): BarcodeScanner =
    remember { object : BarcodeScanner { override val available = false; override fun scan() = onCode(null) } }

actual fun requestStoreReview() {}

actual object HealthData {
    actual val available = false
    actual fun read(onResult: (steps: Int?, sleepMinutes: Int?) -> Unit) = onResult(null, null)
}

actual fun appVersion(): String = ""

actual object AppleSignIn {
    actual val available = false
    actual fun start(onResult: (idToken: String?, name: String?) -> Unit) = onResult(null, null)
}

actual fun webAuth(url: String, callbackScheme: String, onResult: (String?) -> Unit) = onResult(null)

actual fun sharePdf(fileName: String, html: String) {}
