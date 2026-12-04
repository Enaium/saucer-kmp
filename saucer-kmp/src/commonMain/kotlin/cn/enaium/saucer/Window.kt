package cn.enaium.saucer

import cn.enaium.saucer.internal.EventRegistry
import cn.enaium.saucer.internal.ListenerBook
import cn.enaium.saucer.internal.Native

/** A native window. */
class Window internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    val isClosed: Boolean
        get() = closed

    val visible: Boolean
        get() = Native.windowVisible(handle)

    val focused: Boolean
        get() = Native.windowFocused(handle)

    val minimized: Boolean
        get() = Native.windowMinimized(handle)

    val maximized: Boolean
        get() = Native.windowMaximized(handle)

    val resizable: Boolean
        get() = Native.windowResizable(handle)

    val fullscreen: Boolean
        get() = Native.windowFullscreen(handle)

    val alwaysOnTop: Boolean
        get() = Native.windowAlwaysOnTop(handle)

    val clickThrough: Boolean
        get() = Native.windowClickThrough(handle)

    var title: String
        get() = Native.windowTitle(handle)
        set(value) = Native.windowSetTitle(handle, value)

    var background: Color
        get() = Native.windowBackground(handle)
        set(value) = Native.windowSetBackground(handle, value)

    var decorations: Decoration
        get() = Native.windowDecorations(handle)
        set(value) = Native.windowSetDecorations(handle, value)

    var size: Size
        get() = Native.windowSize(handle)
        set(value) = Native.windowSetSize(handle, value)

    var minSize: Size
        get() = Native.windowMinSize(handle)
        set(value) = Native.windowSetMinSize(handle, value)

    var maxSize: Size
        get() = Native.windowMaxSize(handle)
        set(value) = Native.windowSetMaxSize(handle, value)

    var position: Position
        get() = Native.windowPosition(handle)
        set(value) = Native.windowSetPosition(handle, value)

    val screen: Screen?
        get() = Native.windowScreen(handle)

    fun hide() = Native.windowHide(handle)

    fun show() = Native.windowShow(handle)

    /** Sends a close request; the close listener may still block it. */
    fun requestClose() = Native.windowClose(handle)

    fun focus() = Native.windowFocus(handle)

    fun startDrag() = Native.windowStartDrag(handle)

    fun startResize(edge: WindowEdge) = Native.windowStartResize(handle, edge.value)

    fun startResize(edges: Set<WindowEdge>) =
        Native.windowStartResize(handle, edges.fold(0) { acc, edge -> acc or edge.value })

    fun setMinimized(value: Boolean) = Native.windowSetMinimized(handle, value)

    fun setMaximized(value: Boolean) = Native.windowSetMaximized(handle, value)

    fun setResizable(value: Boolean) = Native.windowSetResizable(handle, value)

    fun setFullscreen(value: Boolean) = Native.windowSetFullscreen(handle, value)

    fun setAlwaysOnTop(value: Boolean) = Native.windowSetAlwaysOnTop(handle, value)

    fun setClickThrough(value: Boolean) = Native.windowSetClickThrough(handle, value)

    fun setIcon(icon: Icon) = Native.windowSetIcon(handle, icon.handle)

    fun onDecorated(callback: (Decoration) -> Unit): Long = register(WindowEvent.DECORATED) {
        Native.windowOnDecorated(handle, callback)
    }

    fun onMaximize(callback: (Boolean) -> Unit): Long = register(WindowEvent.MAXIMIZE) {
        Native.windowOnMaximize(handle, callback)
    }

    fun onMinimize(callback: (Boolean) -> Unit): Long = register(WindowEvent.MINIMIZE) {
        Native.windowOnMinimize(handle, callback)
    }

    fun onClosed(callback: () -> Unit): Long = register(WindowEvent.CLOSED) {
        Native.windowOnClosed(handle, callback)
    }

    fun onResize(callback: (Size) -> Unit): Long = register(WindowEvent.RESIZE) {
        Native.windowOnResize(handle, callback)
    }

    fun onFocus(callback: (Boolean) -> Unit): Long = register(WindowEvent.FOCUS) {
        Native.windowOnFocus(handle, callback)
    }

    fun onClose(callback: () -> Policy): Long = register(WindowEvent.CLOSE) {
        Native.windowOnClose(handle, callback)
    }

    fun off(event: WindowEvent, listener: Long) {
        Native.windowOff(handle, event.id, listener)
        ListenerBook.remove(handle, event.id, listener)
        EventRegistry.remove(listener)
    }

    fun offAll(event: WindowEvent) {
        Native.windowOffAll(handle, event.id)
        EventRegistry.clear(ListenerBook.take(handle, event.id))
    }

    private inline fun register(event: WindowEvent, block: () -> Long): Long {
        check(!closed) { "Window is closed" }
        val id = block()
        ListenerBook.add(handle, event.id, id)
        return id
    }

    /**
     * Frees the native window. Call [requestClose] or [Application.quit] to
     * end the event loop instead.
     */
    override fun close() {
        if (!closed) {
            closed = true
            Native.windowFree(handle)
            EventRegistry.clear(ListenerBook.takeAll(handle))
        }
    }

    companion object {
        fun create(application: Application): Window = Window(Native.windowNew(application.handle))
    }
}
