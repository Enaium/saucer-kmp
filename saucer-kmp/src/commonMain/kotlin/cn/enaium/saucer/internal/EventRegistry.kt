package cn.enaium.saucer.internal

/**
 * Stores Kotlin callbacks passed to the native layer. The C API carries the
 * returned id as its `void *userdata`, so the platform callback trampolines
 * only have to look the lambda up here.
 *
 * Listener registration/removal happens on the thread owning the object
 * (normally the UI thread before `Application.run`); callbacks are invoked
 * from the UI thread.
 */
internal object EventRegistry {
    private var nextId = 1L
    private val callbacks = HashMap<Long, Any>()

    fun register(callback: Any): Long {
        val id = nextId++
        callbacks[id] = callback
        return id
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(id: Long): T? = callbacks[id] as? T

    fun remove(id: Long): Any? = callbacks.remove(id)

    fun clear(ids: Iterable<Long>) {
        ids.forEach { callbacks.remove(it) }
    }
}

/**
 * Tracks the listener ids created for a (native object, event) pair so that
 * `offAll` can release both the C callbacks and their Kotlin counterparts.
 */
internal object ListenerBook {
    private val listeners = HashMap<Long, MutableMap<Int, MutableList<Long>>>()

    fun add(target: Long, event: Int, listener: Long) {
        listeners.getOrPut(target) { HashMap() }.getOrPut(event) { mutableListOf() }.add(listener)
    }

    fun remove(target: Long, event: Int, listener: Long) {
        listeners[target]?.get(event)?.remove(listener)
    }

    fun take(target: Long, event: Int): List<Long> {
        val ids = listeners[target]?.remove(event)?.toList().orEmpty()
        if (listeners[target].isNullOrEmpty()) {
            listeners.remove(target)
        }
        return ids
    }

    fun takeAll(target: Long): List<Long> {
        val ids = listeners.remove(target)?.values?.flatten().orEmpty()
        return ids
    }
}
