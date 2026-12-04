package cn.enaium.saucer

import cn.enaium.saucer.internal.Native

/** An application/window icon. */
class Icon internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    val isEmpty: Boolean
        get() = Native.iconEmpty(handle)

    /** Returns a copy of the raw image data. */
    fun data(): Stash = Stash(Native.iconData(handle))

    fun save(path: String) = Native.iconSave(handle, path)

    fun copy(): Icon = Icon(Native.iconCopy(handle))

    override fun close() {
        if (!closed) {
            closed = true
            Native.iconFree(handle)
        }
    }

    companion object {
        fun fromFile(path: String): Icon = Icon(Native.iconNewFromFile(path))

        fun fromBytes(data: ByteArray): Icon {
            val stash = Stash.from(data)
            return try {
                Icon(Native.iconNewFromStash(stash.handle))
            } finally {
                stash.close()
            }
        }
    }
}
