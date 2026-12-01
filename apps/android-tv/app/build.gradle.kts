plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.apollo)
}

// Same values as .cargo/config.toml for the desktop app.
val graphqlServer = "https://api.popcorntime.app"
val authServer = "https://accounts.popcorntime.app"
val devClientId = "dc855eea-1421-466b-9cd0-166da403d004" // Public DEV client ID

fun prop(name: String): String? = providers.gradleProperty(name).orNull

android {
    namespace = "app.popcorntime.tv"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.popcorntime.tv"
        minSdk = 26
        targetSdk = 36
        // CI passes the run number; local builds stay at 1.
        versionCode = prop("popcorntime.versionCode")?.toInt() ?: 1
        versionName = prop("popcorntime.versionName") ?: "0.1.0"

        buildConfigField("String", "GRAPHQL_SERVER", "\"$graphqlServer\"")
        buildConfigField("String", "AUTH_SERVER", "\"$authServer\"")
        // Device code login stays off until the TV client and Hydra device grant are live.
        // Turn it on for a local build with -Ppopcorntime.deviceCodeLogin=true.
        // Analytics, as on desktop: off unless a PostHog key is set and the person opts in.
        buildConfigField("String", "POSTHOG_KEY", "\"${prop("popcorntime.posthogKey") ?: ""}\"")
        buildConfigField("String", "POSTHOG_HOST", "\"${prop("popcorntime.posthogHost") ?: "https://us.i.posthog.com"}\"")
        buildConfigField(
            "boolean",
            "DEVICE_CODE_LOGIN",
            (prop("popcorntime.deviceCodeLogin") ?: "false").toBoolean().toString(),
        )
    }

    signingConfigs {
        create("release") {
            prop("popcorntime.signing.storeFile")?.let { storeFile = file(it) }
            storePassword = prop("popcorntime.signing.storePassword")
            keyAlias = prop("popcorntime.signing.keyAlias")
            keyPassword = prop("popcorntime.signing.keyPassword")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("String", "CLIENT_ID", "\"$devClientId\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "CLIENT_ID", "\"${prop("popcorntime.tvClientId") ?: devClientId}\"")
            if (prop("popcorntime.signing.storeFile") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


    sourceSets["main"].assets.srcDir(
        // Desktop's manifesto audio and captions (intro.m4a, intro.vtt), shared rather than copied.
        "../../desktop/public/audios",
    )

    androidResources {
        // Lists the app's languages for the system per-app language setting (Android 13+).
        generateLocaleConfig = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        // Robolectric UI tests read the app's real resources and manifest.
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Robolectric downloads its Android image itself; use the same Maven Central mirror.
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        disable += "GradleDependency"
        // Strings from the desktop dictionaries are translated; TV-only strings are English
        // until they're added to the dictionaries, and fall back to English meanwhile.
        disable += "MissingTranslation"
    }
}

apollo {
    service("popcorntime") {
        packageName.set("app.popcorntime.tv.graphql")
        // One schema for desktop and TV: read it straight from the Rust client crate.
        schemaFiles.from(file("../../../crates/popcorntime-graphql-client/gql/schema.graphql"))
        mapScalarToKotlinString("Country")
        mapScalarToKotlinString("Language")
        mapScalarToKotlinString("Date")
        mapScalarToKotlinString("DateTime")
        mapScalarToKotlinString("UUID")
        mapScalarToKotlinString("Tag")
    }
}

dependencies {
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.tv.material)
    implementation(libs.activity.compose)
    implementation(libs.appcompat)
    implementation(libs.posthog)
    implementation(libs.tvprovider)
    implementation(libs.work.runtime)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.navigation.compose)

    implementation(libs.apollo.runtime)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.datastore.preferences)
    implementation(libs.zxing.core)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(composeBom)
    testImplementation(libs.robolectric)
    testImplementation(libs.work.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

// AGP 9 compiles Kotlin itself; this only sets the bytecode target.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
