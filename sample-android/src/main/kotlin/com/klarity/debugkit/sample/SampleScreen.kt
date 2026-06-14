package com.klarity.debugkit.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.klarity.debugkit.core.DebugLog
import com.klarity.debugkit.ktor.DebugKitPlugin
import com.klarity.debugkit.ui.openDebugger
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.launch

private const val BASE = "https://jsonplaceholder.typicode.com"

/**
 * A few buttons that generate traffic / logs / a crash, so there's something to inspect.
 * The Ktor client has [DebugKitPlugin] installed, so every call below is captured automatically.
 */
@Composable
fun SampleScreen() {
    val scope = rememberCoroutineScope()
    val client = remember { HttpClient(OkHttp) { install(DebugKitPlugin) } }

    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("DebugKit sample", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Fire some traffic, then SHAKE the device (or tap Open debugger) to see the " +
                        "overlay — or open http://<device-ip>:8080 in a browser on the same Wi-Fi.",
                    style = MaterialTheme.typography.bodyMedium,
                )

                Button(
                    onClick = { scope.launch { runCatching { client.get("$BASE/posts/1") } } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("GET /posts/1") }

                Button(
                    onClick = {
                        scope.launch {
                            runCatching {
                                client.post("$BASE/posts") {
                                    contentType(ContentType.Application.Json)
                                    setBody("""{"title":"hello","body":"from debugkit","userId":1}""")
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("POST /posts (with body)") }

                Button(
                    onClick = { scope.launch { runCatching { client.get("$BASE/nope") } } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("GET /nope (404)") }

                Button(
                    onClick = { DebugLog.i("Manual log line from the sample app") },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Log a line") }

                Button(
                    onClick = { openDebugger() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Open debugger") }

                Button(
                    onClick = { throw RuntimeException("Boom — uncaught exception from the sample app") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                ) { Text("Crash (uncaught) — captured + persisted") }
            }
        }
    }
}
