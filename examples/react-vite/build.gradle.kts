import cn.enaium.resources.compressor.CompressionAlgorithm
import java.util.Base64
import org.gradle.internal.os.OperatingSystem
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.mpp.Executable
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.embed.resource)
}

// Independent Vite + Vite + React example. The Vite production build is
// generated with Bun and embedded into the Kotlin launcher at build time.
val EXAMPLE_PACKAGE = "cn.enaium.saucer.examples.reactvite"

val hostOs = OperatingSystem.current()
val hostArch = System.getProperty("os.arch").lowercase()
val bunExecutable = if (hostOs.isWindows) "bun.exe" else "bun"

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
// Vite build (Bun) -> generated Kotlin asset table
// ---------------------------------------------------------------------------

val webDir = layout.projectDirectory.dir("web")
val distDir = webDir.dir("dist")

val bunInstall = tasks.register<Exec>("bunInstall") {
    group = "web"
    description = "Installs the Vite frontend dependencies with Bun."
    workingDir = webDir.asFile
    commandLine(bunExecutable, "install", "--frozen-lockfile")
    inputs.file(webDir.file("package.json"))
    inputs.file(webDir.file("bun.lock"))
    outputs.dir(webDir.dir("node_modules"))
}

val bunBuild = tasks.register<Exec>("bunBuild") {
    group = "web"
    description = "Builds the Vite frontend with Bun."
    dependsOn(bunInstall)
    workingDir = webDir.asFile
    commandLine(bunExecutable, "run", "build")
    inputs.dir(webDir.dir("src"))
    inputs.file(webDir.file("index.html"))
    inputs.file(webDir.file("package.json"))
    inputs.file(webDir.file("vite.config.js"))
    outputs.dir(distDir)
}

embedres {
    sourceDirectory.set(distDir)
    packageName.set("cn.enaium.saucer.examples.reactvite.assets")
    compression {
        algorithm.set(CompressionAlgorithm.ZSTD)
    }
}

tasks.named("embedResources") {
    dependsOn(bunBuild)
}

tasks.withType<JavaExec>().configureEach {
    if (name == "jvmRun" && hostOs.isMacOsX) {
        jvmArgs("-XstartOnFirstThread")
    }
}
