plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.kvn92.arcds"
    compileSdk = 35

    val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
    val computedVersionCode = providers.gradleProperty("versionCodeOverride").orNull?.toIntOrNull()
        ?: ciRunNumber?.let { 100 + it }
        ?: 1
    val computedVersionName = providers.gradleProperty("versionNameOverride").orNull
        ?: System.getenv("RELEASE_VERSION_NAME")?.takeIf { it.isNotBlank() }
        ?: "0.1.0-alpha.1"

    defaultConfig {
        applicationId = "com.kvn92.arcds"
        minSdk = 29
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = computedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    val keystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
    val keyAlias = System.getenv("ANDROID_KEY_ALIAS")
    val keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
    val hasLocalDebugKeystore = rootProject.file("debug.keystore").exists()
    val hasReleaseSigning = !keystorePath.isNullOrBlank() &&
        !keystorePassword.isNullOrBlank() &&
        !keyAlias.isNullOrBlank() &&
        !keyPassword.isNullOrBlank() &&
        file(keystorePath).exists()

    signingConfigs {
        create("debugConfig") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            this.keyAlias = "androiddebugkey"
            this.keyPassword = "android"
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            if (hasLocalDebugKeystore) {
                signingConfig = signingConfigs.getByName("debugConfig")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        buildConfig = true
        aidl = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        disable += listOf("GradleDependency", "NewerVersionAvailable")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty(
                "arcds.generateScreenshots",
                System.getProperty("arcds.generateScreenshots") ?: "false"
            )
            it.systemProperty(
                "arcds.screenshotsOutDir",
                rootProject.file("docs/changelog").absolutePath
            )
            it.systemProperty(
                "robolectric.dependency.repo.url",
                System.getProperty("robolectric.dependency.repo.url")
                    ?: "https://maven-central.storage-download.googleapis.com/maven2/"
            )
        }
    }

    val generatedChangelogAssetsDir = layout.buildDirectory.dir("generated/assets/changelog")
    val rootChangelogFile = rootProject.file("CHANGELOG.md")
    val rootChangelogShotsDir = rootProject.file("docs/changelog")
    val syncChangelogAsset = tasks.register("syncChangelogAsset") {
        inputs.file(rootChangelogFile)
        inputs.dir(rootChangelogShotsDir).optional()
        outputs.dir(generatedChangelogAssetsDir)
        doLast {
            val outDir = generatedChangelogAssetsDir.get().asFile
            outDir.deleteRecursively()
            outDir.mkdirs()
            val outShotsDir = File(outDir, "docs/changelog")

            if (rootChangelogFile.exists()) {
                rootChangelogFile.copyTo(File(outDir, "CHANGELOG.md"), overwrite = true)
                val lines = rootChangelogFile.readLines(Charsets.UTF_8)
                val headerRegex = Regex("""^##\s+\[([^]]+)]""")
                val imgRegex = Regex("""!\[[^\]]*]\((docs/changelog/[^)\s]+)""")

                var releasedSectionCount = 0
                var capture = false
                val referencedPaths = linkedSetOf<String>()
                for (line in lines) {
                    val trimmed = line.trim()
                    val headerMatch = headerRegex.find(trimmed)
                    if (headerMatch != null) {
                        val currentTag = headerMatch.groupValues[1]
                        if (currentTag.equals("Unreleased", ignoreCase = true)) {
                            capture = true
                        } else if (releasedSectionCount < 5) {
                            releasedSectionCount += 1
                            capture = true
                        } else {
                            capture = false
                        }
                        continue
                    }
                    if (capture) {
                        imgRegex.findAll(trimmed).forEach { match ->
                            referencedPaths.add(match.groupValues[1])
                        }
                    }
                }

                referencedPaths.forEach { relPath ->
                    val srcFile = File(rootChangelogShotsDir, relPath.removePrefix("docs/changelog/"))
                    if (srcFile.exists() && srcFile.isFile) {
                        outShotsDir.mkdirs()
                        srcFile.copyTo(File(outShotsDir, srcFile.name), overwrite = true)
                    }
                }
            }
        }
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(generatedChangelogAssetsDir)
        }
    }

    tasks.named("preBuild") {
        dependsOn(syncChangelogAsset)
    }
    tasks.matching {
        (it.name.startsWith("merge") && it.name.endsWith("Assets")) ||
            it.name.contains("Lint")
    }.configureEach {
        dependsOn(syncChangelogAsset)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
