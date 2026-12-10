import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.library)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}

val generateBackendConfig = tasks.register("generateBackendConfig") {
    val url = localProperties.getProperty("supabase.url", "")
    val publishableKey = localProperties.getProperty("supabase.publishableKey", "")
    val outputDirectory = layout.buildDirectory.dir("generated/backendConfig/kotlin")
    inputs.property("url", url)
    inputs.property("publishableKey", publishableKey)
    outputs.dir(outputDirectory)

    doLast {
        val target = outputDirectory.get().file("io/github/mikhuov/expenses/core/config/GeneratedBackendConfig.kt").asFile
        target.parentFile.mkdirs()
        target.writeText(
            """
            |package io.github.mikhuov.expenses.core.config
            |
            |internal const val GENERATED_SUPABASE_URL = "$url"
            |internal const val GENERATED_SUPABASE_PUBLISHABLE_KEY = "$publishableKey"
            |
            """.trimMargin(),
        )
    }
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain {
            kotlin.srcDir(generateBackendConfig)
            dependencies {
                api(libs.coroutines.core)
                implementation(libs.supabase.auth)
                implementation(libs.supabase.functions)
                implementation(libs.supabase.postgrest)
            }
        }
        androidMain.dependencies {
            api(libs.coroutines.android)
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

android {
    namespace = "io.github.mikhuov.expenses.core"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
