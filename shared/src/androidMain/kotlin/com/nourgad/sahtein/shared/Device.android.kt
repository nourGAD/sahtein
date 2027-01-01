package com.nourgad.sahtein.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap

/** Camera (full-size via FileProvider "<package>.files", cache/photos/) or photo library; returns base64 JPEG, max 1024 px. */
@Composable
actual fun rememberPhotoPicker(onPhoto: (String?) -> Unit): PhotoPicker {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val cb = androidx.compose.runtime.rememberUpdatedState(onPhoto)
    val photoFile = remember { java.io.File(ctx.cacheDir, "photos").apply { mkdirs() }.resolve("shared_pick.jpg") }
    val photoUri = remember { androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", photoFile) }
    fun finish(uri: android.net.Uri?) = cb.value(uri?.let { encodeJpeg(ctx, it) })
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        finish(if (ok) photoUri else null)
    }
    val library = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri -> finish(uri) }
    return remember {
        object : PhotoPicker {
            override val cameraAvailable = ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)
            override fun pick(camera: Boolean) {
                runCatching {
                    if (camera) cameraLaunch(photoUri) else library.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.onFailure { cb.value(null) }
            }
            private fun cameraLaunch(u: android.net.Uri) = camera.launch(u)
        }
    }
}

private fun encodeJpeg(ctx: android.content.Context, uri: android.net.Uri): String? = runCatching {
    val src = ctx.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it) }
    val scale = minOf(1f, 1024f / maxOf(src.width, src.height))
    val bmp = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true) else src
    val out = java.io.ByteArrayOutputStream()
    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
    android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
}.getOrNull()

actual fun decodeBase64Image(base64: String): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    val b = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
    android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size).asImageBitmap()
}.getOrNull()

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

actual fun deviceCheckToken(onToken: (String?) -> Unit) = onToken(null)
