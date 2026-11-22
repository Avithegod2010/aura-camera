/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

import org.gradle.testing.jacoco.tasks.JacocoReport
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    jacoco
}

// Release signing is optional: F-Droid builds Aura Camera from source and signs
// with its own key, while local maintainers can supply a keystore through
// keystore.properties (gitignored) or AURA_* environment variables.
val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.isFile) {
    FileInputStream(keystorePropertiesFile).use { keystoreProperties.load(it) }
}

fun releaseSigningValue(property: String, environment: String): String? =
    keystoreProperties.getProperty(property)?.takeIf { it.isNotBlank() }
        ?: System.getenv(environment)?.takeIf { it.isNotBlank() }

val releaseStoreFile = releaseSigningValue("storeFile", "AURA_KEYSTORE_PATH")
val releaseStorePassword = releaseSigningValue("storePassword", "AURA_KEYSTORE_PASSWORD")
val releaseKeyAlias = releaseSigningValue("keyAlias", "AURA_KEY_ALIAS")
val releaseKeyPassword = releaseSigningValue("keyPassword", "AURA_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { it != null }

android {
    namespace = "dev.anish.auracamera"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.anish.auracamera"
        minSdk = 26
        targetSdk = 36
        versionCode = 11
        versionName = "0.9.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // Enables code shrinking, obfuscation, and optimization.
            isMinifyEnabled = true

            // Enables resource shrinking.
            isShrinkResources = true

            // Unsigned when no release keystore is configured, which is what
            // F-Droid and reproducible-build workflows expect.
            signingConfig = signingConfigs.findByName("release")

            // Includes the default ProGuard rules files.
            setProguardFiles(
                listOf(
                    getDefaultProguardFile("proguard-android-optimize.txt"),
                    "proguard-rules.pro"
                )
            )
        }

        debug {
            // Append .dev to package name so we won't conflict with AOSP build.
            applicationIdSuffix = ".dev"
            // Needed for jacocoTestReport: AGP instruments the unit-test run and
            // writes an .exec file the report task consumes.
            enableUnitTestCoverage = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    lint {
        lintConfig = file("lint.xml")
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.video)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.viewfinder.core)
    implementation(libs.androidx.camera.extensions)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    implementation(libs.coil)
    implementation(libs.coil.video)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.zxing.core)
    implementation(libs.zxing.cpp.android)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
}


/**
 * Coverage for the JVM suite.
 *
 * Instrumented coverage would need a running device, which this project does not
 * rely on; the JVM suite is the part that can be measured on any machine and in CI.
 * Run with: ./gradlew :app:jacocoTestReport
 */
tasks.register<JacocoReport>("jacocoTestReport") {
    group = "verification"
    description = "Unit-test coverage report (HTML + XML) for the debug variant."
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    val kotlinClasses = layout.buildDirectory.dir("tmp/kotlin-classes/debug")
    val javaClasses = layout.buildDirectory.dir("intermediates/javac/debug/classes")

    classDirectories.setFrom(
        files(kotlinClasses, javaClasses).asFileTree.matching {
            // Generated scaffolding has no behaviour worth measuring.
            exclude("**/R.class", "**/R$*.class", "**/BuildConfig.*", "**/Manifest*.*")
        }
    )
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    // AGP writes the instrumented run's data somewhere under build/; pick it up
    // wherever it lands rather than pinning an AGP-version-specific path.
    executionData.setFrom(fileTree(layout.buildDirectory) { include("**/*.exec") })
}
