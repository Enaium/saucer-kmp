package cn.enaium.saucer.examples.multiple

import cn.enaium.saucer.Application
import cn.enaium.saucer.Bounds
import cn.enaium.saucer.Size
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window

/**
 * Port of saucer's `examples/multiple`: two webviews share one window and
 * split its client area on resize.
 */
fun main() {
    val app = Application.create("saucer-example-multiple")
    var window: Window? = null
    var first: Webview? = null
    var second: Webview? = null

    try {
        app.run {
            val currentWindow = Window.create(app)
            window = currentWindow
            currentWindow.title = "Multiple – ${platformName()}"
            currentWindow.size = Size(1100, 720)

            val firstView = Webview.create(currentWindow)
            val secondView = Webview.create(currentWindow)
            first = firstView
            second = secondView

            firstView.setUrl("https://github.com/saucer/saucer")
            secondView.setUrl("https://codeberg.org/saucer/saucer")

            firstView.setDevTools(true)
            secondView.setDevTools(true)

            fun layout(width: Int, height: Int) {
                val left = width / 2
                firstView.bounds = Bounds(0, 0, left, height)
                secondView.bounds = Bounds(left, 0, width - left, height)
            }

            currentWindow.onResize { size -> layout(size.width, size.height) }
            layout(currentWindow.size.width, currentWindow.size.height)

            currentWindow.show()
        }
    } finally {
        first?.close()
        second?.close()
        window?.close()
        app.close()
    }
}
