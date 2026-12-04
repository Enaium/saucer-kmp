@file:OptIn(ExperimentalForeignApi::class)

package cn.enaium.saucer.internal

import cn.enaium.saucer.Bounds
import cn.enaium.saucer.Color
import cn.enaium.saucer.Decoration
import cn.enaium.saucer.Icon
import cn.enaium.saucer.LoadState
import cn.enaium.saucer.Navigation
import cn.enaium.saucer.PermissionRequest
import cn.enaium.saucer.Policy
import cn.enaium.saucer.Position
import cn.enaium.saucer.Screen
import cn.enaium.saucer.SchemeError
import cn.enaium.saucer.SchemeExecutor
import cn.enaium.saucer.SchemeRequest
import cn.enaium.saucer.ScriptTime
import cn.enaium.saucer.Size
import cn.enaium.saucer.Status
import cn.enaium.saucer.Url
import cn.enaium.saucer.WebviewOptions
import cn.enaium.saucer.modules.PickerOptions
import cn.enaium.saucer.c.*
import cnames.structs.*
import kotlinx.cinterop.*

@OptIn(ExperimentalForeignApi::class)
private fun <T : CPointed> CPointer<T>?.ptrHandle(): Long = this?.toLong() ?: 0L

// -----------------------------------------------------------------------
// Callback storage
// -----------------------------------------------------------------------

private val references = HashMap<Long, StableRef<Long>>()
private val targets = HashMap<Long, Pair<Long, Int>>()
private val nativeListenerIds = HashMap<Long, Long>()

private fun retain(id: Long, target: Long = 0, event: Int = -1): COpaquePointer {
    val reference = StableRef.create(id)
    references[id] = reference
    targets[id] = target to event
    return reference.asCPointer()
}

private fun release(id: Long) {
    references.remove(id)?.dispose()
    targets.remove(id)
    nativeListenerIds.remove(id)
}

private fun releaseAll(target: Long, event: Int? = null) {
    val ids = targets.filterValues { (handle, type) ->
        handle == target && (event == null || type == event)
    }.keys.toList()
    ids.forEach {
        EventRegistry.remove(it)
        release(it)
    }
}

private fun callbackId(data: COpaquePointer?): Long? = data?.asStableRef<Long>()?.get()

private fun listener(kid: Long, cid: ULong): Long {
    nativeListenerIds[kid] = cid.toLong()
    return kid
}

private fun nativeId(kid: Long): ULong = (nativeListenerIds.remove(kid) ?: kid).toULong()

private fun onApplicationRun(app: CPointer<saucer_application>?, data: COpaquePointer?) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Long) -> Unit>(id)?.invoke(app.ptrHandle())
}

private fun onApplicationFinish(app: CPointer<saucer_application>?, data: COpaquePointer?) = Unit

private fun onApplicationPost(data: COpaquePointer?) {
    val id = callbackId(data) ?: return
    (EventRegistry.remove(id) as? () -> Unit)?.invoke()
    release(id)
}

private fun onApplicationQuit(app: CPointer<saucer_application>?, data: COpaquePointer?): UByte {
    val id = callbackId(data) ?: return SAUCER_POLICY_ALLOW.toUByte()
    return (EventRegistry.get<() -> Policy>(id)?.invoke() ?: Policy.BLOCK).value.toUByte()
}

private fun onWindowDecorated(
    window: CPointer<saucer_window>?,
    decoration: UByte,
    data: COpaquePointer?,
) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Decoration) -> Unit>(id)?.invoke(Decoration.of(decoration.toInt()))
}

private fun onWindowMaximize(window: CPointer<saucer_window>?, value: Boolean, data: COpaquePointer?) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Boolean) -> Unit>(id)?.invoke(value)
}

private fun onWindowMinimize(window: CPointer<saucer_window>?, value: Boolean, data: COpaquePointer?) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Boolean) -> Unit>(id)?.invoke(value)
}

private fun onWindowClosed(window: CPointer<saucer_window>?, data: COpaquePointer?) {
    val id = callbackId(data) ?: return
    EventRegistry.get<() -> Unit>(id)?.invoke()
}

private fun onWindowResize(
    window: CPointer<saucer_window>?,
    width: Int,
    height: Int,
    data: COpaquePointer?,
) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Size) -> Unit>(id)?.invoke(Size(width, height))
}

private fun onWindowFocus(window: CPointer<saucer_window>?, value: Boolean, data: COpaquePointer?) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Boolean) -> Unit>(id)?.invoke(value)
}

private fun onWindowClose(window: CPointer<saucer_window>?, data: COpaquePointer?): UByte {
    val id = callbackId(data) ?: return SAUCER_POLICY_ALLOW.toUByte()
    return (EventRegistry.get<() -> Policy>(id)?.invoke() ?: Policy.ALLOW).value.toUByte()
}

private fun onWebviewPermission(
    webview: CPointer<saucer_webview>?,
    request: CPointer<saucer_permission_request>?,
    data: COpaquePointer?,
): UByte {
    val id = callbackId(data) ?: return SAUCER_STATE_UNHANDLED.toUByte()
    val copy = saucer_permission_request_copy(request)
    return try {
        (EventRegistry.get<(PermissionRequest) -> Status>(id)?.invoke(
            PermissionRequest(copy.ptrHandle(), owned = false),
        ) ?: Status.UNHANDLED).value.toUByte()
    } finally {
        saucer_permission_request_free(copy)
    }
}

