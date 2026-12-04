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
import cn.enaium.saucer.WindowEdge
import cn.enaium.saucer.modules.PickerOptions

/**
 * Thin platform bridge over the saucer C API.
 *
 * Handles are raw pointers (`Long`); every method maps to exactly one C
 * function. Ownership of returned handles is documented on the public
 * wrapper classes.
 */
internal expect object Native {
    fun version(): String

    // -----------------------------------------------------------------------
    // Application
    // -----------------------------------------------------------------------

    fun applicationNew(id: String, quitOnLastWindowClosed: Boolean): Long
    fun applicationFree(handle: Long)
    fun applicationThreadSafe(handle: Long): Boolean
    fun applicationScreens(handle: Long): List<Screen>
    fun applicationPost(handle: Long, block: () -> Unit)
    fun applicationQuit(handle: Long)
    fun applicationRun(handle: Long, onReady: (Long) -> Unit): Int
    fun applicationOnQuit(handle: Long, callback: () -> Policy): Long
    fun applicationOff(handle: Long, event: Int, listener: Long)
    fun applicationOffAll(handle: Long, event: Int)

    // -----------------------------------------------------------------------
    // Window
    // -----------------------------------------------------------------------

    fun windowNew(application: Long): Long
    fun windowFree(handle: Long)

    fun windowVisible(handle: Long): Boolean
    fun windowFocused(handle: Long): Boolean
    fun windowMinimized(handle: Long): Boolean
    fun windowMaximized(handle: Long): Boolean
    fun windowResizable(handle: Long): Boolean
    fun windowFullscreen(handle: Long): Boolean
    fun windowAlwaysOnTop(handle: Long): Boolean
    fun windowClickThrough(handle: Long): Boolean

    fun windowTitle(handle: Long): String
    fun windowBackground(handle: Long): Color
    fun windowDecorations(handle: Long): Decoration
    fun windowSize(handle: Long): Size
    fun windowMaxSize(handle: Long): Size
    fun windowMinSize(handle: Long): Size
    fun windowPosition(handle: Long): Position
    fun windowScreen(handle: Long): Screen?

    fun windowHide(handle: Long)
    fun windowShow(handle: Long)
    fun windowClose(handle: Long)
    fun windowFocus(handle: Long)
    fun windowStartDrag(handle: Long)
    fun windowStartResize(handle: Long, edge: Int)

    fun windowSetMinimized(handle: Long, value: Boolean)
    fun windowSetMaximized(handle: Long, value: Boolean)
    fun windowSetResizable(handle: Long, value: Boolean)
    fun windowSetFullscreen(handle: Long, value: Boolean)
    fun windowSetAlwaysOnTop(handle: Long, value: Boolean)
    fun windowSetClickThrough(handle: Long, value: Boolean)
    fun windowSetIcon(handle: Long, icon: Long)
    fun windowSetTitle(handle: Long, title: String)
    fun windowSetBackground(handle: Long, color: Color)
    fun windowSetDecorations(handle: Long, decoration: Decoration)
    fun windowSetSize(handle: Long, size: Size)
    fun windowSetMaxSize(handle: Long, size: Size)
    fun windowSetMinSize(handle: Long, size: Size)
    fun windowSetPosition(handle: Long, position: Position)

    fun windowOnDecorated(handle: Long, callback: (Decoration) -> Unit): Long
    fun windowOnMaximize(handle: Long, callback: (Boolean) -> Unit): Long
    fun windowOnMinimize(handle: Long, callback: (Boolean) -> Unit): Long
    fun windowOnClosed(handle: Long, callback: () -> Unit): Long
    fun windowOnResize(handle: Long, callback: (Size) -> Unit): Long
    fun windowOnFocus(handle: Long, callback: (Boolean) -> Unit): Long
    fun windowOnClose(handle: Long, callback: () -> Policy): Long
    fun windowOff(handle: Long, event: Int, listener: Long)
    fun windowOffAll(handle: Long, event: Int)

    // -----------------------------------------------------------------------
    // Webview
    // -----------------------------------------------------------------------

    fun webviewNew(window: Long, options: WebviewOptions): Long
    fun webviewFree(handle: Long)

    fun webviewUrl(handle: Long): Long
    fun webviewFavicon(handle: Long): Long?
    fun webviewPageTitle(handle: Long): String
    fun webviewDevTools(handle: Long): Boolean
    fun webviewContextMenu(handle: Long): Boolean
    fun webviewForceDark(handle: Long): Boolean
    fun webviewBackground(handle: Long): Color
    fun webviewBounds(handle: Long): Bounds

    fun webviewSetUrl(handle: Long, url: Long)
    fun webviewSetUrlString(handle: Long, url: String)
    fun webviewSetHtml(handle: Long, html: String)
    fun webviewSetDevTools(handle: Long, value: Boolean)
    fun webviewSetContextMenu(handle: Long, value: Boolean)
    fun webviewSetForceDark(handle: Long, value: Boolean)
    fun webviewSetBackground(handle: Long, color: Color)
    fun webviewResetBounds(handle: Long)
    fun webviewSetBounds(handle: Long, bounds: Bounds)

    fun webviewBack(handle: Long)
    fun webviewForward(handle: Long)
    fun webviewReload(handle: Long)

    fun webviewServe(handle: Long, path: String)
    fun webviewEmbed(handle: Long, path: String, content: ByteArray, mime: String)
    fun webviewUnembedAll(handle: Long)
    fun webviewUnembed(handle: Long, path: String)

    fun webviewExecute(handle: Long, code: String)
    fun webviewInject(handle: Long, code: String, time: ScriptTime, noFrames: Boolean, clearable: Boolean): Long
    fun webviewUninjectAll(handle: Long)
    fun webviewUninject(handle: Long, id: Long)

    fun webviewHandleScheme(handle: Long, name: String, callback: (SchemeRequest, SchemeExecutor) -> Unit)
    fun webviewRemoveScheme(handle: Long, name: String)
    fun webviewRegisterScheme(name: String)

    fun webviewOnPermission(handle: Long, callback: (PermissionRequest) -> Status): Long
    fun webviewOnFullscreen(handle: Long, callback: (Boolean) -> Policy): Long
    fun webviewOnDomReady(handle: Long, callback: () -> Unit): Long
    fun webviewOnNavigated(handle: Long, callback: (Url) -> Unit): Long
    fun webviewOnNavigate(handle: Long, callback: (Navigation) -> Policy): Long
    fun webviewOnMessage(handle: Long, callback: (String) -> Status): Long
    fun webviewOnRequest(handle: Long, callback: (Url) -> Unit): Long
    fun webviewOnFavicon(handle: Long, callback: (Icon) -> Unit): Long
    fun webviewOnTitle(handle: Long, callback: (String) -> Unit): Long
    fun webviewOnLoad(handle: Long, callback: (LoadState) -> Unit): Long
    fun webviewOff(handle: Long, event: Int, listener: Long)
    fun webviewOffAll(handle: Long, event: Int)

    // -----------------------------------------------------------------------
    // Url
    // -----------------------------------------------------------------------

    fun urlParse(value: String): Long
    fun urlFrom(value: String): Long
    fun urlNew(scheme: String, host: String?, port: Int?, path: String): Long
    fun urlString(handle: Long): String
    fun urlPath(handle: Long): String
    fun urlScheme(handle: Long): String
    fun urlHost(handle: Long): String
    fun urlUser(handle: Long): String
    fun urlPassword(handle: Long): String
    fun urlPort(handle: Long): Int
    fun urlCopy(handle: Long): Long
    fun urlFree(handle: Long)

    // -----------------------------------------------------------------------
    // Stash
    // -----------------------------------------------------------------------

    fun stashNew(content: ByteArray): Long
    fun stashNewFromString(value: String): Long
    fun stashNewEmpty(): Long
    fun stashData(handle: Long): ByteArray
    fun stashSize(handle: Long): Long
    fun stashCopy(handle: Long): Long
    fun stashFree(handle: Long)

    // -----------------------------------------------------------------------
    // Icon
    // -----------------------------------------------------------------------

    fun iconEmpty(handle: Long): Boolean
    fun iconData(handle: Long): Long
    fun iconSave(handle: Long, path: String)
    fun iconCopy(handle: Long): Long
    fun iconFree(handle: Long)
    fun iconNewFromFile(path: String): Long
    fun iconNewFromStash(stash: Long): Long

    // -----------------------------------------------------------------------
    // Scheme
    // -----------------------------------------------------------------------

    fun schemeResponseNew(content: ByteArray, mime: String): Long
    fun schemeResponseAppendHeader(handle: Long, name: String, value: String)
    fun schemeResponseSetStatus(handle: Long, status: Int)
    fun schemeResponseFree(handle: Long)

    fun schemeRequestUrl(handle: Long): Long
    fun schemeRequestMethod(handle: Long): String
    fun schemeRequestContent(handle: Long): Long
    fun schemeRequestHeaders(handle: Long): ByteArray
    fun schemeRequestCopy(handle: Long): Long
    fun schemeRequestFree(handle: Long)

    fun schemeExecutorReject(handle: Long, error: SchemeError)
    fun schemeExecutorAccept(handle: Long, response: Long)
    fun schemeExecutorCopy(handle: Long): Long
    fun schemeExecutorFree(handle: Long)

    // -----------------------------------------------------------------------
    // Permission
    // -----------------------------------------------------------------------

    fun permissionRequestUrl(handle: Long): Long
    fun permissionRequestType(handle: Long): Int
    fun permissionRequestAccept(handle: Long, value: Boolean)
    fun permissionRequestCopy(handle: Long): Long
    fun permissionRequestFree(handle: Long)

    // -----------------------------------------------------------------------
    // Modules
    // -----------------------------------------------------------------------

    fun desktopNew(application: Long): Long
    fun desktopFree(handle: Long)
    fun desktopMousePosition(handle: Long): Position
    fun desktopPickFile(handle: Long, options: PickerOptions): String?
    fun desktopPickFolder(handle: Long, options: PickerOptions): String?
    fun desktopPickFiles(handle: Long, options: PickerOptions): List<String>
    fun desktopSave(handle: Long, options: PickerOptions): String?
    fun desktopOpen(handle: Long, target: String)

    fun pdfNew(webview: Long): Long
    fun pdfFree(handle: Long)
    fun pdfSave(handle: Long, file: String, width: Double, height: Double, landscape: Boolean)

    fun loopNew(application: Long): Long
    fun loopFree(handle: Long)
    fun loopRun(handle: Long)
    fun loopIteration(handle: Long)
    fun loopQuit(handle: Long)
}
