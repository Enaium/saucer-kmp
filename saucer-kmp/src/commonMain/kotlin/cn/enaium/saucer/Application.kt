package cn.enaium.saucer

import cn.enaium.saucer.internal.Native

/** Options for creating an [Application]. */
data class ApplicationOptions(
    /** Unique application id used by the platform (e.g. the GTK application id). */
    val id: String,
    /** Quit the event loop when the last window is closed. */
    val quitOnLastWindowClosed: Boolean = true,
)

/**
 * The saucer application / event loop.
 *
 * Create it on the main thread, register windows inside [run], and close it
 * after [run] returns. On macOS with the JVM target the process must be
 * started with `-XstartOnFirstThread`.
 */
class Application internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    val isClosed: Boolean
        get() = closed

    val isThreadSafe: Boolean
        get() = Native.applicationThreadSafe(handle)

    /** Physical screens currently known to the platform. */
    val screens: List<Screen>
        get() = Native.applicationScreens(handle)

    /**
     * Runs the event loop. [onReady] is invoked on the UI thread once the
     * application is ready; create/show windows there. Returns the
     * platform-specific exit code.
     */
    fun run(onReady: (Application) -> Unit): Int {
        check(!closed) { "Application is closed" }
        return Native.applicationRun(handle) { onReady(this) }
    }

    /** Schedules [block] on the UI thread. */
    fun post(block: () -> Unit) = Native.applicationPost(handle, block)

    /** Requests the event loop to quit. */
    fun quit() = Native.applicationQuit(handle)

    /** Registers a quit listener. Returns the listener id used by [off]. */
    fun onQuit(callback: () -> Policy): Long = Native.applicationOnQuit(handle, callback)

    fun off(event: ApplicationEvent, listener: Long) {
        Native.applicationOff(handle, event.id, listener)
        cn.enaium.saucer.internal.ListenerBook.remove(handle, event.id, listener)
    }

    fun offAll(event: ApplicationEvent) {
        Native.applicationOffAll(handle, event.id)
        val ids = cn.enaium.saucer.internal.ListenerBook.take(handle, event.id)
        cn.enaium.saucer.internal.EventRegistry.clear(ids)
    }

    override fun close() {
        if (!closed) {
            closed = true
            Native.applicationFree(handle)
        }
    }

    companion object {
        fun create(id: String, quitOnLastWindowClosed: Boolean = true): Application {
            val app = Application(Native.applicationNew(id, quitOnLastWindowClosed))
            return app
        }

        fun create(options: ApplicationOptions): Application =
            create(options.id, options.quitOnLastWindowClosed)
    }
}
