plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// ============================================================================
// IDENTITAS APLIKASI — PERMANEN MULAI VERSI INI
// ----------------------------------------------------------------------------
// Ini APK PERTAMA dengan identitas baru (tidak ada data lama yang dipakai
// sebagai patokan). applicationId di bawah ini adalah identitas permanen
// aplikasi mulai sekarang — JANGAN PERNAH diubah lagi, karena mengubahnya
// membuat APK berikutnya dianggap aplikasi berbeda dan tidak bisa
// meng-update instalasi yang sudah ada.
// APK ini juga harus selalu ditandatangani keystore yang SAMA
// (keystore/muse-holder-release.keystore, dibuat 2026-12-10, RSA 2048,
// berlaku 25 tahun; file + password TIDAK PERNAH di-commit —
// password hanya di keystore/SECRETS.txt dan GitHub Secrets).
// Catatan: aplikasi 1.1.18 lama (identitas berbeda) harus DIHAPUS dulu
// dari HP sebelum memasang APK ini — itu bukan bug.
// ============================================================================
val appId = "com.sbmedia.museholder"

// Signing release dibaca dari properti Gradle / env (diisi workflow CI
// dari GitHub Secrets). Bila tidak diisi, build release tidak ditandatangani
// dan workflow otomatis memakai assembleDebug sebagai gantinya.
// Nama val memakai awalan `sign` dengan sengaja: di dalam blok
// signingConfigs, `keyAlias`/`keyPassword` adalah properti milik
// SigningConfig itu sendiri — menulis `keyAlias = keyAlias` di sana
// hanya menugaskan properti ke dirinya sendiri dan nilainya tetap null.
val signKeystorePath: String? =
    (project.findProperty("KEYSTORE_PATH") as String?)
        ?: System.getenv("KEYSTORE_PATH")
val signKeystorePassword: String? =
    (project.findProperty("KEYSTORE_PASSWORD") as String?)
        ?: System.getenv("KEYSTORE_PASSWORD")
val signKeyAlias: String? =
    (project.findProperty("KEY_ALIAS") as String?)
        ?: System.getenv("KEY_ALIAS")
val signKeyPassword: String? =
    (project.findProperty("KEY_PASSWORD") as String?)
        ?: System.getenv("KEY_PASSWORD")
val releaseSigningReady =
    !signKeystorePath.isNullOrBlank() && file(signKeystorePath).exists()
        && !signKeystorePassword.isNullOrBlank()
        && !signKeyAlias.isNullOrBlank()
        && !signKeyPassword.isNullOrBlank()

android {
    namespace = appId
    compileSdk = 34

    defaultConfig {
        applicationId = appId
        minSdk = 26
        targetSdk = 34
        // Aturan versi user: tiap update HANYA +1 angka belakang.
        // Update ini: 1.1.20 (sebelumnya 1.1.19).
        // versionCode = 1*10000 + 1*100 + 20 = 10120, selalu naik.
        versionCode = 10120
        versionName = "1.1.20"
    }

    signingConfigs {
        create("release") {
            if (releaseSigningReady) {
                storeFile = file(signKeystorePath!!)
                storeType = "PKCS12"
                storePassword = signKeystorePassword
                keyAlias = signKeyAlias
                keyPassword = signKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
