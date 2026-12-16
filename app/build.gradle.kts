import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// CI 使用 WOLTOOL_RELEASE_* 环境变量；本地开发默认读取 D:\keys\woltool\keystore.properties，
// 该文件只存在本机、不进入仓库。两者都没有时，debug 使用 Android 默认调试签名，release 不签名。
val localSigningPropertiesFile = File(
    System.getenv("WOLTOOL_LOCAL_KEYSTORE_PROPERTIES")
        ?: "D:/keys/woltool/keystore.properties",
)
val localSigningProperties: Properties? = if (localSigningPropertiesFile.isFile) {
    Properties().apply {
        localSigningPropertiesFile.inputStream().use { load(it) }
    }
} else {
    null
}
val ciKeystorePath = System.getenv("WOLTOOL_RELEASE_KEYSTORE")?.takeIf { it.isNotBlank() }
val signingKeystorePath = ciKeystorePath
    ?: localSigningProperties?.getProperty("storeFile")?.takeIf { it.isNotBlank() }
val signingStorePassword = if (ciKeystorePath != null) {
    System.getenv("WOLTOOL_RELEASE_KEYSTORE_PASSWORD")
} else {
    localSigningProperties?.getProperty("storePassword")
}
val signingKeyAlias = if (ciKeystorePath != null) {
    System.getenv("WOLTOOL_RELEASE_KEY_ALIAS")
} else {
    localSigningProperties?.getProperty("keyAlias")
}
val signingKeyPassword = if (ciKeystorePath != null) {
    System.getenv("WOLTOOL_RELEASE_KEY_PASSWORD")
} else {
    localSigningProperties?.getProperty("keyPassword")
}
val signingConfigured = listOf(
    signingKeystorePath,
    signingStorePassword,
    signingKeyAlias,
    signingKeyPassword,
).all { !it.isNullOrBlank() }
if (ciKeystorePath != null && !signingConfigured) {
    error("WOLTOOL_RELEASE_KEYSTORE is set, but other WOLTOOL_RELEASE_* signing variables are missing")
}
if (localSigningPropertiesFile.isFile && ciKeystorePath == null && !signingConfigured) {
    error(
        "Incomplete local signing file $localSigningPropertiesFile: " +
            "storeFile, storePassword, keyAlias and keyPassword are required",
    )
}

android {
    namespace = "com.qianshi.woltool"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.qianshi.woltool"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.3.0"
    }

    signingConfigs {
        if (signingConfigured) {
            create("shared") {
                storeFile = file(signingKeystorePath!!)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            if (signingConfigured) {
                signingConfig = signingConfigs.getByName("shared")
            }
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (signingConfigured) {
                signingConfig = signingConfigs.getByName("shared")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")

    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.material3:material3:1.5.0-rc01")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // 二维码：纯 Java 生成与解析，不依赖任何 Google 服务或在线 SDK
    implementation("com.google.zxing:core:3.5.4")

    // 二维码扫描：相机预览 + 帧分析
    implementation("androidx.camera:camera-core:1.6.2")
    implementation("androidx.camera:camera-camera2:1.6.2")
    implementation("androidx.camera:camera-lifecycle:1.6.2")
    implementation("androidx.camera:camera-view:1.6.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
