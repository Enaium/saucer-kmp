package cn.enaium.saucer

import cn.enaium.saucer.internal.Native

/** Global saucer entry points. */
object Saucer {
    /** Version of the underlying saucer library. */
    val version: String
        get() = Native.version()

    /**
     * Registers a custom URL scheme before any application is created.
     *
     * The same name can later be handled per webview with
     * [Webview.handleScheme].
     */
    fun registerScheme(name: String) = Native.webviewRegisterScheme(name)
}
