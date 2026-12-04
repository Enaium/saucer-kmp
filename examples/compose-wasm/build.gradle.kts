import cn.enaium.resources.compressor.CompressionAlgorithm
import org.gradle.internal.os.OperatingSystem
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.mpp.Executable
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.embed.resource)
}

// Independent Compose Multiplatform (Wasm) example.
// The launcher embeds the Kotlin/Wasm distribution produced by the nested
// :examples:compose-wasm:web module and serves it to saucer.
val EXAMPLE_PACKAGE = "cn.enaium.saucer.examples.composewasm"

val hostOs = OperatingSystem.current()
val hostArch = System.getProperty("os.arch").lowercase()

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }

        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        mainRun {
            mainClass.set("$EXAMPLE_PACKAGE.MainKt")
        }
    }

    if (hostOs.isMacOsX) {
        macosArm64 { binaries.executable() }
        macosX64 { binaries.executable() }
    } else if (hostOs.isLinux) {
        linuxX64 { binaries.executable() }
        if (hostArch == "aarch64") {
            linuxArm64 { binaries.executable() }
        }
    }

    targets.withType<KotlinNativeTarget>().configureEach {
        binaries.withType<Executable>().configureEach {
            entryPoint = "$EXAMPLE_PACKAGE.main"
        }
    }

    sourceSets {
        getByName("commonMain") {
            dependencies {
                implementation(project(":saucer-kmp"))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Kotlin/Wasm distribution -> generated asset list
// ---------------------------------------------------------------------------

val wasmDist = rootProject.layout.projectDirectory.dir(
    "examples/compose-wasm/web/build/dist/wasmJs/productionExecutable",
)

embedres {
    sourceDirectory.set(wasmDist)
    packageName.set("cn.enaium.saucer.examples.composewasm.assets")
    compression {
        enabled.set(true)
        algorithm.set(CompressionAlgorithm.ZSTD)
    }
}

tasks.named("embedResources") {
    dependsOn(":examples:compose-wasm:web:wasmJsBrowserDistribution")
}

tasks.withType<JavaExec>().configureEach {
    if (name == "jvmRun" && hostOs.isMacOsX) {
        jvmArgs("-XstartOnFirstThread")
    }
}