private fun onWebviewFullscreen(
    webview: CPointer<saucer_webview>?,
    value: Boolean,
    data: COpaquePointer?,
): UByte {
    val id = callbackId(data) ?: return SAUCER_POLICY_BLOCK.toUByte()
    return (EventRegistry.get<(Boolean) -> Policy>(id)?.invoke(value) ?: Policy.BLOCK).value.toUByte()
}

private fun onWebviewDomReady(webview: CPointer<saucer_webview>?, data: COpaquePointer?) {
    val id = callbackId(data) ?: return
    EventRegistry.get<() -> Unit>(id)?.invoke()
}

private fun onWebviewNavigated(
    webview: CPointer<saucer_webview>?,
    url: CPointer<saucer_url>?,
    data: COpaquePointer?,
) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Url) -> Unit>(id)?.invoke(Url(saucer_url_copy(url).ptrHandle()))
}

private fun onWebviewNavigate(
    webview: CPointer<saucer_webview>?,
    navigation: CPointer<saucer_navigation>?,
    data: COpaquePointer?,
): UByte {
    val id = callbackId(data) ?: return SAUCER_POLICY_ALLOW.toUByte()
    val callback = EventRegistry.get<(Navigation) -> Policy>(id) ?: return SAUCER_POLICY_ALLOW.toUByte()
    val url = Url(saucer_navigation_url(navigation).ptrHandle())
    return callback(
        Navigation(
            url,
            saucer_navigation_new_window(navigation),
            saucer_navigation_redirection(navigation),
            saucer_navigation_user_initiated(navigation),
        ),
    ).value.toUByte()
}

private fun onWebviewMessage(
    webview: CPointer<saucer_webview>?,
    message: CPointer<ByteVar>?,
    size: ULong,
    data: COpaquePointer?,
): UByte {
    val id = callbackId(data) ?: return SAUCER_STATE_UNHANDLED.toUByte()
    val callback = EventRegistry.get<(String) -> Status>(id) ?: return SAUCER_STATE_UNHANDLED.toUByte()
    val text = message?.readBytes(size.toInt())?.decodeToString().orEmpty()
    return callback(text).value.toUByte()
}

private fun onWebviewRequest(
    webview: CPointer<saucer_webview>?,
    url: CPointer<saucer_url>?,
    data: COpaquePointer?,
) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Url) -> Unit>(id)?.invoke(Url(saucer_url_copy(url).ptrHandle()))
}

private fun onWebviewFavicon(
    webview: CPointer<saucer_webview>?,
    icon: CPointer<saucer_icon>?,
    data: COpaquePointer?,
) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(Icon) -> Unit>(id)?.invoke(Icon(saucer_icon_copy(icon).ptrHandle()))
}

private fun onWebviewTitle(
    webview: CPointer<saucer_webview>?,
    title: CPointer<ByteVar>?,
    size: ULong,
    data: COpaquePointer?,
) {
    val id = callbackId(data) ?: return
    val text = title?.readBytes(size.toInt())?.decodeToString().orEmpty()
    EventRegistry.get<(String) -> Unit>(id)?.invoke(text)
}

private fun onWebviewLoad(webview: CPointer<saucer_webview>?, state: UByte, data: COpaquePointer?) {
    val id = callbackId(data) ?: return
    EventRegistry.get<(LoadState) -> Unit>(id)?.invoke(LoadState.of(state.toInt()))
}

private fun onSchemeHandler(
    request: CPointer<saucer_scheme_request>?,
    executor: CPointer<saucer_scheme_executor>?,
    data: COpaquePointer?,
) {
    val id = callbackId(data) ?: return
    val callback = EventRegistry.get<(SchemeRequest, SchemeExecutor) -> Unit>(id) ?: return
    val requestCopy = saucer_scheme_request_copy(request)
    val executorCopy = saucer_scheme_executor_copy(executor)
    try {
        callback(
            SchemeRequest(requestCopy.ptrHandle(), owned = false),
            SchemeExecutor(executorCopy.ptrHandle(), owned = false),
        )
    } finally {
        saucer_scheme_request_free(requestCopy)
        saucer_scheme_executor_free(executorCopy)
    }
}

