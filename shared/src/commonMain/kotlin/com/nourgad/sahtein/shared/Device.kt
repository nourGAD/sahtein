package com.nourgad.sahtein.shared

import androidx.compose.runtime.Composable

/** Opens the camera or photo library and returns the picture as base64 JPEG (max 1024 px), or null. */
interface PhotoPicker {
    val cameraAvailable: Boolean
    fun pick(camera: Boolean)
}

@Composable
expect fun rememberPhotoPicker(onPhoto: (String?) -> Unit): PhotoPicker

/** One daily local notification. */
data class Reminder(val id: String, val hour: Int, val minute: Int, val title: String, val body: String)

expect object Reminders {
    /** Asks for permission once, then replaces all Sahtein reminders with [items]. */
    fun schedule(items: List<Reminder>, onResult: (granted: Boolean) -> Unit)
    fun cancelAll()
}
