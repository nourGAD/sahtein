package com.nourgad.sahtein.shared

import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

actual class LocalStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    actual fun get(key: String): String? = defaults.stringForKey("sahtein.$key")
    actual fun put(key: String, value: String) { defaults.setObject(value, "sahtein.$key") }
    actual fun remove(key: String) { defaults.removeObjectForKey("sahtein.$key") }
}

/** Called from Swift with the deep-link host (calories/workout/plan) or null. */
fun MainViewController(deepLinkHost: String?): UIViewController =
    ComposeUIViewController { SahteinApp(tabForDeepLink(deepLinkHost)) }
