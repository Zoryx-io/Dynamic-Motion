import java.util.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)
    // 🔹 تطبيق Compose Compiler Plugin في هذه الوحدة
    alias(libs.plugins.compose.compiler)
}

// قراءة ملف التوقيع (اختياري)
val keystorePropsFile = rootProject.file("release.properties")
val keystoreProps = Properties()
var hasValidSigningProps = false

if (keystorePropsFile.exists()) {
    keystoreProps.load(FileInputStream(keystorePropsFile))
    hasValidSigningProps = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
        .all { keystoreProps[it] != null }
}

android {
    namespace = "io.dynamicmotion.zoryx"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.dynamicmotion.zoryx"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasValidSigningProps) {
            create("release") {
                storeFile = rootProject.file(keystoreProps["storeFile"] as String)
                storePassword = keystoreProps["storePassword"] as String
                keyAlias = keystoreProps["keyAlias"] as String
                keyPassword = keystoreProps["keyPassword"] as String
            }
        }
    }

    buildTypes {
        release {
            if (hasValidSigningProps) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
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
    }

    buildFeatures {
        compose = true
    }

    // ✅ تم إزالة composeOptions بالكامل (غير مطلوب مع Kotlin 2.0+ و Compose Compiler Plugin)

    packaging {
        resources {
            excludes.add("/META-INF/{AL2.0,LGPL2.1}")
            excludes.add("META-INF/kotlinx_coroutines_core.version")
        }
    }

    lint {
        checkReleaseBuilds = true
    }
}

// 🔹 اختياري: تكوين إضافي لمترجم Compose
composeCompiler {
    // مثال: إنشاء تقارير عن الاستقرارية
    // reportsDestination = layout.buildDirectory.dir("compose_compiler")
    // مثال: تحديد ملف بقواعد الاستقرارية المخصصة
    // stabilityConfigurationFile = rootProject.layout.projectDirectory.file("stability_config.conf")
}

dependencies {
    // استخدام BOM للتحكم في إصدارات Compose
    implementation(platform(libs.androidx.compose.bom))

    // Compose
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // AndroidX الأساسية
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Collection KTX
    implementation(libs.androidx.collection.ktx)

    // Kotlin stdlib (يُضاف تلقائياً، يمكن إضافته صراحة إذا أردت)
    // implementation(libs.kotlin.stdlib)
    
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.savedstate:savedstate:1.2.1")
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")
    
    // Kotlin Coroutines for Flow (replaces deprecated LocalBroadcastManager)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // أدوات التصحيح
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation("androidx.compose.ui:ui-test-manifest") // هذه المكتبة ليست في الكتالوج، أضفها مباشرة
}