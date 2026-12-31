plugins {
    kotlin("multiplatform") version "2.2.0"
    id("com.android.library") version "8.11.1"
    id("org.jetbrains.compose") version "1.8.2"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.0"
}

// The app-signing key is never committed: CI writes it to appsig.key (from the APP_SIGNING_KEY secret).
val appSigDir = layout.buildDirectory.dir("generated/appsig/kotlin")
val genAppSigKey = tasks.register("genAppSigKey") {
    val keyFile = rootProject.file("appsig.key")
    val key = providers.environmentVariable("APP_SIGNING_KEY").orElse(provider { if (keyFile.exists()) keyFile.readText().trim() else "" })
    inputs.property("key", key)
    outputs.dir(appSigDir)
    doLast {
        val k = key.get().filter { it.isLetterOrDigit() }
        val f = appSigDir.get().file("com/nourgad/sahtein/shared/AppSigKey.kt").asFile
        f.parentFile.mkdirs()
        f.writeText("package com.nourgad.sahtein.shared\n\ninternal const val APP_SIG_KEY = \"$k\"\n")
    }
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    }
    listOf(iosX64(), iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    sourceSets {
        commonMain { kotlin.srcDir(genAppSigKey) }
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.materialIconsExtended)
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.6.2")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
            implementation("io.ktor:ktor-client-core:3.2.3")
        }
        iosMain.dependencies {
            implementation("io.ktor:ktor-client-darwin:3.2.3")
        }
        androidMain.dependencies {
            implementation("io.ktor:ktor-client-okhttp:3.2.3")
            implementation("androidx.activity:activity-compose:1.10.1")
            implementation("androidx.core:core-ktx:1.16.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

android {
    namespace = "com.nourgad.sahtein.shared"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
