import java.io.File
import org.gradle.internal.os.OperatingSystem

plugins {
    `java-library`
    alias(libs.plugins.maven.publish)
}

group = rootProject.group
version = rootProject.version

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

// Per-OS/arch JNI artifact: linux-x86_64.
// Ships libsaucer_kmp_jni.so as a classpath resource at
// /cn/enaium/saucer/native/linux-x86_64/; NativeLoader extracts and loads it.
val jniOs = "linux"
val jniArch = "x86_64"
val classifier = "$jniOs-$jniArch"
val libFile = "libsaucer_kmp_jni.so"
val resourceDir = "cn/enaium/saucer/native/$classifier"



val canBuildHere = OperatingSystem.current().isLinux &&
    System.getProperty("os.arch").lowercase() in setOf("x86_64", "amd64")
val cmakeExecutable = rootProject.extra["cmakeExecutable"] as String

val nativeOutputDir = layout.buildDirectory.dir("jni-native/$classifier")
val cmakeBuildDir = layout.buildDirectory.dir("cmake-jni/$classifier")

val javaHome = System.getProperty("java.home")
val jniInclude = File(javaHome, "include").absolutePath
val jniPlatformInclude = File(javaHome, "include/linux").absolutePath

val configureJniLibrary by tasks.registering(Exec::class) {
    group = "build"
    description = "Configures libsaucer_kmp_jni.so for $classifier."
    onlyIf { canBuildHere }
    val outDir = nativeOutputDir.get().asFile
    val buildDir = cmakeBuildDir.get().asFile
    doFirst {
        outDir.mkdirs()
        buildDir.mkdirs()
    }
    workingDir = buildDir
    environment("CPM_SOURCE_CACHE", rootProject.layout.buildDirectory.dir("cpm-cache").get().asFile.absolutePath)
    val extraArguments = emptyList<String>()
    commandLine(
        listOf(
            cmakeExecutable,
            "-S", rootProject.file("native").absolutePath,
            "-B", buildDir.absolutePath,
            "-DCMAKE_BUILD_TYPE=Release",
            "-DSAUCER_KMP_BUILD_JNI=ON",
            "-DSAUCER_KMP_BUILD_STATIC=OFF",
            "-DSAUCER_KMP_OUTPUT_DIR=${outDir.absolutePath}",
            "-DJNI_INCLUDE_DIR=$jniInclude",
            "-DJNI_INCLUDE_DIR_PLATFORM=$jniPlatformInclude",
            "-DCMAKE_RUNTIME_OUTPUT_DIRECTORY=${outDir.absolutePath}",
            "-DCMAKE_LIBRARY_OUTPUT_DIRECTORY=${outDir.absolutePath}",
            "-DCMAKE_ARCHIVE_OUTPUT_DIRECTORY=${outDir.absolutePath}",
            "-DCMAKE_RUNTIME_OUTPUT_DIRECTORY_RELEASE=${outDir.absolutePath}",
            "-DCMAKE_LIBRARY_OUTPUT_DIRECTORY_RELEASE=${outDir.absolutePath}",
            "-DCMAKE_ARCHIVE_OUTPUT_DIRECTORY_RELEASE=${outDir.absolutePath}",
        ) + extraArguments
    )
}

val buildJniLibrary by tasks.registering(Exec::class) {
    group = "build"
    description = "Builds libsaucer_kmp_jni.so for $classifier."
    onlyIf { canBuildHere }
    dependsOn(configureJniLibrary)
    workingDir = cmakeBuildDir.get().asFile
    commandLine(cmakeExecutable, "--build", ".", "--target", "saucer_kmp_jni", "--config", "Release")
    inputs.dir(rootProject.file("native"))
    inputs.file(rootProject.file("jni/jni_bridge.cpp"))
    outputs.file(nativeOutputDir.map { it.file(libFile) })
}

tasks.named<Copy>("processResources") {
    dependsOn(buildJniLibrary)
    from(buildJniLibrary.map { it.outputs.files }) {
        include(libFile)
        into(resourceDir)
    }
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    signAllPublications()
    coordinates(
        groupId = rootProject.group.toString(),
        artifactId = "saucer-kmp-jni-jvm-$classifier",
        version = rootProject.version.toString(),
    )
    pom {
        name.set("saucer-kmp-jni-jvm-$classifier")
        description.set(
            "Prebuilt JNI shared library for saucer-kmp on $jniOs/$jniArch. " +
                "Loaded automatically by NativeLoader; not intended to be depended on directly.",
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
            connection.set("scm:git:git@github.com/Enaium/saucer-kmp.git")
            developerConnection.set("scm:git:git@github.com:Enaium/saucer-kmp.git")
        }
        issueManagement {
            system.set("GitHub")
            url.set("https://github.com/Enaium/saucer-kmp/issues")
        }
    }
}
