package cn.enaium.saucer

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Raised when a JavaScript evaluation throws. */
class SmartviewException(message: String) : RuntimeException(message)

/**
 * A JSON bridge on top of [Webview], modelled after saucer's `smartview`.
 *
 * It uses the IPC channel that saucer already injects into every page. Values
 * are exchanged as JSON, so no serializer plugin is required:
 *
 * ```kotlin
 * val smartview = Smartview(webview)
 * smartview.expose("add") { args ->
 *     val values = args as JsonArray
 *     JsonPrimitive(values[0].jsonPrimitive.double + values[1].jsonPrimitive.double)
 * }
 * smartview.evaluate("1 + 2") { result -> println(result.getOrNull()) }
 * ```
 */
class Smartview(val webview: Webview) : AutoCloseable {
    private val evaluations = mutableMapOf<Long, (Result<JsonElement>) -> Unit>()
    private val exposed = mutableMapOf<String, (JsonElement) -> JsonElement>()
    private var nextId = 1L
    private val messageListener: Long

    init {
        webview.inject(BOOTSTRAP, ScriptTime.CREATION, noFrames = true, clearable = false)
        messageListener = webview.onMessage { message -> dispatch(message) }
    }

    /** Exposes [handler] to JavaScript as `saucer.exposed.<name>(...)`. */
    fun expose(name: String, handler: (JsonElement) -> JsonElement) {
        exposed[name] = handler
    }

    /** String-based variant: receives the params array and returns a JSON value. */
    fun exposeJson(name: String, handler: (String) -> String) {
        expose(name) { params -> Json.parseToJsonElement(handler(params.toString())) }
    }

    /**
     * Evaluates [script] in the page and delivers its JSON-encoded result.
     * The callback runs on the UI thread.
     */
    fun evaluate(script: String, callback: (Result<JsonElement>) -> Unit) {
        val id = nextId++
        evaluations[id] = callback
        webview.execute("window.saucer.internal.evaluate($id, ${JsonPrimitive(script)})")
    }

    /** Removes an exposed function. */
    fun unexpose(name: String) {
        exposed.remove(name)
    }

    private fun dispatch(message: String): Status {
        val element = runCatching { Json.parseToJsonElement(message) }.getOrNull() as? JsonObject
            ?: return Status.UNHANDLED

        if (element["saucer:evaluate"]?.jsonPrimitive?.booleanOrNull == true) {
            val id = element["id"]?.jsonPrimitive?.longOrNull ?: return Status.HANDLED
            val callback = evaluations.remove(id) ?: return Status.HANDLED
            val exception = element["exception"]?.jsonPrimitive?.booleanOrNull == true
            val result = element["result"] ?: JsonNull
            if (exception) {
                val text = (result as? JsonPrimitive)?.content ?: result.toString()
                callback(Result.failure(SmartviewException(text)))
            } else {
                callback(Result.success(result))
            }
            return Status.HANDLED
        }

        if (element["saucer:call"]?.jsonPrimitive?.booleanOrNull == true) {
            val id = element["id"]?.jsonPrimitive?.longOrNull ?: return Status.HANDLED
            val name = (element["name"] as? JsonPrimitive)?.content ?: return Status.HANDLED
            val params = element["params"] ?: JsonNull

            val handler = exposed[name]
            if (handler == null) {
                reject(id, "No exposed function '$name'")
                return Status.HANDLED
            }

            try {
                val value = handler(params)
                webview.execute("window.saucer.internal.rpc[$id].resolve($value)")
            } catch (throwable: Throwable) {
                reject(id, throwable.message ?: throwable.toString())
            }
            return Status.HANDLED
        }

        return Status.UNHANDLED
    }

    private fun reject(id: Long, message: String) {
        webview.execute("window.saucer.internal.rpc[$id].reject(${JsonPrimitive(message)})")
    }

    override fun close() {
        webview.off(WebviewEvent.MESSAGE, messageListener)
        exposed.clear()
        evaluations.clear()
    }

    private companion object {
        val BOOTSTRAP = """
            (function () {
                const s = window.saucer = window.saucer || {};
                const i = s.internal = s.internal || {};
                i.rpc = i.rpc || [];
                i.idc = i.idc || 0;
                i.evaluate = (id, code) => {
                    let exception = false;
                    let value;
                    try {
                        value = (0, eval)(code);
                    } catch (e) {
                        value = String(e);
                        exception = true;
                    }
                    Promise.resolve(value).then((v) => {
                        i.message(JSON.stringify({
                            "saucer:evaluate": true,
                            id: id,
                            exception: exception,
                            result: v === undefined ? null : v
                        }));
                    }).catch((e) => {
                        i.message(JSON.stringify({
                            "saucer:evaluate": true,
                            id: id,
                            exception: true,
                            result: String(e)
                        }));
                    });
                };
                s.call = async (name, params) => {
                    if (!Array.isArray(params)) {
                        throw "Bad arguments, expected array";
                    }
                    const id = ++i.idc;
                    const promise = new Promise((resolve, reject) => {
                        i.rpc[id] = { resolve, reject };
                    });
                    await i.message(JSON.stringify({
                        "saucer:call": true,
                        id: id,
                        name: name,
                        params: params
                    }));
                    return promise;
                };
                s.exposed = new Proxy({}, {
                    get: (_, prop) => (...args) => s.call(prop, args)
                });
            })();
        """.trimIndent()
    }
}
