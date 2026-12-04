# saucer-kmp

Kotlin Multiplatform bindings for [saucer](https://github.com/saucer/saucer) —
build small, fast desktop apps with Kotlin and web technologies.

- **Version:** `1.0.0-fixed.8.2.0`
- **Coordinates:** `cn.enaium.saucer:saucer-kmp`
- **License:** MIT

## Targets

| Platform | Kotlin target | Native library |
| --- | --- | --- |
| JVM | `jvm` (Java 21) | per-OS/arch JNI artifacts |
| macOS arm64 | `macosArm64` | static, embedded in the klib |
| macOS x86_64 | `macosX64` | static, embedded in the klib |
| Linux x86_64 / arm64 | `linuxX64`, `linuxArm64` | static, embedded in the klib |
| Windows x86_64 | `mingwX64` | bindings-only klib (see below) |

The JVM target resolves one of the prebuilt JNI artifacts at runtime:

```
cn.enaium.saucer:saucer-kmp-jni-jvm-darwin-aarch64
cn.enaium.saucer:saucer-kmp-jni-jvm-darwin-x86_64
cn.enaium.saucer:saucer-kmp-jni-jvm-linux-x86_64
cn.enaium.saucer:saucer-kmp-jni-jvm-linux-aarch64
cn.enaium.saucer:saucer-kmp-jni-jvm-windows-x86_64
```

They are `runtimeOnly` dependencies of `saucer-kmp`; no manual loading is
needed.

> Kotlin 2.4.21 is required for the native Intel macOS target: Kotlin 2.5.0
> removed `macosX64`. Intel macOS is also supported through the JVM target
> (`darwin-x86_64` JNI artifact).

> **Windows native limitation:** saucer's Windows backend uses C++/WinRT and
> WRL, which are not available in MinGW. `mingwX64` therefore ships the
> bindings/klib without an embedded static library. Use the JVM target on
> Windows, or build a MinGW-compatible backend yourself.

## Usage

```kotlin
import cn.enaium.saucer.*

fun main() {
    val app = Application.create("my-app")
    try {
        app.run {
            val window = Window.create(app)
            window.title = "Hello from saucer-kmp"
            window.size = Size(900, 640)

            val webview = Webview.create(window)
            webview.setHtml("<h1>Hello, saucer!</h1>")
            window.show()
        }
    } finally {
        app.close()
    }
}
```

On macOS the JVM target must run on the process main thread:

```kotlin
jvmArgs("-XstartOnFirstThread")
```

### Async JS bridge

`Smartview` implements saucer's smartview-style `expose`/`evaluate` on top of
saucer's built-in IPC channel. Values are JSON (`kotlinx.serialization`):

```kotlin
val smartview = Smartview(webview)

smartview.expose("add") { params ->
    val args = params as JsonArray
    JsonPrimitive(args[0].jsonPrimitive.double + args[1].jsonPrimitive.double)
}

smartview.evaluate("1 + 2") { result ->
    println(result.getOrNull())
}
```

From JavaScript:

```js
await saucer.exposed.add(10, 5);
```

### Frontend resource embedding

The Vite and Compose Wasm examples use
[`embed-resource-kmp`](https://github.com/Enaium/embed-resource-kmp) instead of
generating a bespoke asset table:

- Vite examples run `bun install` / `bun run build`, then `embedres` scans
  `web/dist` and adds the generated `Resources` facade to `commonMain`.
- The Compose Wasm launcher embeds the `wasmJsBrowserDistribution` through the
  same plugin with compression enabled.
- The Compose Wasm web build applies `webpack.config.d/skiko-no-tail-call.js`.
  It rewrites Skiko's Wasm export wrappers to non-tail calls because WebKit
  27.2 miscompiles JS-to-Wasm tail calls with float arguments, leaving the
  canvas blank in WKWebView (WebKit bug 329421, CMP-10986).

The launchers iterate `Resources.paths`, call `Resources.readBytes(path)`, and
serve the files through `Webview.embed`.

### Modules

The official saucer modules are available:

- `cn.enaium.saucer.modules.Desktop` — file/folder pickers, mouse position, URI launch
- `cn.enaium.saucer.modules.Pdf` — export the current page as PDF
- `cn.enaium.saucer.modules.Loop` — explicit event-loop control

### Custom schemes

Register the scheme before creating the application, then handle it per
webview:

```kotlin
Saucer.registerScheme("app")

val webview = Webview.create(window)
webview.handleScheme("app") { request, executor ->
    val response = SchemeResponse.create("hello".encodeToByteArray(), "text/plain")
    executor.accept(response)
    response.close()
}
```

## Examples

Every example is an independent KMP module under `examples/`:

| Example | Description |
| --- | --- |
| `examples:multiple` | two webviews sharing one window, split on resize |
| `examples:embedding` | virtual files served from memory |
| `examples:expose` | JavaScript ↔ Kotlin functions and evaluation |
| `examples:desktop` | native pickers, mouse position, URI launch |
| `examples:pdf` | export the page as PDF |
| `examples:loop` | explicit loop module |
| `examples:macos-menu` | native macOS application menu (NSMenu) |
| `examples:frameless` | undecorated window with an HTML title bar |
| `examples:vue-vite` | Vite + Vue 3 production build embedded in Kotlin, with a JS → Kotlin bridge |
| `examples:react-vite` | Vite + React production build embedded in Kotlin, with a JS → Kotlin bridge |
| `examples:compose-wasm` | Compose Multiplatform for Web (Wasm) served by saucer, with a JS → Kotlin bridge |

```bash
./gradlew :examples:multiple:jvmRun                         # JVM
./gradlew :examples:multiple:runDebugExecutableMacosArm64   # native arm64
./gradlew :examples:multiple:runDebugExecutableMacosX64     # native x86_64
./gradlew :examples:macos-menu:jvmRun                       # JVM macOS menu
./gradlew :examples:macos-menu:runDebugExecutableMacosArm64 # native macOS arm64
./gradlew :examples:macos-menu:runDebugExecutableMacosX64   # native macOS x86_64
./gradlew :examples:frameless:jvmRun                        # frameless window (JVM)
./gradlew :examples:frameless:runDebugExecutableMacosArm64  # frameless window (arm64)
./gradlew :examples:frameless:runDebugExecutableMacosX64    # frameless window (x86_64)
./gradlew :examples:vue-vite:jvmRun                        # Vite + Vue
./gradlew :examples:react-vite:jvmRun                      # Vite + React
./gradlew :examples:compose-wasm:jvmRun                    # Compose Wasm launcher
```

## Building

The upstream sources are git submodules under `includes/`, pinned to the
`ver/8.2.0` branch:

```text
includes/saucer
includes/bindings
includes/desktop
includes/pdf
includes/loop
```

```bash
git submodule update --init --recursive
```

The upstream C bindings are patched for saucer 8.2.0 at build time (see
`native/patches/bindings-8.2.0.patch`); the submodule working tree is not
modified.

Requirements:

- JDK 21
- CMake 4.3+ (saucer 8.2.0 requires it)
  - Gradle resolves CMake from `PATH` and common install locations (Homebrew,
    `/usr/local`, CMake.app) so IDE-launched daemons with a reduced `PATH`
    still work. Override with `-PcmakePath=/path/to/cmake` if needed.
- macOS: Xcode command line tools
- Linux: `webkitgtk-6.0`, `gtk4`, `libadwaita-1`, `json-glib`, GCC 14+/Clang 20+
- Windows (JVM JNI only): Visual Studio 2022 toolchain
- Bun for the Vite examples (`examples/vue-vite`, `examples/react-vite`)
- Kotlin/Wasm toolchain downloads (Node, Yarn, Binaryen) for `examples:compose-wasm`

```bash
./gradlew :saucer-kmp:jvmTest
./gradlew :saucer-kmp:macosArm64Test      # on macOS (arm64)
./gradlew :saucer-kmp:macosX64Test        # on Intel macOS
./gradlew :saucer-kmp:linuxX64Test        # on Linux
```

## Publishing

The `Test` workflow publishes the current platform's artifacts (and their
signatures) to Maven Local. The `Publish` workflow uploads to Maven Central
from the runner that can build each target.

Required secrets:

| Secret | Purpose |
| --- | --- |
| `MAVEN_CENTRAL_USERNAME` / `MAVEN_CENTRAL_PASSWORD` | Central Portal user token |
| `SIGNING_KEY` | base64-encoded PGP secret key ring |
| `SIGNING_KEY_ID` | 8-hex-digit key id |
| `SIGNING_PASSWORD` | key passphrase |
