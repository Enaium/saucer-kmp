package cn.enaium.saucer.examples.reactvite

import cn.enaium.saucer.Application
import cn.enaium.saucer.Size
import cn.enaium.saucer.Smartview
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import cn.enaium.saucer.examples.reactvite.assets.Resources

private fun mime(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
    "html" -> "text/html; charset=utf-8"
    "js", "mjs" -> "application/javascript"
    "css" -> "text/css"
    "json", "map" -> "application/json"
    "svg" -> "image/svg+xml"
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "ico" -> "image/x-icon"
    "woff" -> "font/woff"
    "woff2" -> "font/woff2"
    "ttf" -> "font/ttf"
    "wasm" -> "application/wasm"
    else -> "application/octet-stream"
}

fun main() {
    val app = Application.create("saucer-example-react-vite")
    var window: Window? = null
    var webview: Webview? = null
    var smartview: Smartview? = null

    try {
        app.run {
            val currentWindow = Window.create(app)
            window = currentWindow
            currentWindow.title = "Vite + React – saucer"
            currentWindow.size = Size(1000, 720)

            val view = Webview.create(currentWindow)
            val bridge = Smartview(view)
            webview = view
            smartview = bridge
            view.setDevTools(true)

            bridge.expose("ping") {
                JsonPrimitive("pong from Kotlin")
            }
            bridge.expose("add") { params ->
                val args = params as JsonArray
                JsonPrimitive((args[0] as JsonPrimitive).double + (args[1] as JsonPrimitive).double)
            }

            for (path in Resources.paths) {
                val content = Resources.readBytes(path) ?: continue
                view.embed("/$path", content, mime(path))
            }
            view.serve("/index.html")

            currentWindow.show()
        }
    } finally {
        smartview?.close()
        webview?.close()
        window?.close()
        app.close()
    }
}
