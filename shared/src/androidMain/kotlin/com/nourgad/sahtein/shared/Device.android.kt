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