internal actual object Native {
    // -----------------------------------------------------------------------
    // Handles / strings
    // -----------------------------------------------------------------------

    private fun <T : CPointed> Long.cp(): CPointer<T>? =
        if (this == 0L) null else interpretCPointer<T>(this.toCPointer<ByteVar>()!!.rawValue)

    private fun <T : CPointed> CPointer<T>?.handle(): Long = this?.toLong() ?: 0L

    private inline fun readString(block: (CPointer<ByteVar>?, CPointer<ULongVar>?) -> Unit): String =
        readBytes(block).decodeToString()

    private inline fun readBytes(block: (CPointer<ByteVar>?, CPointer<ULongVar>?) -> Unit): ByteArray = memScoped {
        val size = alloc<ULongVar>()
        block(null, size.ptr)
        val length = size.value.toInt()
        if (length <= 0) {
            return@memScoped ByteArray(0)
        }
        val bytes = ByteArray(length)
        bytes.usePinned { pinned -> block(pinned.addressOf(0), size.ptr) }
        bytes
    }

    // -----------------------------------------------------------------------
    // Application
    // -----------------------------------------------------------------------

    actual fun version(): String = saucer_version()?.toKString().orEmpty()

    actual fun applicationNew(id: String, quitOnLastWindowClosed: Boolean): Long = memScoped {
        val options = saucer_application_options_new(id.cstr.ptr)
        saucer_application_options_set_quit_on_last_window_closed(options, quitOnLastWindowClosed)
        val error = alloc<IntVar>()
        val app = saucer_application_new(options, error.ptr)
        saucer_application_options_free(options)
        if (app == null) throw cn.enaium.saucer.SaucerException(error.value)
        app.handle()
    }

    actual fun applicationFree(handle: Long) {
        releaseAll(handle)
        saucer_application_free(handle.cp())
    }

    actual fun applicationThreadSafe(handle: Long): Boolean = saucer_application_thread_safe(handle.cp())

    actual fun applicationScreens(handle: Long): List<Screen> = memScoped {
        val size = alloc<ULongVar>()
        saucer_application_screens(handle.cp(), null, size.ptr)
        val count = size.value.toInt()
        if (count <= 0) return@memScoped emptyList()

        val screens = allocArray<CPointerVar<saucer_screen>>(count)
        saucer_application_screens(handle.cp(), screens, size.ptr)

        buildList {
            for (index in 0 until count) {
                val screen = screens[index] ?: continue
                add(readScreen(screen))
                saucer_screen_free(screen)
            }
        }
    }

    private fun readScreen(screen: CPointer<saucer_screen>): Screen = memScoped {
        val x = alloc<IntVar>()
        val y = alloc<IntVar>()
        val w = alloc<IntVar>()
        val h = alloc<IntVar>()
        saucer_screen_position(screen, x.ptr, y.ptr)
        saucer_screen_size(screen, w.ptr, h.ptr)
        Screen(
            name = saucer_screen_name(screen)?.toKString().orEmpty(),
            position = Position(x.value, y.value),
            size = Size(w.value, h.value),
        )
    }

    actual fun applicationPost(handle: Long, block: () -> Unit) {
        val id = EventRegistry.register(block)
        saucer_application_post(handle.cp(), staticCFunction(::onApplicationPost), retain(id, handle))
    }

    actual fun applicationQuit(handle: Long) = saucer_application_quit(handle.cp())

    actual fun applicationRun(handle: Long, onReady: (Long) -> Unit): Int {
        val id = EventRegistry.register(onReady)
        val data = retain(id, handle)
        return try {
            saucer_application_run(
                handle.cp(),
                staticCFunction(::onApplicationRun),
                staticCFunction(::onApplicationFinish),
                data,
            )
        } finally {
            release(id)
            EventRegistry.remove(id)
        }
    }

    actual fun applicationOnQuit(handle: Long, callback: () -> Policy): Long {
        val id = EventRegistry.register(callback)
        val cid = saucer_application_on(
            handle.cp(),
            SAUCER_APPLICATION_EVENT_QUIT.toUByte(),
            staticCFunction(::onApplicationQuit),
            false,
            retain(id, handle, SAUCER_APPLICATION_EVENT_QUIT),
        )
        return listener(id, cid)
    }

    actual fun applicationOff(handle: Long, event: Int, listener: Long) {
        saucer_application_off(handle.cp(), event.toUByte(), nativeId(listener))
        release(listener)
        EventRegistry.remove(listener)
    }

    actual fun applicationOffAll(handle: Long, event: Int) {
        saucer_application_off_all(handle.cp(), event.toUByte())
        releaseAll(handle, event)
    }

    // -----------------------------------------------------------------------
    // Window
    // -----------------------------------------------------------------------

    actual fun windowNew(application: Long): Long = memScoped {
        val error = alloc<IntVar>()
        val window = saucer_window_new(application.cp(), error.ptr)
        if (window == null) throw cn.enaium.saucer.SaucerException(error.value)
        window.handle()
    }

    actual fun windowFree(handle: Long) {
        releaseAll(handle)
        saucer_window_free(handle.cp())
    }

    actual fun windowVisible(handle: Long): Boolean = saucer_window_visible(handle.cp())
    actual fun windowFocused(handle: Long): Boolean = saucer_window_focused(handle.cp())
    actual fun windowMinimized(handle: Long): Boolean = saucer_window_minimized(handle.cp())
    actual fun windowMaximized(handle: Long): Boolean = saucer_window_maximized(handle.cp())
    actual fun windowResizable(handle: Long): Boolean = saucer_window_resizable(handle.cp())
    actual fun windowFullscreen(handle: Long): Boolean = saucer_window_fullscreen(handle.cp())
    actual fun windowAlwaysOnTop(handle: Long): Boolean = saucer_window_always_on_top(handle.cp())
    actual fun windowClickThrough(handle: Long): Boolean = saucer_window_click_through(handle.cp())

    actual fun windowTitle(handle: Long): String =
        readString { buffer, size -> saucer_window_title(handle.cp(), buffer, size) }

    actual fun windowBackground(handle: Long): Color = memScoped {
        val r = alloc<UByteVar>()
        val g = alloc<UByteVar>()
        val b = alloc<UByteVar>()
        val a = alloc<UByteVar>()
        saucer_window_background(handle.cp(), r.ptr, g.ptr, b.ptr, a.ptr)
        Color(r.value.toInt(), g.value.toInt(), b.value.toInt(), a.value.toInt())
    }

    actual fun windowDecorations(handle: Long): Decoration = Decoration.of(saucer_window_decorations(handle.cp()))

    actual fun windowSize(handle: Long): Size = readSize { w, h -> saucer_window_size(handle.cp(), w, h) }

    actual fun windowMaxSize(handle: Long): Size = readSize { w, h -> saucer_window_max_size(handle.cp(), w, h) }

    actual fun windowMinSize(handle: Long): Size = readSize { w, h -> saucer_window_min_size(handle.cp(), w, h) }

    actual fun windowPosition(handle: Long): Position = memScoped {
        val x = alloc<IntVar>()
        val y = alloc<IntVar>()
        saucer_window_position(handle.cp(), x.ptr, y.ptr)
        Position(x.value, y.value)
    }

    actual fun windowScreen(handle: Long): Screen? = saucer_window_screen(handle.cp())?.let {
        try {
            readScreen(it)
        } finally {
            saucer_screen_free(it)
        }
    }

    private inline fun readSize(block: (CPointer<IntVar>?, CPointer<IntVar>?) -> Unit): Size = memScoped {
        val w = alloc<IntVar>()
        val h = alloc<IntVar>()
        block(w.ptr, h.ptr)
        Size(w.value, h.value)
    }

    actual fun windowHide(handle: Long) = saucer_window_hide(handle.cp())
    actual fun windowShow(handle: Long) = saucer_window_show(handle.cp())
    actual fun windowClose(handle: Long) = saucer_window_close(handle.cp())
    actual fun windowFocus(handle: Long) = saucer_window_focus(handle.cp())
    actual fun windowStartDrag(handle: Long) = saucer_window_start_drag(handle.cp())
    actual fun windowStartResize(handle: Long, edge: Int) =
        saucer_window_start_resize(handle.cp(), edge.toUByte())

    actual fun windowSetMinimized(handle: Long, value: Boolean) = saucer_window_set_minimized(handle.cp(), value)
    actual fun windowSetMaximized(handle: Long, value: Boolean) = saucer_window_set_maximized(handle.cp(), value)
    actual fun windowSetResizable(handle: Long, value: Boolean) = saucer_window_set_resizable(handle.cp(), value)
    actual fun windowSetFullscreen(handle: Long, value: Boolean) = saucer_window_set_fullscreen(handle.cp(), value)
    actual fun windowSetAlwaysOnTop(handle: Long, value: Boolean) =
        saucer_window_set_always_on_top(handle.cp(), value)

    actual fun windowSetClickThrough(handle: Long, value: Boolean) =
        saucer_window_set_click_through(handle.cp(), value)

    actual fun windowSetIcon(handle: Long, icon: Long) = saucer_window_set_icon(handle.cp(), icon.cp())

    actual fun windowSetTitle(handle: Long, title: String) {
        memScoped { saucer_window_set_title(handle.cp(), title.cstr.ptr) }
    }

    actual fun windowSetBackground(handle: Long, color: Color) = saucer_window_set_background(
        handle.cp(),
        color.red.toUByte(),
        color.green.toUByte(),
        color.blue.toUByte(),
        color.alpha.toUByte(),
    )

    actual fun windowSetDecorations(handle: Long, decoration: Decoration) =
        saucer_window_set_decorations(handle.cp(), decoration.value.toUByte())

    actual fun windowSetSize(handle: Long, size: Size) =
        saucer_window_set_size(handle.cp(), size.width, size.height)

    actual fun windowSetMaxSize(handle: Long, size: Size) =
        saucer_window_set_max_size(handle.cp(), size.width, size.height)

    actual fun windowSetMinSize(handle: Long, size: Size) =
        saucer_window_set_min_size(handle.cp(), size.width, size.height)

    actual fun windowSetPosition(handle: Long, position: Position) =
        saucer_window_set_position(handle.cp(), position.x, position.y)

    actual fun windowOnDecorated(handle: Long, callback: (Decoration) -> Unit): Long = registerWindow(
        handle,
        SAUCER_WINDOW_EVENT_DECORATED,
        callback,
        staticCFunction(::onWindowDecorated),
    )

    actual fun windowOnMaximize(handle: Long, callback: (Boolean) -> Unit): Long = registerWindow(
        handle,
        SAUCER_WINDOW_EVENT_MAXIMIZE,
        callback,
        staticCFunction(::onWindowMaximize),
    )

    actual fun windowOnMinimize(handle: Long, callback: (Boolean) -> Unit): Long = registerWindow(
        handle,
        SAUCER_WINDOW_EVENT_MINIMIZE,
        callback,
        staticCFunction(::onWindowMinimize),
    )

    actual fun windowOnClosed(handle: Long, callback: () -> Unit): Long = registerWindow(
        handle,
        SAUCER_WINDOW_EVENT_CLOSED,
        callback,
        staticCFunction(::onWindowClosed),
    )

    actual fun windowOnResize(handle: Long, callback: (Size) -> Unit): Long = registerWindow(
        handle,
        SAUCER_WINDOW_EVENT_RESIZE,
        callback,
        staticCFunction(::onWindowResize),
    )

    actual fun windowOnFocus(handle: Long, callback: (Boolean) -> Unit): Long = registerWindow(
        handle,
        SAUCER_WINDOW_EVENT_FOCUS,
        callback,
        staticCFunction(::onWindowFocus),
    )

    actual fun windowOnClose(handle: Long, callback: () -> Policy): Long = registerWindow(
        handle,
        SAUCER_WINDOW_EVENT_CLOSE,
        callback,
        staticCFunction(::onWindowClose),
    )

    private fun registerWindow(
        handle: Long,
        event: Int,
        callback: Any,
        trampoline: COpaquePointer?,
    ): Long {
        val id = EventRegistry.register(callback)
        val cid = saucer_window_on(handle.cp(), event.toUByte(), trampoline, false, retain(id, handle, event))
        return listener(id, cid)
    }

    actual fun windowOff(handle: Long, event: Int, listener: Long) {
        saucer_window_off(handle.cp(), event.toUByte(), nativeId(listener))
        release(listener)
        EventRegistry.remove(listener)
    }

    actual fun windowOffAll(handle: Long, event: Int) {
        saucer_window_off_all(handle.cp(), event.toUByte())
        releaseAll(handle, event)
    }

    // -----------------------------------------------------------------------
    // Webview
    // -----------------------------------------------------------------------

    actual fun webviewNew(window: Long, options: WebviewOptions): Long = memScoped {
        val opts = saucer_webview_options_new(window.cp())
        saucer_webview_options_set_attributes(opts, options.attributes)
        saucer_webview_options_set_persistent_cookies(opts, options.persistentCookies)
        saucer_webview_options_set_hardware_acceleration(opts, options.hardwareAcceleration)
        options.storagePath?.let { saucer_webview_options_set_storage_path(opts, it.cstr.ptr) }
        options.userAgent?.let { saucer_webview_options_set_user_agent(opts, it.cstr.ptr) }
        options.browserFlags.forEach { saucer_webview_options_append_browser_flag(opts, it.cstr.ptr) }

        val error = alloc<IntVar>()
        val webview = saucer_webview_new(opts, error.ptr)
        saucer_webview_options_free(opts)
        if (webview == null) throw cn.enaium.saucer.SaucerException(error.value)
        webview.handle()
    }

    actual fun webviewFree(handle: Long) {
        schemeHandlers.keys.filter { it.first == handle }.forEach { key ->
            schemeHandlers.remove(key)?.let(::release)
        }
        releaseAll(handle)
        saucer_webview_free(handle.cp())
    }

    actual fun webviewUrl(handle: Long): Long = saucer_webview_url(handle.cp()).handle()

    actual fun webviewFavicon(handle: Long): Long? = saucer_webview_favicon(handle.cp())?.handle()

    actual fun webviewPageTitle(handle: Long): String =
        readString { buffer, size -> saucer_webview_page_title(handle.cp(), buffer, size) }

    actual fun webviewDevTools(handle: Long): Boolean = saucer_webview_dev_tools(handle.cp())

    actual fun webviewContextMenu(handle: Long): Boolean = saucer_webview_context_menu(handle.cp())

    actual fun webviewForceDark(handle: Long): Boolean = saucer_webview_force_dark(handle.cp())

    actual fun webviewBackground(handle: Long): Color = memScoped {
        val r = alloc<UByteVar>()
        val g = alloc<UByteVar>()
        val b = alloc<UByteVar>()
        val a = alloc<UByteVar>()
        saucer_webview_background(handle.cp(), r.ptr, g.ptr, b.ptr, a.ptr)
        Color(r.value.toInt(), g.value.toInt(), b.value.toInt(), a.value.toInt())
    }

    actual fun webviewBounds(handle: Long): Bounds = memScoped {
        val x = alloc<IntVar>()
        val y = alloc<IntVar>()
        val w = alloc<IntVar>()
        val h = alloc<IntVar>()
        saucer_webview_bounds(handle.cp(), x.ptr, y.ptr, w.ptr, h.ptr)
        Bounds(x.value, y.value, w.value, h.value)
    }

    actual fun webviewSetUrl(handle: Long, url: Long) = saucer_webview_set_url(handle.cp(), url.cp())

    actual fun webviewSetUrlString(handle: Long, url: String) {
        memScoped { saucer_webview_set_url_str(handle.cp(), url.cstr.ptr) }
    }

    actual fun webviewSetHtml(handle: Long, html: String) {
        memScoped { saucer_webview_set_html(handle.cp(), html.cstr.ptr) }
    }

    actual fun webviewSetDevTools(handle: Long, value: Boolean) = saucer_webview_set_dev_tools(handle.cp(), value)

    actual fun webviewSetContextMenu(handle: Long, value: Boolean) =
        saucer_webview_set_context_menu(handle.cp(), value)

    actual fun webviewSetForceDark(handle: Long, value: Boolean) = saucer_webview_set_force_dark(handle.cp(), value)

    actual fun webviewSetBackground(handle: Long, color: Color) = saucer_webview_set_background(
        handle.cp(),
        color.red.toUByte(),
        color.green.toUByte(),
        color.blue.toUByte(),
        color.alpha.toUByte(),
    )

    actual fun webviewResetBounds(handle: Long) = saucer_webview_reset_bounds(handle.cp())

    actual fun webviewSetBounds(handle: Long, bounds: Bounds) =
        saucer_webview_set_bounds(handle.cp(), bounds.x, bounds.y, bounds.width, bounds.height)

    actual fun webviewBack(handle: Long) = saucer_webview_back(handle.cp())
    actual fun webviewForward(handle: Long) = saucer_webview_forward(handle.cp())
    actual fun webviewReload(handle: Long) = saucer_webview_reload(handle.cp())

    actual fun webviewServe(handle: Long, path: String) {
        memScoped { saucer_webview_serve(handle.cp(), path.cstr.ptr) }
    }

    actual fun webviewEmbed(handle: Long, path: String, content: ByteArray, mime: String) {
        memScoped {
            val stash = if (content.isEmpty()) {
                saucer_stash_new_empty()
            } else {
                content.usePinned { pinned ->
                    saucer_stash_new_from(pinned.addressOf(0).reinterpret(), content.size.toULong())
                }
            }
            saucer_webview_embed(handle.cp(), path.cstr.ptr, stash, mime.cstr.ptr)
            saucer_stash_free(stash)
        }
    }

    actual fun webviewUnembedAll(handle: Long) = saucer_webview_unembed_all(handle.cp())

    actual fun webviewUnembed(handle: Long, path: String) {
        memScoped { saucer_webview_unembed(handle.cp(), path.cstr.ptr) }
    }

    actual fun webviewExecute(handle: Long, code: String) {
        memScoped { saucer_webview_execute(handle.cp(), code.cstr.ptr) }
    }

    actual fun webviewInject(
        handle: Long,
        code: String,
        time: ScriptTime,
        noFrames: Boolean,
        clearable: Boolean,
    ): Long = memScoped {
        saucer_webview_inject(handle.cp(), code.cstr.ptr, time.value.toUByte(), noFrames, clearable).toLong()
    }

    actual fun webviewUninjectAll(handle: Long) = saucer_webview_uninject_all(handle.cp())

    actual fun webviewUninject(handle: Long, id: Long) =
        saucer_webview_uninject(handle.cp(), id.toULong())

    private val schemeHandlers = HashMap<Pair<Long, String>, Long>()

    actual fun webviewHandleScheme(
        handle: Long,
        name: String,
        callback: (SchemeRequest, SchemeExecutor) -> Unit,
    ) {
        schemeHandlers.remove(handle to name)?.let(::release)
        val id = EventRegistry.register(callback)
        val data = retain(id, handle)
        schemeHandlers[handle to name] = id
        memScoped {
            saucer_webview_handle_scheme(
                handle.cp(),
                name.cstr.ptr,
                staticCFunction(::onSchemeHandler),
                data,
            )
        }
    }

    actual fun webviewRemoveScheme(handle: Long, name: String) {
        schemeHandlers.remove(handle to name)?.let(::release)
        memScoped { saucer_webview_remove_scheme(handle.cp(), name.cstr.ptr) }
    }

    actual fun webviewRegisterScheme(name: String) {
        memScoped { saucer_webview_register_scheme(name.cstr.ptr) }
    }

    actual fun webviewOnPermission(handle: Long, callback: (PermissionRequest) -> Status): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_PERMISSION, callback, staticCFunction(::onWebviewPermission))

    actual fun webviewOnFullscreen(handle: Long, callback: (Boolean) -> Policy): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_FULLSCREEN, callback, staticCFunction(::onWebviewFullscreen))

    actual fun webviewOnDomReady(handle: Long, callback: () -> Unit): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_DOM_READY, callback, staticCFunction(::onWebviewDomReady))

    actual fun webviewOnNavigated(handle: Long, callback: (Url) -> Unit): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_NAVIGATED, callback, staticCFunction(::onWebviewNavigated))

    actual fun webviewOnNavigate(handle: Long, callback: (Navigation) -> Policy): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_NAVIGATE, callback, staticCFunction(::onWebviewNavigate))

    actual fun webviewOnMessage(handle: Long, callback: (String) -> Status): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_MESSAGE, callback, staticCFunction(::onWebviewMessage))

    actual fun webviewOnRequest(handle: Long, callback: (Url) -> Unit): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_REQUEST, callback, staticCFunction(::onWebviewRequest))

    actual fun webviewOnFavicon(handle: Long, callback: (Icon) -> Unit): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_FAVICON, callback, staticCFunction(::onWebviewFavicon))

    actual fun webviewOnTitle(handle: Long, callback: (String) -> Unit): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_TITLE, callback, staticCFunction(::onWebviewTitle))

    actual fun webviewOnLoad(handle: Long, callback: (LoadState) -> Unit): Long =
        registerWebview(handle, SAUCER_WEBVIEW_EVENT_LOAD, callback, staticCFunction(::onWebviewLoad))

    private fun registerWebview(
        handle: Long,
        event: Int,
        callback: Any,
        trampoline: COpaquePointer?,
    ): Long {
        val id = EventRegistry.register(callback)
        val cid = saucer_webview_on(handle.cp(), event.toUByte(), trampoline, false, retain(id, handle, event))
        return listener(id, cid)
    }

    actual fun webviewOff(handle: Long, event: Int, listener: Long) {
        saucer_webview_off(handle.cp(), event.toUByte(), nativeId(listener))
        release(listener)
        EventRegistry.remove(listener)
    }

    actual fun webviewOffAll(handle: Long, event: Int) {
        saucer_webview_off_all(handle.cp(), event.toUByte())
        releaseAll(handle, event)
    }

    // -----------------------------------------------------------------------
    // Url
    // -----------------------------------------------------------------------

    actual fun urlParse(value: String): Long = memScoped {
        val error = alloc<IntVar>()
        val url = saucer_url_new_parse(value.cstr.ptr, error.ptr)
        if (url == null) throw cn.enaium.saucer.SaucerException(error.value)
        url.handle()
    }

    actual fun urlFrom(value: String): Long = memScoped {
        val error = alloc<IntVar>()
        val url = saucer_url_new_from(value.cstr.ptr, error.ptr)
        if (url == null) throw cn.enaium.saucer.SaucerException(error.value)
        url.handle()
    }

    actual fun urlNew(scheme: String, host: String?, port: Int?, path: String): Long = memScoped {
        val portValue = alloc<ULongVar>()
        if (port != null) portValue.value = port.toULong()
        saucer_url_new_opts(
            scheme.cstr.ptr,
            host?.cstr?.ptr,
            if (port != null) portValue.ptr else null,
            path.cstr.ptr,
        ).handle()
    }

    actual fun urlString(handle: Long): String =
        readString { buffer, size -> saucer_url_string(handle.cp(), buffer, size) }

    actual fun urlPath(handle: Long): String =
        readString { buffer, size -> saucer_url_path(handle.cp(), buffer, size) }

    actual fun urlScheme(handle: Long): String =
        readString { buffer, size -> saucer_url_scheme(handle.cp(), buffer, size) }

    actual fun urlHost(handle: Long): String =
        readString { buffer, size -> saucer_url_host(handle.cp(), buffer, size) }

    actual fun urlUser(handle: Long): String =
        readString { buffer, size -> saucer_url_user(handle.cp(), buffer, size) }

    actual fun urlPassword(handle: Long): String =
        readString { buffer, size -> saucer_url_password(handle.cp(), buffer, size) }

    actual fun urlPort(handle: Long): Int = memScoped {
        val port = alloc<ULongVar>()
        if (saucer_url_port(handle.cp(), port.ptr)) port.value.toInt() else -1
    }

    actual fun urlCopy(handle: Long): Long = saucer_url_copy(handle.cp()).handle()

    actual fun urlFree(handle: Long) = saucer_url_free(handle.cp())

    // -----------------------------------------------------------------------
    // Stash
    // -----------------------------------------------------------------------

    actual fun stashNew(content: ByteArray): Long {
        if (content.isEmpty()) return saucer_stash_new_empty().handle()
        return content.usePinned { pinned ->
            saucer_stash_new_from(pinned.addressOf(0).reinterpret(), content.size.toULong()).handle()
        }
    }

    actual fun stashNewFromString(value: String): Long = memScoped {
        saucer_stash_new_from_str(value.cstr.ptr).handle()
    }

    actual fun stashNewEmpty(): Long = saucer_stash_new_empty().handle()

    actual fun stashData(handle: Long): ByteArray {
        val size = saucer_stash_size(handle.cp()).toInt()
        if (size <= 0) return ByteArray(0)
        val data = saucer_stash_data(handle.cp()) ?: return ByteArray(0)
        return ByteArray(size) { index -> data[index].toByte() }
    }

    actual fun stashSize(handle: Long): Long = saucer_stash_size(handle.cp()).toLong()

    actual fun stashCopy(handle: Long): Long = saucer_stash_copy(handle.cp()).handle()

    actual fun stashFree(handle: Long) = saucer_stash_free(handle.cp())

    // -----------------------------------------------------------------------
    // Icon
    // -----------------------------------------------------------------------

    actual fun iconEmpty(handle: Long): Boolean = saucer_icon_empty(handle.cp())

    actual fun iconData(handle: Long): Long = saucer_icon_data(handle.cp()).handle()

    actual fun iconSave(handle: Long, path: String) {
        memScoped { saucer_icon_save(handle.cp(), path.cstr.ptr) }
    }

    actual fun iconCopy(handle: Long): Long = saucer_icon_copy(handle.cp()).handle()

    actual fun iconFree(handle: Long) = saucer_icon_free(handle.cp())

    actual fun iconNewFromFile(path: String): Long = memScoped {
        val error = alloc<IntVar>()
        val icon = saucer_icon_new_from_file(path.cstr.ptr, error.ptr)
        if (icon == null) throw cn.enaium.saucer.SaucerException(error.value)
        icon.handle()
    }

    actual fun iconNewFromStash(stash: Long): Long = memScoped {
        val error = alloc<IntVar>()
        val icon = saucer_icon_new_from_stash(stash.cp(), error.ptr)
        if (icon == null) throw cn.enaium.saucer.SaucerException(error.value)
        icon.handle()
    }

    // -----------------------------------------------------------------------
    // Scheme
    // -----------------------------------------------------------------------

    actual fun schemeResponseNew(content: ByteArray, mime: String): Long = memScoped {
        val stash = if (content.isEmpty()) {
            saucer_stash_new_empty()
        } else {
            content.usePinned { pinned ->
                saucer_stash_new_from(pinned.addressOf(0).reinterpret(), content.size.toULong())
            }
        }
        val response = saucer_scheme_response_new(stash, mime.cstr.ptr)
        saucer_stash_free(stash)
        response.handle()
    }

    actual fun schemeResponseAppendHeader(handle: Long, name: String, value: String) {
        memScoped { saucer_scheme_response_append_header(handle.cp(), name.cstr.ptr, value.cstr.ptr) }
    }

    actual fun schemeResponseSetStatus(handle: Long, status: Int) =
        saucer_scheme_response_set_status(handle.cp(), status)

    actual fun schemeResponseFree(handle: Long) = saucer_scheme_response_free(handle.cp())

    actual fun schemeRequestUrl(handle: Long): Long = saucer_scheme_request_url(handle.cp()).handle()

    actual fun schemeRequestMethod(handle: Long): String =
        readString { buffer, size -> saucer_scheme_request_method(handle.cp(), buffer, size) }

    actual fun schemeRequestContent(handle: Long): Long = saucer_scheme_request_content(handle.cp()).handle()

    actual fun schemeRequestHeaders(handle: Long): ByteArray =
        readBytes { buffer, size -> saucer_scheme_request_headers(handle.cp(), buffer, size) }

    actual fun schemeRequestCopy(handle: Long): Long = saucer_scheme_request_copy(handle.cp()).handle()

    actual fun schemeRequestFree(handle: Long) = saucer_scheme_request_free(handle.cp())

    actual fun schemeExecutorReject(handle: Long, error: SchemeError) =
        saucer_scheme_executor_reject(handle.cp(), error.code.toShort())

    actual fun schemeExecutorAccept(handle: Long, response: Long) =
        saucer_scheme_executor_accept(handle.cp(), response.cp())

    actual fun schemeExecutorCopy(handle: Long): Long = saucer_scheme_executor_copy(handle.cp()).handle()

    actual fun schemeExecutorFree(handle: Long) = saucer_scheme_executor_free(handle.cp())

    // -----------------------------------------------------------------------
    // Permission
    // -----------------------------------------------------------------------

    actual fun permissionRequestUrl(handle: Long): Long = saucer_permission_request_url(handle.cp()).handle()

    actual fun permissionRequestType(handle: Long): Int =
        saucer_permission_request_type(handle.cp()).toInt()

    actual fun permissionRequestAccept(handle: Long, value: Boolean) =
        saucer_permission_request_accept(handle.cp(), value)

    actual fun permissionRequestCopy(handle: Long): Long =
        saucer_permission_request_copy(handle.cp()).handle()

    actual fun permissionRequestFree(handle: Long) = saucer_permission_request_free(handle.cp())

    // -----------------------------------------------------------------------
    // Desktop module
    // -----------------------------------------------------------------------

    actual fun desktopNew(application: Long): Long = saucer_desktop_new(application.cp()).handle()

    actual fun desktopFree(handle: Long) = saucer_desktop_free(handle.cp())

    actual fun desktopMousePosition(handle: Long): Position = memScoped {
        val x = alloc<IntVar>()
        val y = alloc<IntVar>()
        saucer_desktop_mouse_position(handle.cp(), x.ptr, y.ptr)
        Position(x.value, y.value)
    }

    private fun pick(
        handle: Long,
        options: PickerOptions,
        picker: (CPointer<saucer_desktop>?, CPointer<saucer_picker_options>?, CPointer<ByteVar>?, CPointer<ULongVar>?, CPointer<IntVar>?) -> Unit,
    ): ByteArray = memScoped {
        val pickerOptions = saucer_picker_options_new()
        options.initial?.let { saucer_picker_options_set_initial(pickerOptions, it.cstr.ptr) }

        if (options.filters.isNotEmpty()) {
            val data = options.filters.joinToString(separator = "") { "$it\u0000" }.encodeToByteArray()
            data.usePinned { pinned ->
                saucer_picker_options_set_filters(
                    pickerOptions,
                    pinned.addressOf(0).reinterpret(),
                    data.size.toULong(),
                )
            }
        }

        val desktop = handle.cp<saucer_desktop>()
        val error = alloc<IntVar>()
        val size = alloc<ULongVar>()
        picker(desktop, pickerOptions, null, size.ptr, error.ptr)

        val result = if (error.value != 0 || size.value == 0UL) {
            ByteArray(0)
        } else {
            val bytes = ByteArray(size.value.toInt())
            bytes.usePinned { pinned -> picker(desktop, pickerOptions, pinned.addressOf(0), size.ptr, error.ptr) }
            bytes
        }
        saucer_picker_options_free(pickerOptions)
        result
    }

    actual fun desktopPickFile(handle: Long, options: PickerOptions): String? =
        pick(handle, options, ::saucer_picker_pick_file).takeIf { it.isNotEmpty() }?.decodeToString()

    actual fun desktopPickFolder(handle: Long, options: PickerOptions): String? =
        pick(handle, options, ::saucer_picker_pick_folder).takeIf { it.isNotEmpty() }?.decodeToString()

    actual fun desktopPickFiles(handle: Long, options: PickerOptions): List<String> {
        val data = pick(handle, options, ::saucer_picker_pick_files)
        if (data.isEmpty()) return emptyList()
        return data.decodeToString().split('\u0000').filter { it.isNotEmpty() }
    }

    actual fun desktopSave(handle: Long, options: PickerOptions): String? =
        pick(handle, options, ::saucer_picker_save).takeIf { it.isNotEmpty() }?.decodeToString()

    actual fun desktopOpen(handle: Long, target: String) {
        memScoped { saucer_desktop_open(handle.cp(), target.cstr.ptr) }
    }

    // -----------------------------------------------------------------------
    // Pdf module
    // -----------------------------------------------------------------------

    actual fun pdfNew(webview: Long): Long = saucer_pdf_new(webview.cp()).handle()

    actual fun pdfFree(handle: Long) = saucer_pdf_free(handle.cp())

    actual fun pdfSave(handle: Long, file: String, width: Double, height: Double, landscape: Boolean) {
        memScoped {
            val settings = saucer_pdf_settings_new(file.cstr.ptr)
            saucer_pdf_settings_set_size(settings, width, height)
            saucer_pdf_settings_set_orientation(
                settings,
                (if (landscape) SAUCER_PDF_LAYOUT_LANDSCAPE else SAUCER_PDF_LAYOUT_PORTRAIT).toUByte(),
            )
            saucer_pdf_save(handle.cp(), settings)
            saucer_pdf_settings_free(settings)
        }
    }

    // -----------------------------------------------------------------------
    // Loop module
    // -----------------------------------------------------------------------

    actual fun loopNew(application: Long): Long = saucer_loop_new(application.cp()).handle()

    actual fun loopFree(handle: Long) = saucer_loop_free(handle.cp())

    actual fun loopRun(handle: Long) = saucer_loop_run(handle.cp())

    actual fun loopIteration(handle: Long) = saucer_loop_iteration(handle.cp())

    actual fun loopQuit(handle: Long) = saucer_loop_quit(handle.cp())
}
