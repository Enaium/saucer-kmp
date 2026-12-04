package cn.enaium.saucer.examples.embedding

import cn.enaium.saucer.Application
import cn.enaium.saucer.Size
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window

private const val INDEX_HTML = """
<!DOCTYPE html>
<html>
<head>
    <meta charset="utf-8">
    <link rel="stylesheet" href="/style/style.css">
</head>
<body>
    <h1>Welcome to saucer!</h1>
    <p>This page, its stylesheet and script are embedded into the binary.</p>
    <p id="platform"></p>
    <button id="counter">Clicked 0 times</button>
    <script src="/src/index.js"></script>
</body>
</html>
"""

private const val STYLE_CSS = """
body {
    font-family: system-ui, sans-serif;
    margin: 2rem;
    background: #101418;
    color: #e8eaed;
}
button {
    padding: .6rem 1rem;
    font-size: 1rem;
    border-radius: .5rem;
    border: 1px solid #3c4043;
    background: #1a73e8;
    color: white;
}
"""

private const val INDEX_JS = """
document.getElementById("platform").textContent = "Platform: embedded KMP example";
let clicks = 0;
document.getElementById("counter").addEventListener("click", (event) => {
    clicks += 1;
    event.target.textContent = "Clicked " + clicks + " times";
});
"""

/**
 * Port of saucer's `examples/embedding`: serves virtual files from memory.
 */
fun main() {
    val app = Application.create("saucer-example-embedding")
    var window: Window? = null
    var webview: Webview? = null

    try {
        app.run {
            val currentWindow = Window.create(app)
            window = currentWindow
            currentWindow.title = "Embedding – ${platformName()}"
            currentWindow.size = Size(900, 640)

            val view = Webview.create(currentWindow)
            webview = view
            view.embed("/src/index.html", INDEX_HTML, "text/html; charset=utf-8")
            view.embed("/src/index.js", INDEX_JS, "application/javascript")
            view.embed("/style/style.css", STYLE_CSS, "text/css")
            view.setDevTools(true)
            view.serve("/src/index.html")

            currentWindow.show()
        }
    } finally {
        webview?.close()
        window?.close()
        app.close()
    }
}
