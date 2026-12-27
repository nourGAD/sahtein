package com.nourgad.sahtein.shared

/** Phase 1 stub: the Android app still uses Room/Prefs; shared Android UI is
 *  not wired into MainActivity yet, so this only needs to compile. */
actual class LocalStore {
    actual fun get(key: String): String? = memory[key]
    actual fun put(key: String, value: String) { memory[key] = value }
    actual fun remove(key: String) { memory.remove(key) }
    actual fun keys(): List<String> = memory.keys.toList()
    companion object { private val memory = mutableMapOf<String, String>() }
}
