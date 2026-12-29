plugins {
    id("com.android.application") version "8.11.1" apply false
    id("org.jetbrains.kotlin.android") version "2.2.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.0" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.2.0" apply false
    id("org.jetbrains.compose") version "1.8.2" apply false
    id("com.android.library") version "8.11.1" apply false
    id("com.google.devtools.ksp") version "2.2.0-2.0.2" apply false
    id("androidx.room") version "2.7.2" apply false
    // Firebase Crashlytics (only used when app/google-services.json exists)
    id("com.google.gms.google-services") version "4.4.3" apply false
    id("com.google.firebase.crashlytics") version "3.0.5" apply false
}
