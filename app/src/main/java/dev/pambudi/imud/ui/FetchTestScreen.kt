@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pambudi.imud.ui

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.pambudi.imud.engine.Session
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private class FetchState {
    var pageReady by mutableStateOf(false)
    var running by mutableStateOf(false)
    var jobId by mutableStateOf("")
    var phase by mutableStateOf("")
    var restLeft by mutableStateOf(0L)
    var followersTotal by mutableStateOf(0)
    var followingTotal by mutableStateOf(0)
    var followersIds = HashSet<String>()
    var followingIds = HashSet<String>()
    var followersCount by mutableStateOf(0)
    var followingCount by mutableStateOf(0)
    var startedAt by mutableStateOf(0L)
    var result by mutableStateOf("")
    val log = mutableStateListOf<String>()

    fun add(line: String) {
        log.add(SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) + "  " + line)
    }
}

private class Bridge(private val s: FetchState) {
    private val main = Handler(Looper.getMainLooper())
    private fun ui(block: () -> Unit) = main.post(block)

    @JavascriptInterface
    fun onProfile(jobId: String, json: String) = ui {
        val p = JSONObject(json)
        s.followersTotal = p.optInt("followers")
        s.followingTotal = p.optInt("following")
        s.add("profile @${p.optString("username")} id=${p.optString("userId")} followers=${s.followersTotal} following=${s.followingTotal} private=${p.optBoolean("isPrivate")}")
    }

    @JavascriptInterface
    fun onProgress(jobId: String, json: String) = ui {
        val p = JSONObject(json)
        val phase = p.optString("phase")
        if (phase != s.phase) s.add("phase $phase (${p.optInt("fetched")}/${p.optInt("total")})")
        s.phase = phase
        s.restLeft = p.optLong("restLeftMs")
    }

    @JavascriptInterface
    fun onPage(jobId: String, kind: String, json: String) = ui {
        val arr = JSONArray(json)
        val ids = if (kind == "followers") s.followersIds else s.followingIds
        for (i in 0 until arr.length()) ids.add(arr.getJSONObject(i).optString("id"))
        s.followersCount = s.followersIds.size
        s.followingCount = s.followingIds.size
    }

    @JavascriptInterface
    fun onDone(jobId: String, json: String) = ui {
        val p = JSONObject(json)
        val secs = (System.currentTimeMillis() - s.startedAt) / 1000
        s.result = "followers ${p.optInt("followersFetched")}/${p.optInt("followersTotal")} · following ${p.optInt("followingFetched")}/${p.optInt("followingTotal")} · complete=${p.optBoolean("complete")} · ${secs / 60}m ${secs % 60}s"
        s.add("done: ${s.result}")
        s.running = false
    }

    @JavascriptInterface
    fun onError(jobId: String, code: String, message: String) = ui {
        s.result = "error $code: $message"
        s.add(s.result)
        s.running = false
    }
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun FetchTestScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val state = remember { FetchState() }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var username by remember { mutableStateOf("") }
    val script = remember { context.assets.open("ig_fetch.js").bufferedReader().use { it.readText() } }
    val listState = rememberLazyListState()

    fun cancel() {
        if (state.running) webView?.evaluateJavascript("window.imudCancel(${JSONObject.quote(state.jobId)})", null)
    }

    BackHandler {
        cancel()
        onClose()
    }

    LaunchedEffect(state.log.size) {
        if (state.log.isNotEmpty()) listState.animateScrollToItem(state.log.size - 1)
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                loadUrl("about:blank")
                destroy()
            }
            webView = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Fetch test") },
                navigationIcon = {
                    IconButton(onClick = { cancel(); onClose() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.trim().removePrefix("@") },
                label = { Text("Username") },
                singleLine = true,
                enabled = !state.running,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = state.pageReady && !state.running && username.isNotBlank(),
                    onClick = {
                        state.followersIds.clear()
                        state.followingIds.clear()
                        state.followersCount = 0
                        state.followingCount = 0
                        state.result = ""
                        state.jobId = "job-" + System.currentTimeMillis()
                        state.startedAt = System.currentTimeMillis()
                        state.running = true
                        state.add("start @$username")
                        val job = JSONObject().put("jobId", state.jobId).put("username", username).toString()
                        webView?.evaluateJavascript("window.imudRun(${JSONObject.quote(job)})", null)
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text(if (state.pageReady) "Start" else "Loading Instagram…") }
                OutlinedButton(enabled = state.running, onClick = { cancel() }, modifier = Modifier.height(48.dp)) { Text("Cancel") }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Phase: ${state.phase.ifEmpty { "-" }}" + if (state.phase == "rest") " (${state.restLeft / 1000}s left)" else "")
                    Text("Followers: ${state.followersCount} / ${state.followersTotal}")
                    Text("Following: ${state.followingCount} / ${state.followingTotal}")
                    if (state.result.isNotEmpty()) Text(state.result, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text("Keep this screen open until it finishes. It can take about 10 minutes.", style = MaterialTheme.typography.bodySmall)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
                items(state.log) { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
            AndroidView(
                modifier = Modifier.size(1.dp),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        keepScreenOn = true
                        Session.configure(this)
                        addJavascriptInterface(Bridge(state), "ImudBridge")
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (url == null || !url.startsWith(Session.HOME_URL) || state.pageReady) return
                                view?.evaluateJavascript(script) {
                                    state.pageReady = true
                                    state.add("page ready: $url")
                                }
                            }
                        }
                        resumeTimers()
                        onResume()
                        loadUrl(Session.HOME_URL)
                        webView = this
                    }
                },
            )
        }
    }
}
