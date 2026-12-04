package cn.enaium.saucer

import cn.enaium.saucer.internal.Native

/**
 * A parsed URL (`saucer_url`).
 *
 * Instances returned by event callbacks are copies owned by the caller and
 * must be closed.
 */
class Url internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    val string: String
        get() = Native.urlString(handle)

    val path: String
        get() = Native.urlPath(handle)

    val scheme: String
        get() = Native.urlScheme(handle)

    val host: String
        get() = Native.urlHost(handle)

    val user: String
        get() = Native.urlUser(handle)

    val password: String
        get() = Native.urlPassword(handle)

    /** Port, or `null` when the URL does not carry one. */
    val port: Int?
        get() = Native.urlPort(handle).takeIf { it >= 0 }

    fun copy(): Url = Url(Native.urlCopy(handle))

    override fun toString(): String = string

    override fun close() {
        if (!closed) {
            closed = true
            Native.urlFree(handle)
        }
    }

    companion object {
        /** Parses an absolute URL. */
        fun parse(value: String): Url = Url(Native.urlParse(value))

        /** Creates a file URL from a path. */
        fun fromPath(path: String): Url = Url(Native.urlFrom(path))

        /** Builds a URL from its components. */
        fun of(scheme: String, host: String? = null, port: Int? = null, path: String): Url =
            Url(Native.urlNew(scheme, host, port, path))
    }
}
