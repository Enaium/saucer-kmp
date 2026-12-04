package cn.enaium.saucer.internal

import cn.enaium.saucer.Decoration
import cn.enaium.saucer.Icon
import cn.enaium.saucer.LoadState
import cn.enaium.saucer.Navigation
import cn.enaium.saucer.PermissionRequest
import cn.enaium.saucer.Policy
import cn.enaium.saucer.SchemeExecutor
import cn.enaium.saucer.SchemeRequest
import cn.enaium.saucer.Size
import cn.enaium.saucer.Status
import cn.enaium.saucer.Url

/**
 * Entry points called by `jni_bridge.cpp` when the C library fires a
 * callback. The `id` is the value returned by [EventRegistry.register].
 *
 * This object is public so the JNI bridge can resolve it with `FindClass`;
 * it is not part of the supported API.
 */
object JvmCallbacks {
    @JvmStatic
    fun applicationRun(id: Long, application: Long) {
        EventRegistry.get<(Long) -> Unit>(id)?.invoke(application)
    }

    @JvmStatic
    fun applicationPost(id: Long) {
        val callback = EventRegistry.remove(id) as? (() -> Unit) ?: return
        callback()
    }

    @JvmStatic
    fun applicationQuit(id: Long): Int {
        val callback = EventRegistry.get<() -> Policy>(id) ?: return Policy.BLOCK.value
        return callback().value
    }

    @JvmStatic
    fun windowDecorated(id: Long, decoration: Int) {
        EventRegistry.get<(Decoration) -> Unit>(id)?.invoke(Decoration.of(decoration))
    }

    @JvmStatic
    fun windowMaximize(id: Long, value: Boolean) {
        EventRegistry.get<(Boolean) -> Unit>(id)?.invoke(value)
    }

    @JvmStatic
    fun windowMinimize(id: Long, value: Boolean) {
        EventRegistry.get<(Boolean) -> Unit>(id)?.invoke(value)
    }

    @JvmStatic
    fun windowClosed(id: Long) {
        EventRegistry.get<() -> Unit>(id)?.invoke()
    }

    @JvmStatic
    fun windowResize(id: Long, width: Int, height: Int) {
        EventRegistry.get<(Size) -> Unit>(id)?.invoke(Size(width, height))
    }

    @JvmStatic
    fun windowFocus(id: Long, value: Boolean) {
        EventRegistry.get<(Boolean) -> Unit>(id)?.invoke(value)
    }

    @JvmStatic
    fun windowClose(id: Long): Int {
        val callback = EventRegistry.get<() -> Policy>(id) ?: return Policy.ALLOW.value
        return callback().value
    }

    @JvmStatic
    fun webviewPermission(id: Long, request: Long): Int {
        val callback = EventRegistry.get<(PermissionRequest) -> Status>(id) ?: return Status.UNHANDLED.value
        return callback(PermissionRequest(request, owned = false)).value
    }

    @JvmStatic
    fun webviewFullscreen(id: Long, value: Boolean): Int {
        val callback = EventRegistry.get<(Boolean) -> Policy>(id) ?: return Policy.BLOCK.value
        return callback(value).value
    }

    @JvmStatic
    fun webviewDomReady(id: Long) {
        EventRegistry.get<() -> Unit>(id)?.invoke()
    }

    @JvmStatic
    fun webviewNavigated(id: Long, url: Long) {
        EventRegistry.get<(Url) -> Unit>(id)?.invoke(Url(url))
    }

    @JvmStatic
    fun webviewNavigate(id: Long, url: Long, newWindow: Boolean, redirection: Boolean, userInitiated: Boolean): Int {
        val callback = EventRegistry.get<(Navigation) -> Policy>(id) ?: return Policy.ALLOW.value
        return callback(Navigation(Url(url), newWindow, redirection, userInitiated)).value
    }

    @JvmStatic
    fun webviewMessage(id: Long, message: String): Int {
        val callback = EventRegistry.get<(String) -> Status>(id) ?: return Status.UNHANDLED.value
        return callback(message).value
    }

    @JvmStatic
    fun webviewRequest(id: Long, url: Long) {
        EventRegistry.get<(Url) -> Unit>(id)?.invoke(Url(url))
    }

    @JvmStatic
    fun webviewFavicon(id: Long, icon: Long) {
        EventRegistry.get<(Icon) -> Unit>(id)?.invoke(Icon(icon))
    }

    @JvmStatic
    fun webviewTitle(id: Long, title: String) {
        EventRegistry.get<(String) -> Unit>(id)?.invoke(title)
    }

    @JvmStatic
    fun webviewLoad(id: Long, state: Int) {
        EventRegistry.get<(LoadState) -> Unit>(id)?.invoke(LoadState.of(state))
    }

    @JvmStatic
    fun schemeHandler(id: Long, request: Long, executor: Long) {
        val callback = EventRegistry.get<(SchemeRequest, SchemeExecutor) -> Unit>(id) ?: return
        callback(SchemeRequest(request, owned = false), SchemeExecutor(executor, owned = false))
    }
}
