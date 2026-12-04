
import java.io.File
import org.gradle.internal.os.OperatingSystem
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.maven.publish)
}

group = rootProject.group
version = rootProject.version

// ============================================================================
// Host / target capabilities
// ============================================================================

val hostOs = OperatingSystem.current()
val hostArch = System.getProperty("os.arch").lowercase()
val cmakeExecutable = rootProject.extra["cmakeExecutable"] as String

fun hasTool(name: String): Boolean =
    System.getenv("PATH")?.split(File.pathSeparator).orEmpty().any { dir ->
        val file = File(dir, name)
        file.isFile && file.canExecute()
    }

fun canBuildNative(targetName: String): Boolean = when (targetName) {
    "macosArm64", "macosX64" -> hostOs.isMacOsX
    "linuxX64" -> hostOs.isLinux
    "linuxArm64" -> hostOs.isLinux && (hostArch == "aarch64" || hasTool("aarch64-linux-gnu-gcc"))
    // saucer's Windows backend uses C++/WinRT and WRL, which are not available
    // in MinGW. The mingwX64 klib is therefore published with bindings only.
    "mingwX64" -> false
    else -> false
}

val nativeDir = rootProject.layout.projectDirectory.dir("native").asFile

fun pkgConfigLibs(modules: List<String>, targetArch: String): List<String> {
    if (!hostOs.isLinux) return emptyList()
    val crossAarch64 = targetArch == "aarch64" && hostArch != "aarch64"
    val command = if (crossAarch64) {
        listOf(
            "env",
            "PKG_CONFIG_LIBDIR=/usr/lib/aarch64-linux-gnu/pkgconfig:/usr/share/pkgconfig:/usr/lib/pkgconfig",
            "pkg-config",
            "--libs",
        ) + modules
    } else {
        listOf("pkg-config", "--libs") + modules
    }
    return try {
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        if (process.waitFor() != 0) return emptyList()
        val multiarch = when (targetArch) {
            "x86_64", "amd64" -> "x86_64-linux-gnu"
            "aarch64", "arm64" -> "aarch64-linux-gnu"
            else -> null
        }
        val extra = listOfNotNull(
            multiarch?.let { "-L/usr/lib/$it" },
            multiarch?.let { "-L/lib/$it" },
            "-ldl",
        )
        output.trim().split(Regex("\\s+"))
            .filter {
                it.isNotBlank() &&
                    !it.startsWith("-pthread") &&
                    !it.startsWith("-Wl,") &&
                    !it.startsWith("-L")
            }
            .plus(extra)
    } catch (_: Exception) {
        emptyList()
    }
}

fun platformLinkerOpts(targetName: String): List<String> = when {
    targetName.startsWith("macos") ->
        listOf("-framework", "WebKit", "-framework", "Cocoa", "-framework", "CoreImage", "-lc++")
    targetName.startsWith("linux") ->
        listOf("--allow-shlib-undefined") + pkgConfigLibs(
            listOf("webkitgtk-6.0", "gtk4", "libadwaita-1", "json-glib-1.0", "gio-unix-2.0"),
            if (targetName == "linuxArm64") "aarch64" else "x86_64",
        ) + listOf("-lstdc++", "-lm")
    targetName.startsWith("mingw") ->
        listOf(
            "-ladvapi32", "-lole32", "-lshell32", "-lshlwapi",
            "-luser32", "-lversion", "-lstdc++",
        )
    else -> emptyList()
}

fun saucerDefFile(targetName: String, canBuild: Boolean): File {
    val dir = layout.buildDirectory.dir("def").get().asFile
    dir.mkdirs()
    val file = File(dir, "saucer-$targetName.def")
    val linkerOpts = platformLinkerOpts(targetName)
    file.writeText(
        buildString {
            appendLine("headers = saucer_kmp.h")
            appendLine("package = cn.enaium.saucer.c")
            appendLine("compilerOpts = -std=c11")
            if (linkerOpts.isNotEmpty()) {
                appendLine("linkerOpts = ${linkerOpts.joinToString(" ")}")
            }
        },
    )
    return file
}

// ============================================================================
// Kotlin targets
// ============================================================================

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
        testRuns["test"].executionTask.configure {
            useJUnitPlatform()
        }
    }

    macosArm64()
    macosX64()
    linuxX64()
    linuxArm64()
    mingwX64()

    targets.withType<KotlinNativeTarget>().configureEach {
        val targetName = name
        val canBuild = canBuildNative(targetName)

        compilations.getByName("main") {
            cinterops.create("saucer") {
                defFile(saucerDefFile(targetName, canBuild))
                packageName("cn.enaium.saucer.c")
                includeDirs(
                    rootProject.file("native/include"),
                    rootProject.file("includes/bindings/include"),
                    rootProject.file("includes/bindings/include/saucer"),
                    rootProject.file("native/bindings-support/include"),
                    rootProject.file("native/bindings-support/include/saucer"),
                    rootProject.file("includes/bindings/modules/desktop/include"),
                    rootProject.file("includes/bindings/modules/pdf/include"),
                    rootProject.file("includes/bindings/modules/loop/include"),
                )
                if (canBuild) {
                    extraOpts(
                        "-libraryPath",
                        layout.buildDirectory.dir("native/$targetName").get().asFile.absolutePath,
                        "-staticLibrary",
                        "libsaucer_kmp.a",
                    )
                }
            }
        }

        if (!canBuild) {
            val capitalized = targetName.replaceFirstChar { it.uppercase() }
            tasks.matching { it.name.startsWith("link") && it.name.endsWith(capitalized) }
                .configureEach { enabled = false }
        }
    }

    sourceSets {
        getByName("commonMain") {
            dependencies {
                api(libs.kotlinx.serialization.json)
            }
        }

        getByName("commonTest") {
            dependencies {
                implementation(libs.kotlin.test)
            }
        }

        getByName("jvmMain") {
            dependencies {
                runtimeOnly(project(":jni-jvm-linux-x86_64"))
                runtimeOnly(project(":jni-jvm-linux-aarch64"))
                runtimeOnly(project(":jni-jvm-darwin-x86_64"))
                runtimeOnly(project(":jni-jvm-darwin-aarch64"))
                runtimeOnly(project(":jni-jvm-windows-x86_64"))
            }
        }

        getByName("jvmTest") {
            dependencies {
                implementation(libs.junit.jupiter)
                runtimeOnly(libs.junit.platform.launcher)
            }
        }
    }
}

