package cn.enaium.saucer

import cn.enaium.saucer.internal.Native

/**
 * A pending permission request.
 *
 * The request is only valid while the permission callback runs. Use
 * [copy] to retain it, or [accept] synchronously.
 */
class PermissionRequest internal constructor(
    internal val handle: Long,
    private val owned: Boolean,
) : AutoCloseable {
    private var closed = false

    /** A copy of the requesting URL. The caller owns it. */
    val url: Url
        get() = Url(Native.permissionRequestUrl(handle))

    val types: Set<PermissionType>
        get() = PermissionType.of(Native.permissionRequestType(handle))

    fun accept(allow: Boolean) = Native.permissionRequestAccept(handle, allow)

    fun copy(): PermissionRequest = PermissionRequest(Native.permissionRequestCopy(handle), owned = true)

    override fun close() {
        if (owned && !closed) {
            closed = true
            Native.permissionRequestFree(handle)
        }
    }
}
