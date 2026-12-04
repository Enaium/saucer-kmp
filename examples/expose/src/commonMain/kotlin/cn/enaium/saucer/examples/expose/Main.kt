package cn.enaium.saucer.examples.expose

import cn.enaium.saucer.Application
import cn.enaium.saucer.Size
import cn.enaium.saucer.Smartview
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double

private const val DEMO = """
<!DOCTYPE html>
<html>
<body>
    <h1>Welcome to saucer!</h1>
    <p>This example demonstrates the JS &lt;-&gt; Kotlin bridge.</p>
    <ul>
        <li>add(number, number)</li>
        <li>add_object({ a: number, b: number })</li>
        <li>divide(number, number)</li>
    </ul>
    <pre id="log"></pre>
    <script>
        const log = (line) => {
            document.getElementById("log").textContent += line + "\n";
        };

        (async () => {
            log("add(10, 5) = " + await saucer.exposed.add(10, 5));
            log("add_object({a: 2, b: 3}) = " + await saucer.exposed.add_object({a: 2, b: 3}));
            log("divide(10, 5) = " + await saucer.exposed.divide(10, 5));
            try {
                await saucer.exposed.divide(1, 0);
            } catch (e) {
                log("divide(1, 0) rejected: " + e);
            }
        })();
    </script>
</body>
</html>
"""

private fun JsonArray.number(index: Int): Double = (this[index] as JsonPrimitive).double

/**
 * Port of saucer's `examples/expose`, implemented with the JSON bridge in
 * [Smartview] (saucer's C API does not expose the C++ smartview directly).
 */
fun main() {
    val app = Application.create("saucer-example-expose")
    var window: Window? = null
    var webview: Webview? = null
    var smartview: Smartview? = null

    try {
        app.run {
            val currentWindow = Window.create(app)
            window = currentWindow
            currentWindow.title = "Expose – ${platformName()}"
            currentWindow.size = Size(900, 640)

            val view = Webview.create(currentWindow)
            val bridge = Smartview(view)
            webview = view
            smartview = bridge

            bridge.expose("add") { params ->
                val args = params as JsonArray
                JsonPrimitive(args.number(0) + args.number(1))
            }

            bridge.expose("add_object") { params ->
                val objectValue = params as JsonObject
                val a = (objectValue["a"] as JsonPrimitive).double
                val b = (objectValue["b"] as JsonPrimitive).double
                JsonPrimitive(a + b)
            }

            bridge.expose("divide") { params ->
                val args = params as JsonArray
                val divisor = args.number(1)
                require(divisor != 0.0) { "Second operand must not be zero" }
                JsonPrimitive(args.number(0) / divisor)
            }

            view.setDevTools(true)
            view.setHtml(DEMO)
            currentWindow.show()
        }
    } finally {
        smartview?.close()
        webview?.close()
        window?.close()
        app.close()
    }
}
