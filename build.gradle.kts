import java.io.File
import org.gradle.internal.os.OperatingSystem

plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.maven.publish) apply false
}

// Gradle daemons started from IDEs often do not inherit the shell PATH, so an
// executable lookup for "cmake" can fail even when CMake is installed.
// Resolve an absolute path once and reuse it in every native build task.
fun resolveCmake(): String {
    val explicit = providers.gradleProperty("cmakePath").orNull
        ?: System.getenv("CMAKE_COMMAND")
        ?: System.getenv("CMAKE")
    if (!explicit.isNullOrBlank()) return explicit

    val executableNames = if (OperatingSystem.current().isWindows) {
        listOf("cmake.exe", "cmake.cmd")
    } else {
        listOf("cmake")
    }
    val pathCandidates = System.getenv("PATH")
        ?.split(File.pathSeparator)
        .orEmpty()
        .flatMap { dir -> executableNames.map { File(dir, it) } }
    val commonCandidates = if (OperatingSystem.current().isWindows) {
        listOf(
            File("C:/Program Files/CMake/bin/cmake.exe"),
            File("C:/Program Files (x86)/CMake/bin/cmake.exe"),
        )
    } else {
        listOf(
            File("/opt/homebrew/bin/cmake"),
            File("/usr/local/bin/cmake"),
            File("/opt/local/bin/cmake"),
            File("/Applications/CMake.app/Contents/bin/cmake"),
            File("/usr/bin/cmake"),
        )
    }
    return (pathCandidates + commonCandidates)
        .firstOrNull { it.isFile && it.canExecute() }
        ?.absolutePath
        ?: "cmake"
}

extra["cmakeExecutable"] = resolveCmake()

allprojects {
    group = "cn.enaium.saucer"
    version = "1.0.0-fixed.8.2.0"
}
