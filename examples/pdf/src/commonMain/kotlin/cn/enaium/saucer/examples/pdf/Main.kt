package cn.enaium.saucer.examples.pdf

import cn.enaium.saucer.Application
import cn.enaium.saucer.Size
import cn.enaium.saucer.Smartview
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window
import cn.enaium.saucer.modules.Pdf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonPrimitive

private const val DEMO = """
<!DOCTYPE html>
<html>
<body>
    <h1>Welcome to saucer!</h1>
    <p>This example demonstrates the PDF module.</p>
    <ul>
        <li>print(path: string)</li>
        <li>print_with(path: string, landscape: boolean)</li>
    </ul>
    <pre id="log"></pre>
    <script>
        const log = (line) => {
            document.getElementById("log").textContent += line + "\n";
        };
        (async () => {
            await saucer.exposed.print_with("saucer-example.pdf", false);
            log("saved saucer-example.pdf");
        })();
    </script>
</body>
</html>
"""

/**
 * Port of saucer's `examples/pdf`. The generated file is written to the
 * process working directory.
 */
fun main() {
    val app = Application.create("saucer-example-pdf")
    var window: Window? = null
    var webview: Webview? = null
    var smartview: Smartview? = null
    var pdf: Pdf? = null

    try {
        app.run {
            val currentWindow = Window.create(app)
            window = currentWindow
            currentWindow.title = "PDF – ${platformName()}"
            currentWindow.size = Size(900, 640)

            val view = Webview.create(currentWindow)
            val bridge = Smartview(view)
            val pdfModule = Pdf.create(view)
            webview = view
            smartview = bridge
            pdf = pdfModule

            bridge.expose("print") { params ->
                val path = (params as JsonArray).first().jsonPrimitive.content
                pdfModule.save(path)
                JsonNull
            }
            bridge.expose("print_with") { params ->
                val args = params as JsonArray
                val path = args[0].jsonPrimitive.content
                val landscape = (args.getOrNull(1)?.jsonPrimitive?.content ?: "false").toBoolean()
                pdfModule.save(path, landscape = landscape)
                JsonNull
            }

            view.setDevTools(true)
            view.setHtml(DEMO)
            currentWindow.show()
        }
    } finally {
        pdf?.close()
        smartview?.close()
        webview?.close()
        window?.close()
        app.close()
    }
}
