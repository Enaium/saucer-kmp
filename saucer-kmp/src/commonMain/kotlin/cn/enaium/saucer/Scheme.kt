package cn.enaium.saucer

import cn.enaium.saucer.internal.Native

/** Handler invoked for requests to a custom URL scheme. */
fun interface SchemeHandler {
    fun handle(request: SchemeRequest, executor: SchemeExecutor)
}

/**
 * An incoming custom-scheme request.
 *
 * The request is only valid for the duration of the [SchemeHandler] call.
 * Use [copy] to keep it around.
 */
class SchemeRequest internal constructor(
    internal val handle: Long,
    private val owned: Boolean,
) : AutoCloseable {
    private var closed = false

    val url: Url
        get() = Url(Native.schemeRequestUrl(handle))

    val method: String
        get() = Native.schemeRequestMethod(handle)

    /** Request body. The caller owns the returned stash. */
    fun content(): Stash = Stash(Native.schemeRequestContent(handle))

    /** Headers parsed from the null-delimited C representation. */
    val headers: Map<String, String>
        get() {
            val bytes = Native.schemeRequestHeaders(handle)
            if (bytes.isEmpty()) return emptyMap()

            val result = linkedMapOf<String, String>()
            var start = 0
            fun emit(end: Int) {
                if (end <= start) return
                val entry = bytes.decodeToString(start, end)
                val separator = entry.indexOf(':')
                if (separator > 0) {
                    result[entry.substring(0, separator).trim()] = entry.substring(separator + 1).trim()
                }
            }
            for (index in bytes.indices) {
                if (bytes[index] == 0.toByte()) {
                    emit(index)
                    start = index + 1
                }
            }
            emit(bytes.size)
            return result
        }

    fun copy(): SchemeRequest = SchemeRequest(Native.schemeRequestCopy(handle), owned = true)

    override fun close() {
        if (owned && !closed) {
            closed = true
            Native.schemeRequestFree(handle)
        }
    }
}

/** A custom-scheme response. Close it after passing it to [SchemeExecutor.accept]. */
class SchemeResponse internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    fun header(name: String, value: String) = Native.schemeResponseAppendHeader(handle, name, value)

    fun status(status: Int) = Native.schemeResponseSetStatus(handle, status)

    override fun close() {
        if (!closed) {
            closed = true
            Native.schemeResponseFree(handle)
        }
    }

    companion object {
        fun create(content: ByteArray, mime: String): SchemeResponse =
            SchemeResponse(Native.schemeResponseNew(content, mime))
    }
}

/**
 * Resolves a custom-scheme request.
 *
 * The executor is only valid for the duration of the [SchemeHandler] call.
 */
class SchemeExecutor internal constructor(
    internal val handle: Long,
    private val owned: Boolean,
) : AutoCloseable {
    private var closed = false

    fun reject(error: SchemeError) = Native.schemeExecutorReject(handle, error)

    fun accept(response: SchemeResponse) = Native.schemeExecutorAccept(handle, response.handle)

    fun copy(): SchemeExecutor = SchemeExecutor(Native.schemeExecutorCopy(handle), owned = true)

    override fun close() {
        if (owned && !closed) {
            closed = true
            Native.schemeExecutorFree(handle)
        }
    }
}
