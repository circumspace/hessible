import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.circumspace.contactstr"
    // Compose 1.13 requires compiling against API 37.1 or later.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.circumspace.contactstr"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = providers.environmentVariable("HESSIBLE_VERSION_NAME")
            .orNull ?: "0.1.2"
    }

    val signingProperties = providers.environmentVariable("HESSIBLE_KEYSTORE_FILE")
        .zip(providers.environmentVariable("HESSIBLE_KEYSTORE_PASSWORD")) { file, password -> file to password }
        .zip(providers.environmentVariable("HESSIBLE_KEY_ALIAS")) { (file, password), alias -> Triple(file, password, alias) }
        .zip(providers.environmentVariable("HESSIBLE_KEY_PASSWORD")) { (file, password, alias), keyPassword ->
            arrayOf(file, password, alias, keyPassword)
        }
    if (signingProperties.isPresent) {
        signingConfigs.create("release") {
            val (file, password, alias, keyPassword) = signingProperties.get()
            storeFile = rootProject.file(file)
            storePassword = password
            keyAlias = alias
            this.keyPassword = keyPassword
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // No debug variant exists, so run unit tests against the release variant.
    testBuildType = "release"
}

// Production-only builds: the debug variant is disabled, so every assemble/install/test task
// targets the signed release build. A debug APK would otherwise share the same applicationId
// (`com.circumspace.contactstr`) while being signed with a different key, which breaks updates.
androidComponents {
    beforeVariants(selector().withBuildType("debug")) { it.enable = false }
}

// AGP 9 built-in Kotlin: configure the Kotlin toolchain via the top-level kotlin {} extension.
kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // Nostr: keys, NIP-19 (npub/nsec), NIP-44 encryption, signers.
    implementation(libs.quartz)

    // Image loading (contact photos + remote profile avatars).
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Relay transport.
    implementation(libs.okhttp)

    // vCard import/export.
    implementation(libs.ezvcard)

    // QR contact sharing: generation (core) + camera scanning (embedded).
    implementation(libs.zxing.core)
    implementation(libs.zxing.embedded)

    // EXIF orientation for picked contact photos.
    implementation(libs.androidx.exifinterface)

    // Interactive crop/zoom UI for contact photos.
    implementation(libs.image.cropper)

    testImplementation(libs.junit)
}
