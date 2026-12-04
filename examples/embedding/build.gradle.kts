
import org.gradle.internal.os.OperatingSystem
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.mpp.Executable
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

// Independent KMP example: common code + JVM and Kotlin/Native entry points.
val EXAMPLE_PACKAGE = "cn.enaium.saucer.examples.embedding"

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

// The KMP JVM target registers the `jvmRun` task; the native executables
// register `runDebugExecutable<Target>` tasks. No custom run tasks are added.
tasks.withType<JavaExec>().configureEach {
    if (name == "jvmRun" && hostOs.isMacOsX) {
        jvmArgs("-XstartOnFirstThread")
    }
}
