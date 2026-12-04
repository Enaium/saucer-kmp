package cn.enaium.saucer

import cn.enaium.saucer.internal.EventRegistry
import cn.enaium.saucer.internal.ListenerBook
import cn.enaium.saucer.internal.Native

/** Options used when creating a [Webview]. */
data class WebviewOptions(
    /** Enable browser attributes (platform-specific). */
    val attributes: Boolean = true,
    /** Persist cookies between runs. */
    val persistentCookies: Boolean = true,
    /** Enable hardware acceleration. */
    val hardwareAcceleration: Boolean = true,
    /** Directory used for browser storage. */
    val storagePath: String? = null,
    /** Custom user agent. */
    val userAgent: String? = null,
    /** Additional browser command line flags. */
    val browserFlags: List<String> = emptyList(),
)

/** A webview attached to a [Window]. */
class Webview internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    val isClosed: Boolean
        get() = closed

    /** A copy of the current URL; the caller owns it. */
    val url: Url
        get() = Url(Native.webviewUrl(handle))

    /** The current URL as a string. */
    val urlString: String
        get() {
            val url = Url(Native.webviewUrl(handle))
            return try {
                url.string
            } finally {
                url.close()
            }
        }

    val favicon: Icon?
        get() = Native.webviewFavicon(handle)?.let { Icon(it) }

    val pageTitle: String
        get() = Native.webviewPageTitle(handle)

    val devTools: Boolean
        get() = Native.webviewDevTools(handle)

    val contextMenu: Boolean
        get() = Native.webviewContextMenu(handle)

    val forceDark: Boolean
        get() = Native.webviewForceDark(handle)

    var background: Color
        get() = Native.webviewBackground(handle)
        set(value) = Native.webviewSetBackground(handle, value)

    var bounds: Bounds
        get() = Native.webviewBounds(handle)
        set(value) = Native.webviewSetBounds(handle, value)

    fun setUrl(url: Url) = Native.webviewSetUrl(handle, url.handle)

    fun setUrl(url: String) = Native.webviewSetUrlString(handle, url)

    fun setHtml(html: String) = Native.webviewSetHtml(handle, html)

    fun setDevTools(value: Boolean) = Native.webviewSetDevTools(handle, value)

    fun setContextMenu(value: Boolean) = Native.webviewSetContextMenu(handle, value)

    fun setForceDark(value: Boolean) = Native.webviewSetForceDark(handle, value)

    fun resetBounds() = Native.webviewResetBounds(handle)

    fun back() = Native.webviewBack(handle)

    fun forward() = Native.webviewForward(handle)

    fun reload() = Native.webviewReload(handle)

    /** Serves the directory at [path] under the application's origin. */
    fun serve(path: String) = Native.webviewServe(handle, path)

    /** Embeds [content] at [path] (used together with [serve]). */
    fun embed(path: String, content: ByteArray, mime: String) =
        Native.webviewEmbed(handle, path, content, mime)

    fun embed(path: String, content: String, mime: String = "text/html; charset=utf-8") =
        embed(path, content.encodeToByteArray(), mime)

    fun unembed(path: String) = Native.webviewUnembed(handle, path)

    fun unembedAll() = Native.webviewUnembedAll(handle)

    fun execute(code: String) = Native.webviewExecute(handle, code)

    fun inject(
        code: String,
        time: ScriptTime = ScriptTime.READY,
        noFrames: Boolean = false,
        clearable: Boolean = true,
    ): Long = Native.webviewInject(handle, code, time, noFrames, clearable)

    fun uninject(id: Long) = Native.webviewUninject(handle, id)

    fun uninjectAll() = Native.webviewUninjectAll(handle)

    fun handleScheme(name: String, handler: SchemeHandler) {
        check(!closed) { "Webview is closed" }
        Native.webviewHandleScheme(handle, name) { request, executor ->
            try {
                handler.handle(request, executor)
            } catch (throwable: Throwable) {
                executor.reject(SchemeError.FAILED)
            }
        }
    }

    fun removeScheme(name: String) = Native.webviewRemoveScheme(handle, name)

    fun onPermission(callback: (PermissionRequest) -> Status): Long =
        register(WebviewEvent.PERMISSION) { Native.webviewOnPermission(handle, callback) }

    fun onFullscreen(callback: (Boolean) -> Policy): Long =
        register(WebviewEvent.FULLSCREEN) { Native.webviewOnFullscreen(handle, callback) }

    fun onDomReady(callback: () -> Unit): Long =
        register(WebviewEvent.DOM_READY) { Native.webviewOnDomReady(handle, callback) }

    fun onNavigated(callback: (Url) -> Unit): Long =
        register(WebviewEvent.NAVIGATED) { Native.webviewOnNavigated(handle, callback) }

    fun onNavigate(callback: (Navigation) -> Policy): Long =
        register(WebviewEvent.NAVIGATE) { Native.webviewOnNavigate(handle, callback) }

    fun onMessage(callback: (String) -> Status): Long =
        register(WebviewEvent.MESSAGE) { Native.webviewOnMessage(handle, callback) }

    fun onRequest(callback: (Url) -> Unit): Long =
        register(WebviewEvent.REQUEST) { Native.webviewOnRequest(handle, callback) }

    fun onFavicon(callback: (Icon) -> Unit): Long =
        register(WebviewEvent.FAVICON) { Native.webviewOnFavicon(handle, callback) }

    fun onTitle(callback: (String) -> Unit): Long =
        register(WebviewEvent.TITLE) { Native.webviewOnTitle(handle, callback) }

    fun onLoad(callback: (LoadState) -> Unit): Long =
        register(WebviewEvent.LOAD) { Native.webviewOnLoad(handle, callback) }

    fun off(event: WebviewEvent, listener: Long) {
        Native.webviewOff(handle, event.id, listener)
        ListenerBook.remove(handle, event.id, listener)
        EventRegistry.remove(listener)
    }

    fun offAll(event: WebviewEvent) {
        Native.webviewOffAll(handle, event.id)
        EventRegistry.clear(ListenerBook.take(handle, event.id))
    }

    private inline fun register(event: WebviewEvent, block: () -> Long): Long {
        check(!closed) { "Webview is closed" }
        val id = block()
        ListenerBook.add(handle, event.id, id)
        return id
    }

    override fun close() {
        if (!closed) {
            closed = true
            Native.webviewFree(handle)
            EventRegistry.clear(ListenerBook.takeAll(handle))
        }
    }

    companion object {
        fun create(window: Window, options: WebviewOptions = WebviewOptions()): Webview =
            Webview(Native.webviewNew(window.handle, options))
    }
}
