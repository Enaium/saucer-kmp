package cn.enaium.saucer.examples.frameless

import cn.enaium.saucer.Application
import cn.enaium.saucer.Bounds
import cn.enaium.saucer.Color
import cn.enaium.saucer.Decoration
import cn.enaium.saucer.Size
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window

private const val DEMO = """
<!DOCTYPE html>
<html>
<head>
    <meta charset="utf-8">
    <style>
        html, body {
            margin: 0;
            height: 100%;
            overflow: hidden;
            font-family: system-ui, sans-serif;
            color: #e8eaed;
            background: transparent;
        }
        body {
            background: #101418;
        }
        .titlebar {
            display: flex;
            align-items: center;
            justify-content: space-between;
            height: 42px;
            padding: 0 12px;
            background: #171b21;
            border-bottom: 1px solid #2a2f36;
            user-select: none;
            -webkit-user-select: none;
        }
        .titlebar .title {
            font-size: 13px;
            font-weight: 600;
            letter-spacing: .02em;
            opacity: .9;
        }
        .controls {
            display: flex;
            gap: 6px;
        }
        .controls button {
            width: 28px;
            height: 28px;
            padding: 0;
            border-radius: 7px;
            border: 1px solid #343a42;
            background: #20262e;
            color: #e8eaed;
            font-size: 14px;
            line-height: 1;
            cursor: pointer;
        }
        .controls button:hover {
            background: #2b333d;
        }
        .controls .close:hover {
            background: #b3261e;
            border-color: #b3261e;
        }
        main {
            padding: 1.5rem 2rem;
        }
        h1 { margin-top: 0; }
        code {
            background: #1b2027;
            border: 1px solid #2a3038;
            border-radius: 5px;
            padding: .1rem .35rem;
        }
    </style>
</head>
<body>
    <header class="titlebar" data-webview-drag>
        <span class="title">Frameless window</span>
        <div class="controls">
            <button data-webview-minimize title="Minimize">–</button>
            <button data-webview-maximize title="Maximize">□</button>
            <button class="close" data-webview-close title="Close">×</button>
        </div>
    </header>
    <main>
        <h1>Frameless window</h1>
        <p>This window has no native decorations. The title bar above is HTML.</p>
        <p>Drag it with <code>data-webview-drag</code>, and use the HTML buttons
        for minimize, maximize and close.</p>
    </main>
</body>
</html>
"""

/**
 * Demonstrates a frameless/undecorated window with a custom HTML title bar.
 *
 * Saucer injects a script that maps `data-webview-*` attributes to window
 * actions, so the whole title bar is implemented in the page.
 */
fun main() {
    val app = Application.create("saucer-example-frameless")
    var window: Window? = null
    var webview: Webview? = null

    try {
        app.run {
            val currentWindow = Window.create(app)
            window = currentWindow
            currentWindow.title = "Frameless – ${platformName()}"
            currentWindow.size = Size(900, 620)
            currentWindow.decorations = Decoration.NONE
            currentWindow.background = Color.TRANSPARENT

            val view = Webview.create(currentWindow)
            webview = view
            view.background = Color.TRANSPARENT
            view.setHtml(DEMO)

            currentWindow.onResize { size ->
                view.bounds = Bounds(0, 0, size.width, size.height)
            }
            view.bounds = Bounds(0, 0, currentWindow.size.width, currentWindow.size.height)

            currentWindow.show()
        }
    } finally {
        webview?.close()
        window?.close()
        app.close()
    }
}
