package com.nourgad.sahtein.shared

import kotlinx.cinterop.*
import platform.CoreFoundation.*
import platform.Foundation.*
import platform.Security.*

/** Sign-in token in the iOS Keychain (this device only, not in backups), not in UserDefaults. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual object SecureStore {
    private const val SERVICE = "com.nourgad.sahtein"

    private fun baseQuery(key: String): CFMutableDictionaryRef? {
        val q = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        CFDictionaryAddValue(q, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(q, kSecAttrService, CFBridgingRetain(SERVICE))
        CFDictionaryAddValue(q, kSecAttrAccount, CFBridgingRetain(key))
        return q
    }

    actual fun get(key: String): String? = memScoped {
        val q = baseQuery(key)
        CFDictionaryAddValue(q, kSecReturnData, kCFBooleanTrue)
        CFDictionaryAddValue(q, kSecMatchLimit, kSecMatchLimitOne)
        val out = alloc<CFTypeRefVar>()
        val status = SecItemCopyMatching(q, out.ptr)
        CFRelease(q)
        if (status != errSecSuccess) return null
        val data = CFBridgingRelease(out.value) as? NSData ?: return null
        NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
    }

    actual fun put(key: String, value: String?) {
        val del = baseQuery(key)
        SecItemDelete(del)
        CFRelease(del)
        if (value == null) return
        val data = NSString.create(string = value).dataUsingEncoding(NSUTF8StringEncoding) ?: return
        val q = baseQuery(key)
        CFDictionaryAddValue(q, kSecValueData, CFBridgingRetain(data))
        CFDictionaryAddValue(q, kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
        SecItemAdd(q, null)
        CFRelease(q)
    }
}
