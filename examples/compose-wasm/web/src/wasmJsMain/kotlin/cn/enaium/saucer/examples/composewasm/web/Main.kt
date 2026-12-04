package cn.enaium.saucer.examples.composewasm.web

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import kotlinx.coroutines.await
import kotlinx.coroutines.launch
import kotlin.js.JsAny
import kotlin.js.Promise

@JsFun("(name) => window.saucer.exposed[name]()")
private external fun callExposed(name: String): Promise<JsAny?>

@JsFun("(name, a, b) => window.saucer.exposed[name](a, b)")
private external fun callExposed(name: String, a: Double, b: Double): Promise<JsAny?>

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(
        viewportContainer = document.getElementById("compose-root")!!,
        configure = {
            // The semantics/a11y DOM layer is not visually hidden by Compose
            // Web on WKWebView; hovering then leaves text nodes on top of the
            // canvas. This desktop example does not need DOM accessibility.
            isA11YEnabled = false
        },
    ) {
        MaterialTheme {
            App()
        }
    }
}

@Composable
private fun App() {
    val scope = rememberCoroutineScope()
    var count by remember { mutableStateOf(0) }
    var bridgeResult by remember { mutableStateOf("Call a Kotlin function below") }

    LaunchedEffect(Unit) {
        bridgeResult = callExposed("ping").await().toString()
    }

    fun ping() {
        scope.launch {
            bridgeResult = callExposed("ping").await().toString()
        }
    }

    fun add() {
        scope.launch {
            bridgeResult = callExposed("add", 20.0, 22.0).await().toString()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Compose Multiplatform + Wasm",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = { count += 1 }) {
            Text("Clicked $count ${if (count == 1) "time" else "times"}")
        }

        Spacer(Modifier.height(28.dp))
        Text("Kotlin bridge", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(bridgeResult)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = ::ping) { Text("Call ping()") }
            Button(onClick = ::add) { Text("Call add(20, 22)") }
        }
    }
}
