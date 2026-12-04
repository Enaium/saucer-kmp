pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        mavenLocal()

        // Kotlin/Wasm's Node.js toolchain resolves its distribution from
        // nodejs.org through an Ivy repository. PREFER_SETTINGS would ignore
        // the repository added by the Kotlin plugin, so declare it here.
        ivy("https://nodejs.org/dist") {
            name = "NodeJsDist"
            patternLayout {
                artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]")
            }
            metadataSources { artifact() }
            content { includeModule("org.nodejs", "node") }
        }

        ivy("https://github.com/yarnpkg/yarn/releases/download") {
            name = "YarnDist"
            patternLayout {
                artifact("v[revision]/[artifact](-v[revision]).[ext]")
            }
            metadataSources { artifact() }
            content { includeModule("com.yarnpkg", "yarn") }
        }

        ivy("https://github.com/WebAssembly/binaryen/releases/download") {
            name = "BinaryenDist"
            patternLayout {
                artifact("version_[revision]/[artifact]-version_[revision]-[classifier].[ext]")
            }
            metadataSources { artifact() }
            content { includeModule("com.github.webassembly", "binaryen") }
        }
    }
}

rootProject.name = "saucer-kmp"

include(":saucer-kmp")
include(":examples:multiple")
include(":examples:embedding")
include(":examples:expose")
include(":examples:desktop")
include(":examples:pdf")
include(":examples:loop")
include(":examples:macos-menu")
include(":examples:frameless")
include(":examples:vue-vite")
include(":examples:react-vite")
include(":examples:compose-wasm")
include(":examples:compose-wasm:web")

// Per-OS/arch JNI artifacts that bundle the prebuilt libsaucer_kmp_jni
// shared library as a classpath resource. NativeLoader extracts the matching
// one at runtime.
listOf(
    "linux-x86_64",
    "linux-aarch64",
    "darwin-x86_64",
    "darwin-aarch64",
    "windows-x86_64",
).forEach { classifier ->
    val name = ":jni-jvm-$classifier"
    include(name)
    project(name).projectDir = file("jni/jvm/$classifier")
}
