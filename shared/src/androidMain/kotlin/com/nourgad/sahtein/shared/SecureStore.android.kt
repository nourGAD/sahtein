package com.nourgad.sahtein.shared

/** The Android app keeps its token in its own excluded prefs file (AccountClient); this is unused there. */
actual object SecureStore {
    private val mem = mutableMapOf<String, String>()
    actual fun get(key: String): String? = mem[key]
    actual fun put(key: String, value: String?) { if (value == null) mem.remove(key) else mem[key] = value }
}
