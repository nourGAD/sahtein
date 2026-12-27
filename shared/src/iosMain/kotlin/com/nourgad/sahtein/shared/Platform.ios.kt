package com.nourgad.sahtein.shared

import platform.Foundation.NSUserDefaults

actual class LocalStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    actual fun get(key: String): String? = defaults.stringForKey("sahtein.$key")
    actual fun put(key: String, value: String) { defaults.setObject(value, "sahtein.$key") }
    actual fun remove(key: String) { defaults.removeObjectForKey("sahtein.$key") }
    actual fun keys(): List<String> =
        defaults.dictionaryRepresentation().keys.mapNotNull { (it as? String)?.takeIf { k -> k.startsWith("sahtein.") }?.removePrefix("sahtein.") }
}
