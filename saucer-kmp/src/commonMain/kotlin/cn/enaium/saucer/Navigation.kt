package cn.enaium.saucer

/**
 * Navigation details supplied to [Webview.onNavigate][cn.enaium.saucer.Webview.onNavigate].
 *
 * The [url] is an owned copy and must be closed by the receiver.
 */
data class Navigation(
    val url: Url,
    val newWindow: Boolean,
    val redirection: Boolean,
    val userInitiated: Boolean,
)
