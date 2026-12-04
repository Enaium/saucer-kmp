package cn.enaium.saucer

import cn.enaium.saucer.internal.Native

/**
 * A contiguous byte buffer, backed by `saucer_stash`.
 *
 * Returned by [Icon.data] and accepted by [SchemeResponse]; always close it
 * when it is no longer needed.
 */
class Stash internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    val data: ByteArray
        get() = Native.stashData(handle)

    val size: Long
        get() = Native.stashSize(handle)

    fun copy(): Stash = Stash(Native.stashCopy(handle))

    override fun close() {
        if (!closed) {
            closed = true
            Native.stashFree(handle)
        }
    }

    companion object {
        fun empty(): Stash = Stash(Native.stashNewEmpty())
        fun from(data: ByteArray): Stash = Stash(Native.stashNew(data))
        fun fromString(value: String): Stash = Stash(Native.stashNewFromString(value))
    }
}
