import org.gradle.kotlin.dsl.dependencies

// 1. Logic đọc biến API_BASE_URL từ gradle.properties (hoặc mặc định localhost máy ảo)
val apiBaseUrlProperty = providers.gradleProperty("API_BASE_URL")
val apiBaseUrl = apiBaseUrlProperty
    .orElse("http://10.0.2.2:8000/")
    .get()
    .let { if (it.endsWith("/")) it else "$it/" }
val releaseTaskRequested = gradle.startParameter.taskNames.any {
    it.contains("release", ignoreCase = true)
}

if (releaseTaskRequested && (!apiBaseUrlProperty.isPresent || !apiBaseUrl.startsWith("https://"))) {
    throw GradleException("Release builds require -PAPI_BASE_URL=https://your-api.example/")
}

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.cookingapp"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.cookingapp"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Tạo biến BuildConfig.API_BASE_URL
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Bắt buộc bật tính năng này để Gradle sinh ra class BuildConfig
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)

    // Networking & Retrofit
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.okhttp.mockwebserver)

    // Glide dùng load hình ảnh
    implementation(libs.glide)
    annotationProcessor(libs.glide.compiler)

    // Đăng nhập Google (Credential Manager)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation("io.noties.markwon:core:4.6.2")
}
