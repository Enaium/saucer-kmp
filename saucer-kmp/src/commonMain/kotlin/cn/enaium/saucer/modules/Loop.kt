package cn.enaium.saucer.modules

import cn.enaium.saucer.Application
import cn.enaium.saucer.internal.Native

/**
 * Explicit event-loop control, the Kotlin equivalent of `saucer/loop`.
 *
 * Use [run] instead of [Application.run] when the platform needs an explicit
 * loop driver.
 */
class Loop internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    fun run() = Native.loopRun(handle)

    fun iteration() = Native.loopIteration(handle)

    fun quit() = Native.loopQuit(handle)

    override fun close() {
        if (!closed) {
            closed = true
            Native.loopFree(handle)
        }
    }

    companion object {
        fun create(application: Application): Loop = Loop(Native.loopNew(application.handle))
    }
}
