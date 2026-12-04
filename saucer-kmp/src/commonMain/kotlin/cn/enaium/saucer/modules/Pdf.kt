package cn.enaium.saucer.modules

import cn.enaium.saucer.Webview
import cn.enaium.saucer.internal.Native

/** PDF export module. */
class Pdf internal constructor(internal val handle: Long) : AutoCloseable {
    private var closed = false

    /**
     * Saves the current page as a PDF.
     *
     * Page measurements are in inches, matching saucer's backends.
     */
    fun save(
        file: String,
        widthInches: Double = 8.27,
        heightInches: Double = 11.69,
        landscape: Boolean = false,
    ) = Native.pdfSave(handle, file, widthInches, heightInches, landscape)

    override fun close() {
        if (!closed) {
            closed = true
            Native.pdfFree(handle)
        }
    }

    companion object {
        fun create(webview: Webview): Pdf = Pdf(Native.pdfNew(webview.handle))
    }
}
