package cn.enaium.saucer.examples.macosmenu

import cn.enaium.saucer.Application
import cn.enaium.saucer.Size
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window

private const val DEMO = """
<!DOCTYPE html>
<html>
<body>
    <h1>macOS global menu</h1>
    <p>Use the Application, File, Edit, View and Window menus in the macOS menu bar.</p>
    <ul>
        <li>File → Reload (⌘R)</li>
        <li>View → Toggle Developer Tools (⌥⌘I)</li>
        <li>Window → Minimize / Zoom / Close</li>
    </ul>
    <p>This example installs a native NSMenu on macOS.</p>
</body>
</html>
"""

/** Installs the platform menu bar; returns false when the platform has no global menu. */
expect fun installGlobalMenu(webview: Webview): Boolean

/**
 * Demonstrates a native macOS application menu (NSMenu).
 *
 * The JVM target uses the JNI bridge in `saucer-kmp`; the macOS native target
 * builds the menu directly with AppKit.
 */
fun main() {
    val app = Application.create("saucer-example-macos-menu")
    var window: Window? = null
    var webview: Webview? = null

    try {
        app.run {
            val currentWindow = Window.create(app)
            window = currentWindow
            currentWindow.title = "macOS Global Menu – ${platformName()}"
            currentWindow.size = Size(900, 640)

            val view = Webview.create(currentWindow)
            webview = view
            view.setDevTools(true)
            view.setHtml(DEMO)
            installGlobalMenu(view)

            currentWindow.show()
        }
    } finally {
        webview?.close()
        window?.close()
        app.close()
    }
}
