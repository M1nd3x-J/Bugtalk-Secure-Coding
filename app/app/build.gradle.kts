plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.android.bugtalk"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.android.bugtalk"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // [시큐어] V29: 릴리스는 디버깅 불가 + 코드 축소/난독화, 디버그 서명 제거
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            // 운영 배포 시 별도 release 키스토어로 서명해야 한다 (디버그 키 사용 금지)
            // signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.okhttp)
    implementation(libs.glide)
    implementation(libs.biometric)
    implementation(libs.gson)
    // [시큐어 코딩] V23: 디버그 전용 도구는 릴리스에 포함하지 않는다
    debugImplementation(libs.leakcanary)
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}