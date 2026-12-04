package cn.enaium.saucer.examples.desktop

import cn.enaium.saucer.Application
import cn.enaium.saucer.Size
import cn.enaium.saucer.Smartview
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window
import cn.enaium.saucer.modules.Desktop
import cn.enaium.saucer.modules.PickerOptions
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

private const val DEMO = """
<!DOCTYPE html>
<html>
<body>
    <h1>Welcome to saucer!</h1>
    <p>This example demonstrates the desktop module.</p>
    <ul>
        <li>pick_folder()</li>
        <li>pick_file()</li>
        <li>pick_files()</li>
        <li>open(url)</li>
        <li>mouse_position()</li>
    </ul>
    <pre id="log"></pre>
    <script>
        const log = (line) => {
            document.getElementById("log").textContent += line + "\n";
        };
        (async () => {
            log("mouse_position() = " + JSON.stringify(await saucer.exposed.mouse_position()));
            log("pick_file() = " + await saucer.exposed.pick_file());
            log("pick_folder() = " + await saucer.exposed.pick_folder());
            log("pick_files() = " + JSON.stringify(await saucer.exposed.pick_files()));
        })();
    </script>
</body>
</html>
"""

/** Port of saucer's `examples/desktop`. */
fun main() {
    val app = Application.create("saucer-example-desktop")
    var window: Window? = null
    var webview: Webview? = null
    var smartview: Smartview? = null
    var desktop: Desktop? = null

    try {
        app.run {
            val currentWindow = Window.create(app)
            window = currentWindow
            currentWindow.title = "Desktop – ${platformName()}"
            currentWindow.size = Size(900, 640)

            val view = Webview.create(currentWindow)
            val bridge = Smartview(view)
            val desktopModule = Desktop.create(app)
            webview = view
            smartview = bridge
            desktop = desktopModule

            bridge.expose("pick_file") {
                desktopModule.pickFile(PickerOptions(filters = listOf("png", "jpg", "txt")))
                    ?.let(::JsonPrimitive) ?: JsonNull
            }
            bridge.expose("pick_folder") {
                desktopModule.pickFolder()?.let(::JsonPrimitive) ?: JsonNull
            }
            bridge.expose("pick_files") {
                JsonArray(desktopModule.pickFiles().map(::JsonPrimitive))
            }
            bridge.expose("open") { params ->
                val url = (params as JsonArray).first().jsonPrimitive.content
                desktopModule.open(url)
                JsonNull
            }
            bridge.expose("mouse_position") {
                val position = desktopModule.mousePosition
                JsonArray(listOf(JsonPrimitive(position.x), JsonPrimitive(position.y)))
            }

            view.setDevTools(true)
            view.setHtml(DEMO)
            currentWindow.show()
        }
    } finally {
        desktop?.close()
        smartview?.close()
        webview?.close()
        window?.close()
        app.close()
    }
}
