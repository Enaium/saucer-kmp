package cn.enaium.saucer.internal

/**
 * JNI entry points implemented by `jni/jni_bridge.cpp`.
 *
 * Keep this list in sync with the C++ bridge and with [Native]'s JVM actual.
 */
internal object Jni {
    init {
        NativeLoader.load()
    }

    external fun nVersion(): String

    /** Installs a native macOS main menu for [webview]. Returns false on non-Apple platforms. */
    external fun nInstallMacosMenu(webview: Long): Boolean

    // Application
    external fun nApplicationNew(id: String, quitOnLastWindowClosed: Boolean): LongArray
    external fun nApplicationFree(handle: Long)
    external fun nApplicationThreadSafe(handle: Long): Boolean
    external fun nApplicationScreens(handle: Long): Array<String>
    external fun nApplicationPost(handle: Long, callback: Long)
    external fun nApplicationQuit(handle: Long)
    external fun nApplicationRun(handle: Long, callback: Long): Int
    external fun nApplicationOnQuit(handle: Long, callback: Long): Long
    external fun nApplicationOff(handle: Long, event: Int, listener: Long)
    external fun nApplicationOffAll(handle: Long, event: Int)

    // Window
    external fun nWindowNew(application: Long): LongArray
    external fun nWindowFree(handle: Long)
    external fun nWindowVisible(handle: Long): Boolean
    external fun nWindowFocused(handle: Long): Boolean
    external fun nWindowMinimized(handle: Long): Boolean
    external fun nWindowMaximized(handle: Long): Boolean
    external fun nWindowResizable(handle: Long): Boolean
    external fun nWindowFullscreen(handle: Long): Boolean
    external fun nWindowAlwaysOnTop(handle: Long): Boolean
    external fun nWindowClickThrough(handle: Long): Boolean
    external fun nWindowTitle(handle: Long): String
    external fun nWindowBackground(handle: Long): IntArray
    external fun nWindowDecorations(handle: Long): Int
    external fun nWindowSize(handle: Long): IntArray
    external fun nWindowMaxSize(handle: Long): IntArray
    external fun nWindowMinSize(handle: Long): IntArray
    external fun nWindowPosition(handle: Long): IntArray
    external fun nWindowScreen(handle: Long): String?
    external fun nWindowHide(handle: Long)
    external fun nWindowShow(handle: Long)
    external fun nWindowClose(handle: Long)
    external fun nWindowFocus(handle: Long)
    external fun nWindowStartDrag(handle: Long)
    external fun nWindowStartResize(handle: Long, edge: Int)
    external fun nWindowSetMinimized(handle: Long, value: Boolean)
    external fun nWindowSetMaximized(handle: Long, value: Boolean)
    external fun nWindowSetResizable(handle: Long, value: Boolean)
    external fun nWindowSetFullscreen(handle: Long, value: Boolean)
    external fun nWindowSetAlwaysOnTop(handle: Long, value: Boolean)
    external fun nWindowSetClickThrough(handle: Long, value: Boolean)
    external fun nWindowSetIcon(handle: Long, icon: Long)
    external fun nWindowSetTitle(handle: Long, title: String)
    external fun nWindowSetBackground(handle: Long, r: Int, g: Int, b: Int, a: Int)
    external fun nWindowSetDecorations(handle: Long, decoration: Int)
    external fun nWindowSetSize(handle: Long, w: Int, h: Int)
    external fun nWindowSetMaxSize(handle: Long, w: Int, h: Int)
    external fun nWindowSetMinSize(handle: Long, w: Int, h: Int)
    external fun nWindowSetPosition(handle: Long, x: Int, y: Int)
    external fun nWindowOnDecorated(handle: Long, callback: Long): Long
    external fun nWindowOnMaximize(handle: Long, callback: Long): Long
    external fun nWindowOnMinimize(handle: Long, callback: Long): Long
    external fun nWindowOnClosed(handle: Long, callback: Long): Long
    external fun nWindowOnResize(handle: Long, callback: Long): Long
    external fun nWindowOnFocus(handle: Long, callback: Long): Long
    external fun nWindowOnClose(handle: Long, callback: Long): Long
    external fun nWindowOff(handle: Long, event: Int, listener: Long)
    external fun nWindowOffAll(handle: Long, event: Int)

    // Webview
    external fun nWebviewNew(
        window: Long,
        attributes: Boolean,
        persistentCookies: Boolean,
        hardwareAcceleration: Boolean,
        storagePath: String?,
        userAgent: String?,
        browserFlags: Array<String>,
    ): LongArray

