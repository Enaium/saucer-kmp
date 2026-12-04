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
import cn.enaium.saucer.SchemeError
import cn.enaium.saucer.Screen
import cn.enaium.saucer.SchemeExecutor
import cn.enaium.saucer.SchemeRequest
import cn.enaium.saucer.ScriptTime
import cn.enaium.saucer.Size
import cn.enaium.saucer.Status
import cn.enaium.saucer.Url
import cn.enaium.saucer.WebviewOptions
import cn.enaium.saucer.modules.PickerOptions

internal actual object Native {
    private fun created(result: LongArray): Long {
        val handle = result[0]
        val error = result[1].toInt()
        if (handle == 0L || error != 0) {
            throw cn.enaium.saucer.SaucerException(error)
        }
        return handle
    }

    private fun decodeScreen(value: String): Screen {
        val parts = value.split('\u0001')
        return Screen(
            name = parts[0],
            position = Position(parts[1].toInt(), parts[2].toInt()),
            size = Size(parts[3].toInt(), parts[4].toInt()),
        )
    }

    private fun decodeColor(values: IntArray) = Color(values[0], values[1], values[2], values[3])

    private val nativeListenerIds = HashMap<Long, Long>()
    private val listenerTargets = HashMap<Long, Pair<Long, Int>>()

    private fun register(handle: Long, event: Int, callback: Any, call: (Long) -> Long): Long {
        val kid = EventRegistry.register(callback)
        nativeListenerIds[kid] = call(kid)
        listenerTargets[kid] = handle to event
        return kid
    }

    private fun nativeId(kid: Long): Long = nativeListenerIds.remove(kid) ?: kid

    private fun forgetListeners(handle: Long, event: Int) {
        val keys = listenerTargets.filterValues { it == handle to event }.keys.toList()
        keys.forEach {
            nativeListenerIds.remove(it)
            listenerTargets.remove(it)
        }
    }

    private fun forgetListeners(handle: Long) {
        val keys = listenerTargets.filterValues { it.first == handle }.keys.toList()
        keys.forEach {
            nativeListenerIds.remove(it)
            listenerTargets.remove(it)
        }
    }

    actual fun version(): String = Jni.nVersion()

    actual fun applicationNew(id: String, quitOnLastWindowClosed: Boolean): Long =
        created(Jni.nApplicationNew(id, quitOnLastWindowClosed))

    actual fun applicationFree(handle: Long) = Jni.nApplicationFree(handle)

    actual fun applicationThreadSafe(handle: Long): Boolean = Jni.nApplicationThreadSafe(handle)

    actual fun applicationScreens(handle: Long): List<Screen> =
        Jni.nApplicationScreens(handle).map(::decodeScreen)

    actual fun applicationPost(handle: Long, block: () -> Unit) {
        val id = EventRegistry.register(block)
        Jni.nApplicationPost(handle, id)
    }

    actual fun applicationQuit(handle: Long) = Jni.nApplicationQuit(handle)

    actual fun applicationRun(handle: Long, onReady: (Long) -> Unit): Int {
        val id = EventRegistry.register(onReady)
        return try {
            Jni.nApplicationRun(handle, id)
        } finally {
            EventRegistry.remove(id)
        }
    }

    actual fun applicationOnQuit(handle: Long, callback: () -> Policy): Long =
        register(handle, 0, callback) { Jni.nApplicationOnQuit(handle, it) }

    actual fun applicationOff(handle: Long, event: Int, listener: Long) {
        Jni.nApplicationOff(handle, event, nativeId(listener))
    }

    actual fun applicationOffAll(handle: Long, event: Int) {
        Jni.nApplicationOffAll(handle, event)
        forgetListeners(handle, event)
    }

    actual fun windowNew(application: Long): Long = created(Jni.nWindowNew(application))

    actual fun windowFree(handle: Long) {
        Jni.nWindowFree(handle)
        forgetListeners(handle)
        EventRegistry.clear(ListenerBook.takeAll(handle))
    }

    actual fun windowVisible(handle: Long) = Jni.nWindowVisible(handle)
    actual fun windowFocused(handle: Long) = Jni.nWindowFocused(handle)
    actual fun windowMinimized(handle: Long) = Jni.nWindowMinimized(handle)
    actual fun windowMaximized(handle: Long) = Jni.nWindowMaximized(handle)
    actual fun windowResizable(handle: Long) = Jni.nWindowResizable(handle)
    actual fun windowFullscreen(handle: Long) = Jni.nWindowFullscreen(handle)
    actual fun windowAlwaysOnTop(handle: Long) = Jni.nWindowAlwaysOnTop(handle)
    actual fun windowClickThrough(handle: Long) = Jni.nWindowClickThrough(handle)

    actual fun windowTitle(handle: Long): String = Jni.nWindowTitle(handle)
    actual fun windowBackground(handle: Long): Color = decodeColor(Jni.nWindowBackground(handle))
    actual fun windowDecorations(handle: Long): Decoration = Decoration.of(Jni.nWindowDecorations(handle))

    actual fun windowSize(handle: Long): Size = Jni.nWindowSize(handle).let { Size(it[0], it[1]) }
    actual fun windowMaxSize(handle: Long): Size = Jni.nWindowMaxSize(handle).let { Size(it[0], it[1]) }
    actual fun windowMinSize(handle: Long): Size = Jni.nWindowMinSize(handle).let { Size(it[0], it[1]) }
    actual fun windowPosition(handle: Long): Position = Jni.nWindowPosition(handle).let { Position(it[0], it[1]) }
    actual fun windowScreen(handle: Long): Screen? = Jni.nWindowScreen(handle)?.let(::decodeScreen)

    actual fun windowHide(handle: Long) = Jni.nWindowHide(handle)
    actual fun windowShow(handle: Long) = Jni.nWindowShow(handle)
    actual fun windowClose(handle: Long) = Jni.nWindowClose(handle)
    actual fun windowFocus(handle: Long) = Jni.nWindowFocus(handle)
    actual fun windowStartDrag(handle: Long) = Jni.nWindowStartDrag(handle)
    actual fun windowStartResize(handle: Long, edge: Int) = Jni.nWindowStartResize(handle, edge)

    actual fun windowSetMinimized(handle: Long, value: Boolean) = Jni.nWindowSetMinimized(handle, value)
    actual fun windowSetMaximized(handle: Long, value: Boolean) = Jni.nWindowSetMaximized(handle, value)
    actual fun windowSetResizable(handle: Long, value: Boolean) = Jni.nWindowSetResizable(handle, value)
    actual fun windowSetFullscreen(handle: Long, value: Boolean) = Jni.nWindowSetFullscreen(handle, value)
    actual fun windowSetAlwaysOnTop(handle: Long, value: Boolean) = Jni.nWindowSetAlwaysOnTop(handle, value)
    actual fun windowSetClickThrough(handle: Long, value: Boolean) = Jni.nWindowSetClickThrough(handle, value)
    actual fun windowSetIcon(handle: Long, icon: Long) = Jni.nWindowSetIcon(handle, icon)
    actual fun windowSetTitle(handle: Long, title: String) = Jni.nWindowSetTitle(handle, title)
    actual fun windowSetBackground(handle: Long, color: Color) =
        Jni.nWindowSetBackground(handle, color.red, color.green, color.blue, color.alpha)

    actual fun windowSetDecorations(handle: Long, decoration: Decoration) =
        Jni.nWindowSetDecorations(handle, decoration.value)

    actual fun windowSetSize(handle: Long, size: Size) = Jni.nWindowSetSize(handle, size.width, size.height)
    actual fun windowSetMaxSize(handle: Long, size: Size) = Jni.nWindowSetMaxSize(handle, size.width, size.height)
    actual fun windowSetMinSize(handle: Long, size: Size) = Jni.nWindowSetMinSize(handle, size.width, size.height)
    actual fun windowSetPosition(handle: Long, position: Position) =
        Jni.nWindowSetPosition(handle, position.x, position.y)

    actual fun windowOnDecorated(handle: Long, callback: (Decoration) -> Unit): Long =
        register(handle, 0, callback) { Jni.nWindowOnDecorated(handle, it) }

    actual fun windowOnMaximize(handle: Long, callback: (Boolean) -> Unit): Long =
        register(handle, 1, callback) { Jni.nWindowOnMaximize(handle, it) }

    actual fun windowOnMinimize(handle: Long, callback: (Boolean) -> Unit): Long =
        register(handle, 2, callback) { Jni.nWindowOnMinimize(handle, it) }

    actual fun windowOnClosed(handle: Long, callback: () -> Unit): Long =
        register(handle, 3, callback) { Jni.nWindowOnClosed(handle, it) }

    actual fun windowOnResize(handle: Long, callback: (Size) -> Unit): Long =
        register(handle, 4, callback) { Jni.nWindowOnResize(handle, it) }

    actual fun windowOnFocus(handle: Long, callback: (Boolean) -> Unit): Long =
        register(handle, 5, callback) { Jni.nWindowOnFocus(handle, it) }

    actual fun windowOnClose(handle: Long, callback: () -> Policy): Long =
        register(handle, 6, callback) { Jni.nWindowOnClose(handle, it) }

    actual fun windowOff(handle: Long, event: Int, listener: Long) =
        Jni.nWindowOff(handle, event, nativeId(listener))

    actual fun windowOffAll(handle: Long, event: Int) {
        Jni.nWindowOffAll(handle, event)
        forgetListeners(handle, event)
    }

    actual fun webviewNew(window: Long, options: WebviewOptions): Long = created(
        Jni.nWebviewNew(
            window,
            options.attributes,
            options.persistentCookies,
            options.hardwareAcceleration,
            options.storagePath,
            options.userAgent,
            options.browserFlags.toTypedArray(),
        ),
    )

    actual fun webviewFree(handle: Long) {
        Jni.nWebviewFree(handle)
        forgetListeners(handle)
        EventRegistry.clear(ListenerBook.takeAll(handle))
        schemeHandlers.keys.filter { it.first == handle }.forEach { key ->
            schemeHandlers.remove(key)?.let(EventRegistry::remove)
        }
    }

    actual fun webviewUrl(handle: Long): Long = Jni.nWebviewUrl(handle)

    actual fun webviewFavicon(handle: Long): Long? = Jni.nWebviewFavicon(handle).takeIf { it != 0L }

    actual fun webviewPageTitle(handle: Long): String = Jni.nWebviewPageTitle(handle)
    actual fun webviewDevTools(handle: Long): Boolean = Jni.nWebviewDevTools(handle)
    actual fun webviewContextMenu(handle: Long): Boolean = Jni.nWebviewContextMenu(handle)
    actual fun webviewForceDark(handle: Long): Boolean = Jni.nWebviewForceDark(handle)
    actual fun webviewBackground(handle: Long): Color = decodeColor(Jni.nWebviewBackground(handle))
    actual fun webviewBounds(handle: Long): Bounds = Jni.nWebviewBounds(handle).let {
        Bounds(it[0], it[1], it[2], it[3])
    }

    actual fun webviewSetUrl(handle: Long, url: Long) = Jni.nWebviewSetUrl(handle, url)
    actual fun webviewSetUrlString(handle: Long, url: String) = Jni.nWebviewSetUrlString(handle, url)
    actual fun webviewSetHtml(handle: Long, html: String) = Jni.nWebviewSetHtml(handle, html)
    actual fun webviewSetDevTools(handle: Long, value: Boolean) = Jni.nWebviewSetDevTools(handle, value)
    actual fun webviewSetContextMenu(handle: Long, value: Boolean) = Jni.nWebviewSetContextMenu(handle, value)
    actual fun webviewSetForceDark(handle: Long, value: Boolean) = Jni.nWebviewSetForceDark(handle, value)

    actual fun webviewSetBackground(handle: Long, color: Color) =
        Jni.nWebviewSetBackground(handle, color.red, color.green, color.blue, color.alpha)

    actual fun webviewResetBounds(handle: Long) = Jni.nWebviewResetBounds(handle)
    actual fun webviewSetBounds(handle: Long, bounds: Bounds) =
        Jni.nWebviewSetBounds(handle, bounds.x, bounds.y, bounds.width, bounds.height)

    actual fun webviewBack(handle: Long) = Jni.nWebviewBack(handle)
    actual fun webviewForward(handle: Long) = Jni.nWebviewForward(handle)
    actual fun webviewReload(handle: Long) = Jni.nWebviewReload(handle)
    actual fun webviewServe(handle: Long, path: String) = Jni.nWebviewServe(handle, path)
    actual fun webviewEmbed(handle: Long, path: String, content: ByteArray, mime: String) =
        Jni.nWebviewEmbed(handle, path, content, mime)

    actual fun webviewUnembedAll(handle: Long) = Jni.nWebviewUnembedAll(handle)
    actual fun webviewUnembed(handle: Long, path: String) = Jni.nWebviewUnembed(handle, path)
    actual fun webviewExecute(handle: Long, code: String) = Jni.nWebviewExecute(handle, code)

    actual fun webviewInject(
        handle: Long,
        code: String,
        time: ScriptTime,
        noFrames: Boolean,
        clearable: Boolean,
    ): Long = Jni.nWebviewInject(handle, code, time.value, noFrames, clearable)

    actual fun webviewUninjectAll(handle: Long) = Jni.nWebviewUninjectAll(handle)
    actual fun webviewUninject(handle: Long, id: Long) = Jni.nWebviewUninject(handle, id)

    private val schemeHandlers = mutableMapOf<Pair<Long, String>, Long>()

    actual fun webviewHandleScheme(
        handle: Long,
        name: String,
        callback: (SchemeRequest, SchemeExecutor) -> Unit,
    ) {
        schemeHandlers.remove(handle to name)?.let(EventRegistry::remove)
        val id = EventRegistry.register(callback)
        schemeHandlers[handle to name] = id
        Jni.nWebviewHandleScheme(handle, name, id)
    }

    actual fun webviewRemoveScheme(handle: Long, name: String) {
        schemeHandlers.remove(handle to name)?.let(EventRegistry::remove)
        Jni.nWebviewRemoveScheme(handle, name)
    }

    actual fun webviewRegisterScheme(name: String) = Jni.nWebviewRegisterScheme(name)

    actual fun webviewOnPermission(handle: Long, callback: (PermissionRequest) -> Status): Long =
        register(handle, 0, callback) { Jni.nWebviewOnPermission(handle, it) }

    actual fun webviewOnFullscreen(handle: Long, callback: (Boolean) -> Policy): Long =
        register(handle, 1, callback) { Jni.nWebviewOnFullscreen(handle, it) }

    actual fun webviewOnDomReady(handle: Long, callback: () -> Unit): Long =
        register(handle, 2, callback) { Jni.nWebviewOnDomReady(handle, it) }

    actual fun webviewOnNavigated(handle: Long, callback: (Url) -> Unit): Long =
        register(handle, 3, callback) { Jni.nWebviewOnNavigated(handle, it) }

    actual fun webviewOnNavigate(handle: Long, callback: (Navigation) -> Policy): Long =
        register(handle, 4, callback) { Jni.nWebviewOnNavigate(handle, it) }

    actual fun webviewOnMessage(handle: Long, callback: (String) -> Status): Long =
        register(handle, 5, callback) { Jni.nWebviewOnMessage(handle, it) }

    actual fun webviewOnRequest(handle: Long, callback: (Url) -> Unit): Long =
        register(handle, 6, callback) { Jni.nWebviewOnRequest(handle, it) }

    actual fun webviewOnFavicon(handle: Long, callback: (Icon) -> Unit): Long =
        register(handle, 7, callback) { Jni.nWebviewOnFavicon(handle, it) }

    actual fun webviewOnTitle(handle: Long, callback: (String) -> Unit): Long =
        register(handle, 8, callback) { Jni.nWebviewOnTitle(handle, it) }

    actual fun webviewOnLoad(handle: Long, callback: (LoadState) -> Unit): Long =
        register(handle, 9, callback) { Jni.nWebviewOnLoad(handle, it) }

    actual fun webviewOff(handle: Long, event: Int, listener: Long) =
        Jni.nWebviewOff(handle, event, nativeId(listener))

    actual fun webviewOffAll(handle: Long, event: Int) {
        Jni.nWebviewOffAll(handle, event)
        forgetListeners(handle, event)
    }

    actual fun urlParse(value: String): Long = created(Jni.nUrlParse(value))
    actual fun urlFrom(value: String): Long = created(Jni.nUrlFrom(value))
    actual fun urlNew(scheme: String, host: String?, port: Int?, path: String): Long =
        Jni.nUrlNew(scheme, host, port ?: -1, path)

    actual fun urlString(handle: Long): String = Jni.nUrlString(handle)
    actual fun urlPath(handle: Long): String = Jni.nUrlPath(handle)
    actual fun urlScheme(handle: Long): String = Jni.nUrlScheme(handle)
    actual fun urlHost(handle: Long): String = Jni.nUrlHost(handle)
    actual fun urlUser(handle: Long): String = Jni.nUrlUser(handle)
    actual fun urlPassword(handle: Long): String = Jni.nUrlPassword(handle)
    actual fun urlPort(handle: Long): Int = Jni.nUrlPort(handle)
    actual fun urlCopy(handle: Long): Long = Jni.nUrlCopy(handle)
    actual fun urlFree(handle: Long) = Jni.nUrlFree(handle)

    actual fun stashNew(content: ByteArray): Long = Jni.nStashNew(content)
    actual fun stashNewFromString(value: String): Long = Jni.nStashNewFromString(value)
    actual fun stashNewEmpty(): Long = Jni.nStashNewEmpty()
    actual fun stashData(handle: Long): ByteArray = Jni.nStashData(handle)
    actual fun stashSize(handle: Long): Long = Jni.nStashSize(handle)
    actual fun stashCopy(handle: Long): Long = Jni.nStashCopy(handle)
    actual fun stashFree(handle: Long) = Jni.nStashFree(handle)

    actual fun iconEmpty(handle: Long): Boolean = Jni.nIconEmpty(handle)
    actual fun iconData(handle: Long): Long = Jni.nIconData(handle)
    actual fun iconSave(handle: Long, path: String) = Jni.nIconSave(handle, path)
    actual fun iconCopy(handle: Long): Long = Jni.nIconCopy(handle)
    actual fun iconFree(handle: Long) = Jni.nIconFree(handle)
    actual fun iconNewFromFile(path: String): Long = created(Jni.nIconNewFromFile(path))
    actual fun iconNewFromStash(stash: Long): Long = created(Jni.nIconNewFromStash(stash))

    actual fun schemeResponseNew(content: ByteArray, mime: String): Long = Jni.nSchemeResponseNew(content, mime)
    actual fun schemeResponseAppendHeader(handle: Long, name: String, value: String) =
        Jni.nSchemeResponseAppendHeader(handle, name, value)

    actual fun schemeResponseSetStatus(handle: Long, status: Int) = Jni.nSchemeResponseSetStatus(handle, status)
    actual fun schemeResponseFree(handle: Long) = Jni.nSchemeResponseFree(handle)
    actual fun schemeRequestUrl(handle: Long): Long = Jni.nSchemeRequestUrl(handle)
    actual fun schemeRequestMethod(handle: Long): String = Jni.nSchemeRequestMethod(handle)
    actual fun schemeRequestContent(handle: Long): Long = Jni.nSchemeRequestContent(handle)
    actual fun schemeRequestHeaders(handle: Long): ByteArray = Jni.nSchemeRequestHeaders(handle)
    actual fun schemeRequestCopy(handle: Long): Long = Jni.nSchemeRequestCopy(handle)
    actual fun schemeRequestFree(handle: Long) = Jni.nSchemeRequestFree(handle)
    actual fun schemeExecutorReject(handle: Long, error: SchemeError) =
        Jni.nSchemeExecutorReject(handle, error.code)

    actual fun schemeExecutorAccept(handle: Long, response: Long) = Jni.nSchemeExecutorAccept(handle, response)
    actual fun schemeExecutorCopy(handle: Long): Long = Jni.nSchemeExecutorCopy(handle)
    actual fun schemeExecutorFree(handle: Long) = Jni.nSchemeExecutorFree(handle)

    actual fun permissionRequestUrl(handle: Long): Long = Jni.nPermissionRequestUrl(handle)
    actual fun permissionRequestType(handle: Long): Int = Jni.nPermissionRequestType(handle)
    actual fun permissionRequestAccept(handle: Long, value: Boolean) = Jni.nPermissionRequestAccept(handle, value)
    actual fun permissionRequestCopy(handle: Long): Long = Jni.nPermissionRequestCopy(handle)
    actual fun permissionRequestFree(handle: Long) = Jni.nPermissionRequestFree(handle)

    actual fun desktopNew(application: Long): Long = Jni.nDesktopNew(application)
    actual fun desktopFree(handle: Long) = Jni.nDesktopFree(handle)
    actual fun desktopMousePosition(handle: Long): Position =
        Jni.nDesktopMousePosition(handle).let { Position(it[0], it[1]) }

    private fun pick(
        initial: String?,
        filters: List<String>,
        call: (String?, Array<String>) -> String?,
    ): String? = call(initial, filters.toTypedArray())

    actual fun desktopPickFile(handle: Long, options: PickerOptions): String? =
        pick(options.initial, options.filters) { initial, filters -> Jni.nDesktopPickFile(handle, initial, filters) }

    actual fun desktopPickFolder(handle: Long, options: PickerOptions): String? =
        pick(options.initial, options.filters) { initial, filters -> Jni.nDesktopPickFolder(handle, initial, filters) }

    actual fun desktopPickFiles(handle: Long, options: PickerOptions): List<String> {
        val value = Jni.nDesktopPickFiles(handle, options.initial, options.filters.toTypedArray())
            ?: return emptyList()
        return value.decodeToString().split('\u0000').filter { it.isNotEmpty() }
    }

    actual fun desktopSave(handle: Long, options: PickerOptions): String? =
        pick(options.initial, options.filters) { initial, filters -> Jni.nDesktopSave(handle, initial, filters) }

    actual fun desktopOpen(handle: Long, target: String) = Jni.nDesktopOpen(handle, target)

    actual fun pdfNew(webview: Long): Long = Jni.nPdfNew(webview)
    actual fun pdfFree(handle: Long) = Jni.nPdfFree(handle)
    actual fun pdfSave(handle: Long, file: String, width: Double, height: Double, landscape: Boolean) =
        Jni.nPdfSave(handle, file, width, height, landscape)

    actual fun loopNew(application: Long): Long = Jni.nLoopNew(application)
    actual fun loopFree(handle: Long) = Jni.nLoopFree(handle)
    actual fun loopRun(handle: Long) = Jni.nLoopRun(handle)
    actual fun loopIteration(handle: Long) = Jni.nLoopIteration(handle)
    actual fun loopQuit(handle: Long) = Jni.nLoopQuit(handle)
}
