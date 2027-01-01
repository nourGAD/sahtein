package com.nourgad.sahtein.shared

import androidx.compose.runtime.Composable

/** Opens the camera or photo library and returns the picture as base64 JPEG (max 1024 px), or null. */
interface PhotoPicker {
    val cameraAvailable: Boolean
    fun pick(camera: Boolean)
}

@Composable
expect fun rememberPhotoPicker(onPhoto: (String?) -> Unit): PhotoPicker

/** A local notification: daily at hour:minute, or once on [epochDay] when it is set. */
data class Reminder(val id: String, val hour: Int, val minute: Int, val title: String, val body: String, val epochDay: Long? = null)

expect object Reminders {
    /** Asks for permission once, then replaces all Sahtein reminders with [items]. */
    fun schedule(items: List<Reminder>, onResult: (granted: Boolean) -> Unit)
    fun cancelAll()
}

/** Opens the system share sheet (WhatsApp, Mail, Notes, Print, Save to Files…). */
expect fun shareText(text: String)

/** Shares a small text file, e.g. a backup. */
expect fun shareFile(fileName: String, content: String)

/** Lets the user pick a text file (e.g. a backup) and returns its contents, or null. */
interface FilePicker { fun pick() }

@Composable
expect fun rememberFilePicker(onText: (String?) -> Unit): FilePicker

/** Camera barcode scanner; returns the code (EAN/UPC) or null if cancelled. */
interface BarcodeScanner { val available: Boolean; fun scan() }

@Composable
expect fun rememberBarcodeScanner(onCode: (String?) -> Unit): BarcodeScanner

/** Asks the store to show its rating prompt (the system decides whether to show it). */
expect fun requestStoreReview()

/** Read-only steps (today) and sleep (last 24 h) from the phone's health app. */
expect object HealthData {
    val available: Boolean
    /** Asks permission the first time, then reads. Calls back on the main thread; null = not allowed / no data. */
    fun read(onResult: (steps: Int?, sleepMinutes: Int?) -> Unit)
}

/** The app's version name, e.g. "1.2.0". */
expect fun appVersion(): String

/** Native "Sign in with Apple". Calls back with the identity token (and name the first time), or nulls. */
expect object AppleSignIn {
    val available: Boolean
    fun start(onResult: (idToken: String?, name: String?) -> Unit)
}

/** Opens a secure browser sheet for [url] and returns the redirect URL that uses [callbackScheme], or null. */
expect fun webAuth(url: String, callbackScheme: String, onResult: (String?) -> Unit)

/** Turns simple HTML into a PDF file and opens the share sheet (save, print, WhatsApp…). */
expect fun sharePdf(fileName: String, html: String)

/** Decodes a base64 JPEG/PNG (as the photo picker returns) into an image, or null. */
expect fun decodeBase64Image(base64: String): androidx.compose.ui.graphics.ImageBitmap?

/** Small secrets (the sign-in token): the iOS Keychain on iPhone. */
expect object SecureStore {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

/** Apple DeviceCheck token (base64), or null when unsupported. */
expect fun deviceCheckToken(onToken: (String?) -> Unit)
