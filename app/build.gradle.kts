import java.io.File
import java.util.Properties

// 固定签名：本地与 CI 共用同一套 keystore，保证新版本可直接覆盖安装旧版本。
// 优先读环境变量（CI 走 Secrets 注入）；否则回退到仓库内 .signing/siptv.jks。
val signingProperties = Properties().apply {
    val file = rootProject.file(".signing/siptv.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val resolvedKeystore: File? = run {
    val fromEnv = System.getenv("SIPTV_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
    (fromEnv?.let { File(it) } ?: rootProject.file(".signing/siptv.jks")).takeIf { it.exists() }
}
val resolvedStorePassword: String? =
    System.getenv("SIPTV_KEYSTORE_PASSWORD") ?: signingProperties.getProperty("storePassword")
val resolvedKeyAlias: String =
    System.getenv("SIPTV_KEY_ALIAS") ?: signingProperties.getProperty("keyAlias") ?: "siptv"
val resolvedKeyPassword: String? =
    System.getenv("SIPTV_KEY_PASSWORD") ?: signingProperties.getProperty("keyPassword") ?: resolvedStorePassword

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.iptv.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.iptv.player"
        minSdk = 26
        targetSdk = 35
        // 版本号唯一来源：仓库根目录 version.properties；-PappVersionCode/-PappVersionName 仍可临时覆盖
        val versionProps = Properties().apply {
            val file = rootProject.file("version.properties")
            if (file.exists()) file.inputStream().use { load(it) }
        }
        versionCode = (providers.gradleProperty("appVersionCode").orNull
            ?: versionProps.getProperty("versionCode") ?: "1").toInt()
        versionName = providers.gradleProperty("appVersionName").orNull
            ?: versionProps.getProperty("versionName") ?: "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        // 本地字幕 native 库只需要手机常见 ABI，避免把 x86 桌面模拟器库打进安装包
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        // 默认语言：简体中文（通过 resourceConfigurations 控制打包语言，便于后续扩展多语言）
        resourceConfigurations += listOf("zh-rCN", "en", "zh-rTW", "ja", "ko", "fr", "de", "es")
    }

    signingConfigs {
        if (resolvedKeystore != null) {
            create("siptv") {
                storeFile = resolvedKeystore
                storePassword = resolvedStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ""
            if (resolvedKeystore != null) {
                signingConfig = signingConfigs.getByName("siptv")
            }
        }
        release {
            if (resolvedKeystore != null) {
                signingConfig = signingConfigs.getByName("siptv")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-Xjvm-default=all")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        // SenseVoice 模型与词表必须原样打包，压缩后无法用 AssetFileDescriptor 取长度
        noCompress += listOf("onnx", "txt")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.exoplayer.rtsp)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.session)
    // Media3 FFmpeg 软解扩展（nextlib 预编译库，含 arm64-v8a / armeabi-v7a / x86_64）
    implementation("io.github.anilbeesetti:nextlib-media3ext:1.7.1-0.9.0")

    implementation(libs.coil.compose)

    // 本地 AI 字幕：sherpa-onnx（离线 ASR + VAD）与 ML Kit（离线翻译）
    // AAR 内含 arm64-v8a / armeabi-v7a 的 JNI 与 onnxruntime，避免运行时再拉依赖。
    implementation(files("libs/sherpa-onnx-1.12.24.aar"))
    implementation("com.google.mlkit:translate:17.0.3")

    // DLNA 投屏：只用 cling-core，手动创建 UpnpServiceImpl（不注册任何 Android Service）
    implementation("org.fourthline.cling:cling-core:2.1.2")

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
}
