package cn.enaium.saucer.examples.loop

import cn.enaium.saucer.Application
import cn.enaium.saucer.Size
import cn.enaium.saucer.Webview
import cn.enaium.saucer.Window
import cn.enaium.saucer.modules.Loop

/**
 * Port of saucer's `examples/loop`: drives the event loop explicitly through
 * the loop module instead of [Application.run].
 */
fun main() {
    val app = Application.create("saucer-example-loop")
    val loop = Loop.create(app)
    try {
        val window = Window.create(app)
        window.title = "Loop – ${platformName()}"
        window.size = Size(900, 640)

        val webview = Webview.create(window)
        try {
            webview.setUrl("https://github.com/saucer/saucer")

            window.show()
            loop.run()
        } finally {
            webview.close()
            window.close()
        }
    } finally {
        loop.close()
        app.close()
    }
}
