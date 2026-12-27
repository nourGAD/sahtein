package com.nourgad.sahtein.shared

/** Small key/value store (NSUserDefaults on iPhone). */
expect class LocalStore() {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
    /** All keys Sahtein saved (without the internal prefix). */
    fun keys(): List<String>
}
