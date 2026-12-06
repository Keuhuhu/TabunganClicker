import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

// Rekor Online: the Supabase project URL and its publishable key are read from local.properties,
// which Git ignores. Without them the app builds and plays as before; the online section only says
// that it is not configured.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}
val supabaseUrl: String = localProperties.getProperty("SUPABASE_URL").orEmpty().trim().removeSuffix("/")
val supabaseKey: String = localProperties.getProperty("SUPABASE_PUBLISHABLE_KEY").orEmpty().trim()

// Peta Kampus: the Google Maps API key, also from local.properties. A Maps key is meant to be built
// into the APK, so restrict it in Google Cloud to this package + signing SHA-1 and to Maps SDK for
// Android only. Without it the app builds and plays; the map screen only says that it is not set up.
val mapsApiKey: String = localProperties.getProperty("MAPS_API_KEY").orEmpty().trim()
if (mapsApiKey.isNotEmpty() && !mapsApiKey.startsWith("AIza")) {
    logger.warn("Peta Kampus: MAPS_API_KEY in local.properties does not look like a Google API key (AIza...).")
}

/** The "role" claim of a legacy JWT key (anon or service_role); null for the newer sb_ keys. */
fun jwtRole(key: String): String? {
    val parts = key.split('.')
    if (parts.size != 3) return null
    val payload = runCatching { String(Base64.getUrlDecoder().decode(parts[1])) }.getOrNull() ?: return null
    return Regex("\"role\"\\s*:\\s*\"([^\"]+)\"").find(payload)?.groupValues?.get(1)
}

// A secret or service_role key bypasses Row Level Security, so it must never be built into an APK.
if (supabaseKey.startsWith("sb_secret_") || jwtRole(supabaseKey) == "service_role") {
    throw GradleException(
        "SUPABASE_PUBLISHABLE_KEY in local.properties is a secret/service_role key. " +
            "Use the publishable key (sb_publishable_...) or the legacy anon key instead."
    )
}
if (supabaseUrl.isNotEmpty() && !supabaseUrl.startsWith("https://")) {
    throw GradleException("SUPABASE_URL in local.properties must start with https://")
}
if (supabaseUrl.isEmpty() != supabaseKey.isEmpty()) {
    logger.warn("Rekor Online: set both SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in local.properties; it stays off until then.")
}

// Notifikasi pengumuman (Firebase Cloud Messaging, Teori 11): app/google-services.json comes from the
// Firebase console and is ignored by Git. The Google Services plugin is applied only when the file is
// there, so the app still builds and plays without Firebase; the setting then says it is not set up.
val fcmConfigured: Boolean = file("google-services.json").isFile
if (fcmConfigured) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.info("Notifikasi: app/google-services.json not found; Firebase Cloud Messaging stays off.")
}

fun buildConfigString(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.example.tabunganpintar"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.tabunganpintar"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", buildConfigString(supabaseUrl))
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", buildConfigString(supabaseKey))
        buildConfigField("boolean", "MAPS_CONFIGURED", mapsApiKey.isNotEmpty().toString())
        buildConfigField("boolean", "FCM_CONFIGURED", fcmConfigured.toString())
        // Copied into the manifest's com.google.android.geo.API_KEY meta-data (Praktek 11).
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // supabase-kt needs java.time and friends, which Android only has from API 26; minSdk stays 24.
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    implementation(libs.play.services.location)
    implementation(libs.play.services.maps)
    // Rekor Online: Supabase Auth for accounts and sessions, Retrofit for the leaderboard REST API.
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.ktor.client.android)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    // Logs leaderboard requests to Logcat (tag OkHttp) in debug builds only; see OnlineServices.
    implementation(libs.okhttp.logging.interceptor)
    // Notifikasi pengumuman: push messages from Firebase Cloud Messaging (opt-in in Rekor → PENGATURAN).
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
