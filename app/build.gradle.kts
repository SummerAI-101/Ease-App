import java.util.Properties
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.healthdiary.app"
    compileSdk = 35

    // 从 local.properties 读取 OpenAI 兼容视觉/文本服务配置（不写入代码/版本库）。
    // AI 每日反馈与拍照识别共用；未配置 Key 时 AI 功能自动停用。
    val localProps = Properties().apply {
        val f = rootProject.file("local.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    // 注意 trim()：local.properties 值末尾的空格/换行会导致 Key 或 URL 读取失败且无报错
    val aiApiKey = (localProps.getProperty("AI_API_KEY") ?: "").trim()
    val aiBaseUrl = (localProps.getProperty("AI_BASE_URL") ?: "").trim()
    val aiModel = (localProps.getProperty("AI_MODEL") ?: "").trim()

    defaultConfig {
        applicationId = "com.healthdiary.app"
        minSdk = 26
        targetSdk = 35
        testInstrumentationRunner = providers.gradleProperty("easeTestRunner").orNull
            ?: "androidx.test.runner.AndroidJUnitRunner"
        // ⚠️ 每次要覆盖安装到真机上时，versionCode 都得往上加。
        // 一直停在同一个数字的话，手机上的安装器会把它当成「同一个版本」，
        // 表现是装了半天没反应、或者直接不给装（而不是报错），很难看出是版本号的问题。
        versionCode = (providers.gradleProperty("easeVersionCode").orNull ?: "534").toInt()
        // ⚠️ DB 现在是 v42：v36 删掉了 agenda_item 里四餐那批自动行（饮食记录不再进今日行程），
        // v37 建了 agenda_reminder，v38 建了 planned_meal，
        // **v39 给 note 加了三列**（templateId / moodLevel / mascotId，「笔记」改版），
        // v40 又给 note 加了 colorId，v41 建了知行四张表
        // （study_plan / study_record / study_timer / study_reminder），
        // **v42 给 favorite_food 加了 `meal` 列**（「我的常吃」按餐次筛；
        // 老收藏落在空串上，只在「全部」里出现，不替它猜餐次）。
        //
        // ⚠️ **v41→v42 这条迁移在真机上还没跑过**：出 117 这一版装机时，
        // 第一件事就是确认升级路径真的过了（装前有旧库 → 装后能开、数据还在）。
        // 装过这一版的机器**不能**再装回旧 APK：旧版的 Room 版本更低，
        // 打开新版库会抛「数据库版本比代码新」。要回退只能卸载重装——
        // 注意 agenda_item / 周期 / 便便这些表**不同步云端**，卸载就真的没了。
        versionName = "520.1314"
        vectorDrawables { useSupportLibrary = true }
        buildConfigField("String", "AI_API_KEY", "\"$aiApiKey\"")
        buildConfigField("String", "AI_BASE_URL", "\"$aiBaseUrl\"")
        buildConfigField("String", "AI_MODEL", "\"$aiModel\"")

        val lifeEnabled = providers.gradleProperty("easeLifeEnabled").orNull != "false"
        buildConfigField("boolean", "LIFE_COMPANION_ENABLED", lifeEnabled.toString())
        resValue("bool", "life_companion_enabled", lifeEnabled.toString())
        manifestPlaceholders["lifeShortcutResource"] = if (lifeEnabled) "@xml/life_shortcuts" else "@xml/life_shortcuts_disabled"
        // 只保留主流 ABI 减小体积；如需 x86 模拟器再加 "x86_64"（发布可用 .aab 按设备下发）
        ndk {
            val targetAbi = providers.gradleProperty("easeTargetAbi").orNull
            require(targetAbi == null || targetAbi in listOf("arm64-v8a", "armeabi-v7a", "x86_64"))
            abiFilters += targetAbi?.let { listOf(it) } ?: listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    val releaseFingerprint = rootProject.file("config/signing-release.sha256").takeIf { it.isFile }?.readText()?.trim().orEmpty()
    val legacyFingerprint = rootProject.file("config/signing-legacy.sha256").takeIf { it.isFile }?.readText()?.trim().orEmpty()
    defaultConfig {
        buildConfigField("boolean", "PACKAGE_TRUST_REQUIRED", "false")
        buildConfigField("String", "RELEASE_CERT_SHA256", "\"$releaseFingerprint\"")
        buildConfigField("String", "LEGACY_CERT_SHA256", "\"$legacyFingerprint\"")
    }
    buildTypes {
        release {
            isDebuggable = false
            isJniDebuggable = false
            buildConfigField("boolean", "PACKAGE_TRUST_REQUIRED", "true")
            // A distributed APK must never embed a developer's AI credentials.
            buildConfigField("String", "AI_API_KEY", "\"\"")
            // R8 压缩 + resource shrinking（减小体积）
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // 与现有开发签名安装兼容的压缩包；正式 release 仍由发布流程签名。
        create("optimized") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            buildConfigField("boolean", "PACKAGE_TRUST_REQUIRED", "false")
            matchingFallbacks += "release"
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
        buildConfig = true
    }
    packaging {
        // Direct APK delivery: compress native libraries in transit; Android extracts them
        // during installation. This reduces the large bundled ONNX runtime's APK footprint.
        jniLibs.useLegacyPackaging = true
        resources {
            merges += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    // android.util.Log 在 JVM 单测里是抛「not mocked」的桩：任何一句带日志的
    // 纯逻辑代码都会因此测不了。`returnDefaultValues` 让这类没实现的 Android 方法
    // 返回默认值（Log.w 返回 0）而不是抛异常——被测的是逻辑，不是日志。
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

ksp {
    // 导出 Room schema 到 app/schemas/。
    // 作用：改动实体后构建会生成新版本 schema，和迁移 SQL 对不上时能在 review 时看出来。
    //
    // ⚠️ 这里原先写的是「AppDatabase 开了 fallbackToDestructiveMigration()，漏写迁移会直接
    // 删库重建」——**那句话和代码是相反的**，`AppDatabase.kt` 里明确写了刻意不调它。
    // 实际行为是漏写迁移时**打不开数据库并抛异常**（崩得响亮、数据还在），
    // 比静默删库安全。schema 导出真正的作用是给 `tools/verify_migration.py` 当参照物：
    // 那个脚本拿 `<N-1>.json` 搭老库、跑迁移、再和 `<N>.json` 逐列比对。
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    // Embedded still-photo viewfinder, shared by food, sticker and metric capture.
    implementation("androidx.camera:camera-camera2:1.4.1")
    implementation("androidx.camera:camera-lifecycle:1.4.1")
    implementation("androidx.camera:camera-view:1.4.1")
    // 启动画面：冷启动时先显示中性底，等主题快照应用完再放行（见 MainActivity.onCreate）

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // 本地抠图：ONNX Runtime 跑内置 ISNet 模型（默认走这条，离线可用、不依赖任何账号）
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.18.0")
    // ML Kit 主体分割：抠图备用回退（首次使用联网下载模型；不上传用户数据）
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.health.connect:connect-client:1.1.0-alpha11")
    implementation("com.google.guava:guava:33.3.1-android")

    // OkHttp：AI 建议 / 拍照识别调 Claude API 用（仅这两处联网）
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:okhttp-tls:4.12.0") {
        exclude(group = "org.bouncycastle")
    }
    implementation("com.google.zxing:core:3.4.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("dev.chrisbanes.haze:haze:0.7.3")

    // 推荐引擎（util/recommend）是纯 Kotlin、不碰 Android 的，可以直接在 JVM 上测。
    // 它是这次「AI 推荐设置」的核心，而验收标准（文档里给的那个正反例）非常具体，
    // 值得留一条能重复跑的守卫，而不是每次都靠装真机肉眼看
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    // 单测里也要能用 org.json：四餐时间偏好、AI 返回的 JSON 解析都走它。
    // Android 的 org.json 在 JVM 单测里是抛「not mocked」的桩，
    // 不引这一条，凡是碰 JSON 的纯逻辑就一条都测不了
    testImplementation("org.json:json:20231013")

}

// Release APKs are signed after zipalign by tools/Build-HardenedRelease.ps1.
val verifyReleaseIdentity by tasks.registering {
    doLast {
        listOf("release", "legacy").forEach { identity ->
            val digestFile = rootProject.file("config/signing-$identity.sha256")
            val certificate = rootProject.file("config/signing-$identity.der")
            require(digestFile.isFile && certificate.isFile) { "Missing public signing identity: $identity" }
            val expected = digestFile.readText().trim()
            val actual = MessageDigest.getInstance("SHA-256").digest(certificate.readBytes()).joinToString("") { "%02x".format(it) }
            require(expected == actual) { "Signing certificate digest mismatch: $identity" }
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(verifyReleaseIdentity) }
