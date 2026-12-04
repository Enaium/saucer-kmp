package cn.enaium.saucer.examples.macosmenu

import cn.enaium.saucer.MacosGlobalMenu
import cn.enaium.saucer.Webview

actual fun installGlobalMenu(webview: Webview): Boolean = MacosGlobalMenu.install(webview)