// ============================================================================
// Native build (CMake -> merged libsaucer_kmp.a -> cinterop)
// ============================================================================

fun registerNativeBuild(targetName: String, cmakeArgs: List<String>, env: Map<String, String> = emptyMap()) {
    val outputDir = layout.buildDirectory.dir("native/$targetName").get().asFile
    val cmakeDir = layout.buildDirectory.dir("cmake-native/$targetName").get().asFile

    val configure = tasks.register<Exec>("configureNative_$targetName") {
        onlyIf { canBuildNative(targetName) }
        workingDir = cmakeDir
        doFirst {
            cmakeDir.mkdirs()
            outputDir.mkdirs()
        }
        environment("CPM_SOURCE_CACHE", rootProject.layout.buildDirectory.dir("cpm-cache").get().asFile.absolutePath)
        env.forEach { (key, value) -> environment(key, value) }
        commandLine(
            listOf(
                cmakeExecutable,
                "-S",
                nativeDir.absolutePath,
                "-B",
                cmakeDir.absolutePath,
                "-DCMAKE_BUILD_TYPE=Release",
                "-DSAUCER_KMP_BUILD_JNI=OFF",
                "-DSAUCER_KMP_BUILD_STATIC=ON",
                "-DSAUCER_KMP_OUTPUT_DIR=${outputDir.absolutePath}",
            ) + cmakeArgs,
        )
    }

    val build = tasks.register<Exec>("buildNative_$targetName") {
        onlyIf { canBuildNative(targetName) }
        dependsOn(configure)
        workingDir = cmakeDir
        commandLine(cmakeExecutable, "--build", ".", "--target", "saucer_kmp_static", "--config", "Release")
        inputs.dir(nativeDir)
        outputs.file(File(outputDir, "libsaucer_kmp.a"))
    }

    tasks.matching {
        it.name.startsWith("cinteropSaucer") && it.name.endsWith(targetName.replaceFirstChar { c -> c.uppercase() })
    }.configureEach {
        dependsOn(build)
    }
}

if (hostOs.isMacOsX) {
    registerNativeBuild(
        "macosArm64",
        listOf("-DCMAKE_OSX_ARCHITECTURES=arm64", "-DCMAKE_SYSTEM_PROCESSOR=arm64"),
    )
    registerNativeBuild(
        "macosX64",
        listOf("-DCMAKE_OSX_ARCHITECTURES=x86_64", "-DCMAKE_SYSTEM_PROCESSOR=x86_64"),
    )
} else if (hostOs.isLinux) {
    registerNativeBuild("linuxX64", emptyList())
    if (hostArch == "aarch64") {
        registerNativeBuild("linuxArm64", emptyList())
    } else if (hasTool("aarch64-linux-gnu-gcc")) {
        registerNativeBuild(
            "linuxArm64",
            listOf(
                "-DCMAKE_SYSTEM_NAME=Linux",
                "-DCMAKE_SYSTEM_PROCESSOR=aarch64",
                "-DCMAKE_C_COMPILER=aarch64-linux-gnu-gcc",
                "-DCMAKE_CXX_COMPILER=aarch64-linux-gnu-g++",
                "-DCMAKE_OBJCXX_COMPILER=aarch64-linux-gnu-g++",
            ),
            mapOf(
                "PKG_CONFIG_LIBDIR" to
                    "/usr/lib/aarch64-linux-gnu/pkgconfig:/usr/share/pkgconfig:/usr/lib/pkgconfig",
            ),
        )
    }
}

// ============================================================================
// Publishing
// ============================================================================

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    coordinates(
        groupId = group.toString(),
        artifactId = "saucer-kmp",
        version = null,
    )

    pom {
        name.set("saucer-kmp")
        description.set(
            "Kotlin Multiplatform bindings for saucer (desktop: JVM, macOS, Linux and mingwX64).",
        )
        url.set("https://github.com/Enaium/saucer-kmp")
        inceptionYear.set("2026")

        licenses {
            license {
                name.set("MIT")
                url.set("https://opensource.org/licenses/MIT")
                distribution.set("repo")
            }
        }

        developers {
            developer { id.set("Enaium") }
        }

        scm {
            url.set("https://github.com/Enaium/saucer-kmp")
            connection.set("scm:git:git@github.com:Enaium/saucer-kmp.git")
            developerConnection.set("scm:git:git@github.com:Enaium/saucer-kmp.git")
        }

        issueManagement {
            system.set("GitHub")
            url.set("https://github.com/Enaium/saucer-kmp/issues")
        }
    }
}
