package cn.enaium.saucer

import cn.enaium.saucer.internal.Jni

/**
 * JVM access to the macOS application menu bar.
 *
 * Installing a menu replaces saucer's default menu with an Application/File/
 * View/Edit/Window menu. Returns `false` when the process is not running on
 * macOS (the native target has its own AppKit implementation).
 */
object MacosGlobalMenu {
    fun install(webview: Webview): Boolean = Jni.nInstallMacosMenu(webview.handle)
}
