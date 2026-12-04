package cn.enaium.saucer.modules

import cn.enaium.saucer.Application
import cn.enaium.saucer.Position
import cn.enaium.saucer.internal.Native

/** Options for the native file/folder pickers. */
data class PickerOptions(
    /** Initial directory or file. */
    val initial: String? = null,
    /** File extensions/filters, e.g. `"png"`, `"jpg"`. */
    val filters: List<String> = emptyList(),
)

/**
 * Desktop integration module: native pickers, mouse position and opening
 * URIs with the default handler.
 */
class Desktop internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    val mousePosition: Position
        get() = Native.desktopMousePosition(handle)

    fun pickFile(options: PickerOptions = PickerOptions()): String? =
        Native.desktopPickFile(handle, options)

    fun pickFolder(options: PickerOptions = PickerOptions()): String? =
        Native.desktopPickFolder(handle, options)

    fun pickFiles(options: PickerOptions = PickerOptions()): List<String> =
        Native.desktopPickFiles(handle, options)

    fun save(options: PickerOptions = PickerOptions()): String? =
        Native.desktopSave(handle, options)

    fun open(target: String) = Native.desktopOpen(handle, target)

    override fun close() {
        if (!closed) {
            closed = true
            Native.desktopFree(handle)
        }
    }

    companion object {
        fun create(application: Application): Desktop = Desktop(Native.desktopNew(application.handle))
    }
}
