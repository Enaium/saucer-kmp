package cn.enaium.saucer

/** A point in screen or window coordinates. */
data class Position(val x: Int, val y: Int)

/** Width and height in pixels. */
data class Size(val width: Int, val height: Int)

/** Window/webview rectangle in pixels. */
data class Bounds(val x: Int, val y: Int, val width: Int, val height: Int)

/** RGBA color, each channel in `0..255`. */
data class Color(val red: Int, val green: Int, val blue: Int, val alpha: Int = 255) {
    init {
        require(red in 0..255 && green in 0..255 && blue in 0..255 && alpha in 0..255) {
            "Color channels must be within 0..255"
        }
    }

    companion object {
        val WHITE = Color(255, 255, 255)
        val BLACK = Color(0, 0, 0)
        val TRANSPARENT = Color(0, 0, 0, 0)
    }
}

/** A physical screen as reported by the platform. */
data class Screen(val name: String, val size: Size, val position: Position)

/** Whether an operation is allowed to proceed. */
enum class Policy(val value: Int) {
    ALLOW(0),
    BLOCK(1),
    ;

    internal companion object {
        fun of(value: Int): Policy = entries.firstOrNull { it.value == value } ?: BLOCK
    }
}

/** Whether an event was handled by a listener. */
enum class Status(val value: Int) {
    HANDLED(0),
    UNHANDLED(1),
    ;

    internal companion object {
        fun of(value: Int): Status = entries.firstOrNull { it.value == value } ?: UNHANDLED
    }
}

/** Window decorations. */
enum class Decoration(val value: Int) {
    NONE(0),
    PARTIAL(1),
    FULL(2),
    ;

    internal companion object {
        fun of(value: Int): Decoration = entries.firstOrNull { it.value == value } ?: FULL
    }
}

/** Resize edges, combinable with [WindowEdge.of]. */
enum class WindowEdge(val value: Int) {
    TOP(1 shl 0),
    BOTTOM(1 shl 1),
    LEFT(1 shl 2),
    RIGHT(1 shl 3),
    BOTTOM_LEFT((1 shl 1) or (1 shl 2)),
    BOTTOM_RIGHT((1 shl 1) or (1 shl 3)),
    TOP_LEFT((1 shl 0) or (1 shl 2)),
    TOP_RIGHT((1 shl 0) or (1 shl 3)),
    ;

    companion object {
        fun of(value: Int): Set<WindowEdge> =
            entries.filterTo(linkedSetOf()) { it.value and value != 0 }
    }
}

/** Webview load state. */
enum class LoadState(val value: Int) {
    STARTED(0),
    FINISHED(1),
    ;

    internal companion object {
        fun of(value: Int): LoadState = entries.firstOrNull { it.value == value } ?: FINISHED
    }
}

/** When an injected script runs. */
enum class ScriptTime(val value: Int) {
    CREATION(0),
    READY(1),
}

/** Permission request categories. */
enum class PermissionType(val flag: Int) {
    UNKNOWN(0),
    AUDIO_MEDIA(1 shl 0),
    VIDEO_MEDIA(1 shl 1),
    DESKTOP_MEDIA(1 shl 2),
    MOUSE_LOCK(1 shl 3),
    DEVICE_INFO(1 shl 4),
    LOCATION(1 shl 5),
    CLIPBOARD(1 shl 6),
    NOTIFICATION(1 shl 7),
    ;

    companion object {
        fun of(mask: Int): Set<PermissionType> =
            entries.filterTo(linkedSetOf()) { it != UNKNOWN && it.flag and mask != 0 }
    }
}

/** Errors returned by saucer when a resource cannot be created. */
enum class SchemeError(val code: Int) {
    NOT_FOUND(404),
    INVALID(400),
    DENIED(401),
    FAILED(-1),
}

/** Thrown when a native saucer object cannot be created. */
class SaucerException(val code: Int, message: String = "saucer error (code $code)") : RuntimeException(message)

// ---------------------------------------------------------------------------
// Event identifiers (kept in sync with the C enums in saucer/*.h)
// ---------------------------------------------------------------------------

enum class ApplicationEvent(internal val id: Int) {
    QUIT(0),
}

enum class WindowEvent(internal val id: Int) {
    DECORATED(0),
    MAXIMIZE(1),
    MINIMIZE(2),
    CLOSED(3),
    RESIZE(4),
    FOCUS(5),
    CLOSE(6),
}

enum class WebviewEvent(internal val id: Int) {
    PERMISSION(0),
    FULLSCREEN(1),
    DOM_READY(2),
    NAVIGATED(3),
    NAVIGATE(4),
    MESSAGE(5),
    REQUEST(6),
    FAVICON(7),
    TITLE(8),
    LOAD(9),
}