    external fun nWebviewFree(handle: Long)
    external fun nWebviewUrl(handle: Long): Long
    external fun nWebviewFavicon(handle: Long): Long
    external fun nWebviewPageTitle(handle: Long): String
    external fun nWebviewDevTools(handle: Long): Boolean
    external fun nWebviewContextMenu(handle: Long): Boolean
    external fun nWebviewForceDark(handle: Long): Boolean
    external fun nWebviewBackground(handle: Long): IntArray
    external fun nWebviewBounds(handle: Long): IntArray
    external fun nWebviewSetUrl(handle: Long, url: Long)
    external fun nWebviewSetUrlString(handle: Long, url: String)
    external fun nWebviewSetHtml(handle: Long, html: String)
    external fun nWebviewSetDevTools(handle: Long, value: Boolean)
    external fun nWebviewSetContextMenu(handle: Long, value: Boolean)
    external fun nWebviewSetForceDark(handle: Long, value: Boolean)
    external fun nWebviewSetBackground(handle: Long, r: Int, g: Int, b: Int, a: Int)
    external fun nWebviewResetBounds(handle: Long)
    external fun nWebviewSetBounds(handle: Long, x: Int, y: Int, w: Int, h: Int)
    external fun nWebviewBack(handle: Long)
    external fun nWebviewForward(handle: Long)
    external fun nWebviewReload(handle: Long)
    external fun nWebviewServe(handle: Long, path: String)
    external fun nWebviewEmbed(handle: Long, path: String, content: ByteArray, mime: String)
    external fun nWebviewUnembedAll(handle: Long)
    external fun nWebviewUnembed(handle: Long, path: String)
    external fun nWebviewExecute(handle: Long, code: String)
    external fun nWebviewInject(handle: Long, code: String, time: Int, noFrames: Boolean, clearable: Boolean): Long
    external fun nWebviewUninjectAll(handle: Long)
    external fun nWebviewUninject(handle: Long, id: Long)
    external fun nWebviewHandleScheme(handle: Long, name: String, callback: Long)
    external fun nWebviewRemoveScheme(handle: Long, name: String)
    external fun nWebviewRegisterScheme(name: String)
    external fun nWebviewOnPermission(handle: Long, callback: Long): Long
    external fun nWebviewOnFullscreen(handle: Long, callback: Long): Long
    external fun nWebviewOnDomReady(handle: Long, callback: Long): Long
    external fun nWebviewOnNavigated(handle: Long, callback: Long): Long
    external fun nWebviewOnNavigate(handle: Long, callback: Long): Long
    external fun nWebviewOnMessage(handle: Long, callback: Long): Long
    external fun nWebviewOnRequest(handle: Long, callback: Long): Long
    external fun nWebviewOnFavicon(handle: Long, callback: Long): Long
    external fun nWebviewOnTitle(handle: Long, callback: Long): Long
    external fun nWebviewOnLoad(handle: Long, callback: Long): Long
    external fun nWebviewOff(handle: Long, event: Int, listener: Long)
    external fun nWebviewOffAll(handle: Long, event: Int)

    // Url
    external fun nUrlParse(value: String): LongArray
    external fun nUrlFrom(value: String): LongArray
    external fun nUrlNew(scheme: String, host: String?, port: Int, path: String): Long
    external fun nUrlString(handle: Long): String
    external fun nUrlPath(handle: Long): String
    external fun nUrlScheme(handle: Long): String
    external fun nUrlHost(handle: Long): String
    external fun nUrlUser(handle: Long): String
    external fun nUrlPassword(handle: Long): String
    external fun nUrlPort(handle: Long): Int
    external fun nUrlCopy(handle: Long): Long
    external fun nUrlFree(handle: Long)

    // Stash
    external fun nStashNew(content: ByteArray): Long
    external fun nStashNewFromString(value: String): Long
    external fun nStashNewEmpty(): Long
    external fun nStashData(handle: Long): ByteArray
    external fun nStashSize(handle: Long): Long
    external fun nStashCopy(handle: Long): Long
    external fun nStashFree(handle: Long)

    // Icon
    external fun nIconEmpty(handle: Long): Boolean
    external fun nIconData(handle: Long): Long
    external fun nIconSave(handle: Long, path: String)
    external fun nIconCopy(handle: Long): Long
    external fun nIconFree(handle: Long)
    external fun nIconNewFromFile(path: String): LongArray
    external fun nIconNewFromStash(stash: Long): LongArray

    // Scheme
    external fun nSchemeResponseNew(content: ByteArray, mime: String): Long
    external fun nSchemeResponseAppendHeader(handle: Long, name: String, value: String)
    external fun nSchemeResponseSetStatus(handle: Long, status: Int)
    external fun nSchemeResponseFree(handle: Long)
    external fun nSchemeRequestUrl(handle: Long): Long
    external fun nSchemeRequestMethod(handle: Long): String
    external fun nSchemeRequestContent(handle: Long): Long
    external fun nSchemeRequestHeaders(handle: Long): ByteArray
    external fun nSchemeRequestCopy(handle: Long): Long
    external fun nSchemeRequestFree(handle: Long)
    external fun nSchemeExecutorReject(handle: Long, error: Int)
    external fun nSchemeExecutorAccept(handle: Long, response: Long)
    external fun nSchemeExecutorCopy(handle: Long): Long
    external fun nSchemeExecutorFree(handle: Long)

    // Permission
    external fun nPermissionRequestUrl(handle: Long): Long
    external fun nPermissionRequestType(handle: Long): Int
    external fun nPermissionRequestAccept(handle: Long, value: Boolean)
    external fun nPermissionRequestCopy(handle: Long): Long
    external fun nPermissionRequestFree(handle: Long)

    // Desktop module
    external fun nDesktopNew(application: Long): Long
    external fun nDesktopFree(handle: Long)
    external fun nDesktopMousePosition(handle: Long): IntArray
    external fun nDesktopPickFile(handle: Long, initial: String?, filters: Array<String>): String?
    external fun nDesktopPickFolder(handle: Long, initial: String?, filters: Array<String>): String?
    external fun nDesktopPickFiles(handle: Long, initial: String?, filters: Array<String>): ByteArray?
    external fun nDesktopSave(handle: Long, initial: String?, filters: Array<String>): String?
    external fun nDesktopOpen(handle: Long, target: String)

    // Pdf module
    external fun nPdfNew(webview: Long): Long
    external fun nPdfFree(handle: Long)
    external fun nPdfSave(handle: Long, file: String, width: Double, height: Double, landscape: Boolean)

    // Loop module
    external fun nLoopNew(application: Long): Long
    external fun nLoopFree(handle: Long)
    external fun nLoopRun(handle: Long)
    external fun nLoopIteration(handle: Long)
    external fun nLoopQuit(handle: Long)
}
