/*
 * SPDX-FileCopyrightText: 2021-2025 Rahul Kumar Patel <whyorean@gmail.com>
 * SPDX-FileCopyrightText: 2022-2025 The Calyx Institute
 * SPDX-FileCopyrightText: 2023 grrfe <grrfe@420blaze.it>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

import com.android.build.api.dsl.ApplicationExtension
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.compose)
    alias(libs.plugins.jetbrains.kotlin.parcelize)
    alias(libs.plugins.jetbrains.kotlin.serialization)
    alias(libs.plugins.google.ksp)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.hilt.android.plugin)
}

val lastCommitHash = providers.exec {
    commandLine("git", "rev-parse", "--short", "HEAD")
}.standardOutput.asText.map { it.trim() }

val lastCommitTimestamp = providers.exec {
    commandLine("git", "log", "-1", "--format=%ct")
}.standardOutput.asText.map { it.trim() }

// --- shiroikuma-mise fork: per-build version tail (see gradle.properties) ---
// N = BUILD_NUMBER from gradle.properties, raised after every successful build by `buildFork`.
// It restarts at 0 (+000) on every new upstream pin and rises by one per build within a pin.
// Zero-padded to three digits in the name, so that +002 sorts before +010.
// The version code is FORK_VERSION_CODE: a plain number, one higher with every build, never
// reset and not computed from anything, so a counter restart can never look like a downgrade.
val forkBuildNumber = (project.findProperty("BUILD_NUMBER") as String?)?.trim()?.toIntOrNull() ?: 0
val forkVersionCodeProperty = (project.findProperty("FORK_VERSION_CODE") as String?)?.trim()?.toIntOrNull()
    ?: throw GradleException("FORK_VERSION_CODE is missing from gradle.properties")
val paddedBuildNumber = forkBuildNumber.toString().padStart(3, '0')

// `providers.exec`, not a raw ProcessBuilder: the configuration cache refuses a process started at
// configuration time. isIgnoreExitValue: with no local `master` (shallow clone, tarball) the pin
// degrades to empty instead of failing the build.
val repoRootDir = project.rootDir
fun gitOutput(vararg command: String): String = try {
    providers.exec {
        commandLine(*command)
        workingDir = repoRootDir
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim()
} catch (e: Exception) {
    println("Git command [${command.joinToString(" ")}] failed [$e]")
    ""
}

// shiroikuma fork: upstream-base pin (the global git-versioning skill). `custom` is rebased onto
// upstream's master tip, whose versionName stands still for months, so the version names the
// upstream commit our patches sit on: the merge-base of HEAD and master — not our own HEAD, and
// not master's tip, which overstates the base while custom is not yet rebased.
val upstreamBaseSha = gitOutput("git", "merge-base", "HEAD", "master").take(8)

// That commit's committer time, never build time, so every build on one base shares a pin and
// versions sort chronologically. UTC from the raw epoch, so it matches what the GitHub API reports.
val upstreamBaseStamp = if (upstreamBaseSha.length == 8) {
    gitOutput("git", "show", "-s", "--format=%ct", upstreamBaseSha).toLongOrNull()?.let {
        Instant.ofEpochSecond(it).atZone(ZoneOffset.UTC)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd.HH-mm"))
    } ?: ""
} else {
    ""
}

// `+` opens each top-level group; the pin's own date, time and sha are dot-joined inside it.
val upstreamPin = when {
    upstreamBaseSha.length != 8 -> ""
    upstreamBaseStamp.length == 16 -> "+$upstreamBaseStamp.g$upstreamBaseSha"
    else -> "+g$upstreamBaseSha"
}

// Filled in from upstream's own versionCode/versionName inside defaultConfig below, so the base
// flows in automatically on every rebase and is never edited by hand here.
var forkVersionName = ""
var forkVersionCode = 0

// shiroikuma fork: upstream writes `File("signing.properties")`, which resolves against the JVM
// working directory and is the repo root only by accident (it is not, when Gradle is invoked from
// elsewhere). Pin it to the repo root so release signing never silently degrades to unsigned.
val signingPropertiesFile = rootProject.file("signing.properties")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-Xannotation-default-target=param-property"
        )
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi",
            "coil3.annotation.ExperimentalCoilApi",
            "kotlin.uuid.ExperimentalUuidApi"
        )
    }
}

configure<ApplicationExtension> {
    namespace = "com.aurora.store"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        // shiroikuma fork: our own applicationId so we install side-by-side with upstream.
        // The `namespace` above stays com.aurora.store — renaming it would make every rebase a
        // mass-conflict, and nothing user-visible depends on it.
        applicationId = "shiroikuma.mise"
        minSdk {
            version = release(23)
        }
        targetSdk {
            version = release(37)
        }

        versionCode = 78
        versionName = "4.8.6"

        // --- shiroikuma fork: our version derives from upstream's two literals directly above ---
        // versionName = "<upstream name>+<base date>.<HH-MM>.g<base sha>+<NNN>"
        //               e.g. 4.8.4+2026-08-02.08-09.g4b717c67+021
        // versionCode = FORK_VERSION_CODE from gradle.properties — a plain number, one higher
        //               with every build, independent of upstream's code.
        // NEVER hand-edit the two upstream literals: they update themselves on rebase.
        forkVersionCode = forkVersionCodeProperty
        forkVersionName = "$versionName$upstreamPin+$paddedBuildNumber"
        versionCode = forkVersionCode
        versionName = forkVersionName

        testInstrumentationRunner = "com.aurora.store.HiltInstrumentationTestRunner"
        testInstrumentationRunnerArguments["disableAnalytics"] = "true"

        buildConfigField("long", "BUILD_TIMESTAMP", "${lastCommitTimestamp.get()}L")

        missingDimensionStrategy("device", "vanilla")
    }

    signingConfigs {
        if (signingPropertiesFile.exists()) {
            create("release") {
                val properties = Properties().apply {
                    signingPropertiesFile.inputStream().use { load(it) }
                }

                keyAlias = properties["KEY_ALIAS"] as String
                keyPassword = properties["KEY_PASSWORD"] as String
                storeFile = file(properties["STORE_FILE"] as String)
                storePassword = properties["KEY_PASSWORD"] as String
            }
        }
        create("aosp") {
            // Generated from the AOSP test key:
            // https://android.googlesource.com/platform/build/+/refs/tags/android-11.0.0_r29/target/product/security/testkey.pk8
            keyAlias = "testkey"
            keyPassword = "testkey"
            storeFile = file("testkey.jks")
            storePassword = "testkey"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (signingPropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }

        register("nightly") {
            initWith(getByName("release"))
            applicationIdSuffix = ".nightly"
            versionNameSuffix = "-${lastCommitHash.get()}"
        }

        debug {
            applicationIdSuffix = ".debug"
            signingConfig = signingConfigs.getByName("aosp")
        }
    }

    flavorDimensions += "device"

    productFlavors {
        create("vanilla") {
            isDefault = true
            dimension = "device"
            buildConfigField("Boolean", "SHOW_ANONYMOUS_LOGIN", "true")
        }

        create("huawei") {
            dimension = "device"
            versionNameSuffix = "-hw"
            buildConfigField("Boolean", "SHOW_ANONYMOUS_LOGIN", "false")
        }

        // This flavor is only for preloaded devices / users who push the app to system
        create("preload") {
            dimension = "device"
            versionNameSuffix = "-preload"
            buildConfigField("Boolean", "SHOW_ANONYMOUS_LOGIN", "true")
        }
    }

    buildFeatures {
        buildConfig = true
        aidl = true
        compose = true
    }

    lint {
        lintConfig = file("lint.xml")
    }

    androidResources {
        // Fork: off — the declaration is the hand-written short list in res/xml/locales_config.xml,
        // and a generated one beside it stops the build.
        generateLocaleConfig = false
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

androidComponents {
    beforeVariants(selector().all()) { variant ->
        val flavour = variant.flavorName
        if ((flavour == "huawei" || flavour == "preload") && variant.buildType == "nightly") {
            variant.enable = false
        }
    }
}

tasks.withType<Test>().configureEach {
    providers.gradleProperty("frosted.apk").orNull?.let { systemProperty("frosted.apk", it) }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

ktlint {
    android = true
    verbose = true
}

dependencies {

    // Google's Goodies
    implementation(libs.google.android.material)
    implementation(libs.google.protobuf.javalite)

    // AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.navigation3)
    implementation(libs.androidx.preference.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.paging.runtime)

    implementation(libs.androidx.adaptive.core)
    implementation(libs.androidx.adaptive.navigation)
    implementation(libs.androidx.adaptive.layout)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.material3)
    implementation(libs.androidx.compose.runtime.livedata)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Coil
    implementation(libs.coil.kt)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)

    // HTTP Clients
    implementation(libs.squareup.okhttp)

    // Lib-SU
    implementation(libs.github.topjohnwu.libsu)

    // GPlayApi
    implementation(libs.auroraoss.gplayapi)

    // Shizuku
    implementation(libs.rikka.shizuku.api)
    implementation(libs.rikka.shizuku.provider)
    implementation(libs.iamr0s.dhizuku.api)
    implementation(libs.lsposed.hiddenapibypass)

    // Test
    testImplementation(libs.junit)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.google.truth)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.google.truth)
    androidTestImplementation(libs.androidx.espresso.core)

    // Hilt
    ksp(libs.hilt.android.compiler)
    ksp(libs.hilt.androidx.compiler)
    implementation(libs.androidx.hilt.viewmodel)
    implementation(libs.hilt.android.core)
    implementation(libs.hilt.androidx.work)

    kspAndroidTest(libs.hilt.android.compiler)
    androidTestImplementation(libs.hilt.android.testing)

    // Room
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.paging)

    implementation(libs.process.phoenix)

    "huaweiImplementation"(libs.huawei.hms.coreservice)

    // LeakCanary
    debugImplementation(libs.squareup.leakcanary.android)
}

// --- shiroikuma fork: archive naming + one-shot build task -------------------------------------
// Placed at the end of the script on purpose: forkVersionName / forkVersionCode are assigned while
// the `configure<ApplicationExtension>` block above evaluates, so they are only final down here.

base {
    archivesName = "shiroikuma-mise_$forkVersionName"
}

tasks.register("buildFork") {
    group = "build"
    description = "Build the signed vanilla release APK, copy it to ~/tmp, and raise BUILD_NUMBER and FORK_VERSION_CODE."
    dependsOn("assembleVanillaRelease")

    // Configuration-cache-safe: capture every project-derived value HERE (configuration time).
    // The doLast lambda must not touch `layout` / `rootProject` / other project services.
    val apkName = "shiroikuma-mise_$forkVersionName.apk"
    val builtVersionCode = forkVersionCode
    val releaseApkDir = layout.buildDirectory.dir("outputs/apk/vanilla/release")
    val userHome = providers.systemProperty("user.home")
    val propsFile = rootProject.file("gradle.properties")
    val currentBuildNumber = forkBuildNumber

    doLast {
        val outputDir = releaseApkDir.get().asFile
        val targetDir = File(userHome.get(), "tmp")
        targetDir.mkdirs()

        val apk = outputDir.listFiles { _, name -> name.endsWith(".apk") }?.firstOrNull()
            ?: throw GradleException("No APK found in $outputDir")
        val targetFile = File(targetDir, apkName)
        apk.copyTo(targetFile, overwrite = true)
        println("[1;36m>>> ${targetFile.absolutePath}[0m")
        println("[1;36m>>> versionCode $builtVersionCode[0m")

        // Raise BUILD_NUMBER and FORK_VERSION_CODE for the next build.
        val nextBuildNumber = currentBuildNumber + 1
        val nextVersionCode = builtVersionCode + 1
        propsFile.writeText(
            propsFile.readText()
                .replace("BUILD_NUMBER=$currentBuildNumber", "BUILD_NUMBER=$nextBuildNumber")
                .replace("FORK_VERSION_CODE=$builtVersionCode", "FORK_VERSION_CODE=$nextVersionCode")
        )
        println("[1;36m>>> BUILD_NUMBER raised to $nextBuildNumber, FORK_VERSION_CODE to $nextVersionCode[0m")
    }
}
