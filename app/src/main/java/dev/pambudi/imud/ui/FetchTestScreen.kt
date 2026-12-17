@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pambudi.imud.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.pambudi.imud.R
import dev.pambudi.imud.data.IgUser
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.engine.EngineListener
import dev.pambudi.imud.engine.EngineLog
import dev.pambudi.imud.engine.EngineState
import dev.pambudi.imud.engine.FetchConfig
import dev.pambudi.imud.engine.IgEngine
import dev.pambudi.imud.engine.IgError
import dev.pambudi.imud.engine.IgProfile
import dev.pambudi.imud.engine.NativeTransport
import dev.pambudi.imud.engine.NetworkMonitor
import dev.pambudi.imud.engine.RunInput
import dev.pambudi.imud.engine.WebViewTransport
import dev.pambudi.imud.log.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Debug screen: runs the same engine as a snapshot for one username with the current fetch settings,
 * without saving anything. Everything it logs also goes to the app log under the tag "test".
 */
@Composable
fun FetchTestScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf("") }
    var followers by remember { mutableIntStateOf(0) }
    var following by remember { mutableIntStateOf(0) }
    var followersTotal by remember { mutableIntStateOf(0) }
    var followingTotal by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf("") }
    var job by remember { mutableStateOf<Job?>(null) }
    val log = remember { mutableStateListOf<String>() }
    val listState = rememberLazyListState()
    val network = remember { NetworkMonitor(context.applicationContext) }

    fun add(level: Char, line: String) {
        when (level) {
            'E' -> AppLog.e("test", line)
            'W' -> AppLog.w("test", line)
            else -> AppLog.i("test", line)
        }
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        scope.launch(Dispatchers.Main) { log.add("$stamp $level $line") }
    }

    fun cancel() {
        job?.cancel()
    }

    BackHandler {
        cancel()
        onClose()
    }

    LaunchedEffect(log.size) { if (log.isNotEmpty()) listState.animateScrollToItem(log.size - 1) }

    DisposableEffect(Unit) {
        network.start()
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            job?.cancel()
            network.stop()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    fun start() {
        val cfg = FetchConfig.from(Prefs.settings.value)
        followers = 0; following = 0; followersTotal = 0; followingTotal = 0; result = ""; phase = ""
        running = true
        add('I', "start @$username, ${cfg.describe()}")
        val started = System.currentTimeMillis()
        job = scope.launch {
            val transport = if (cfg.engine == "native" || cfg.engine == "app") NativeTransport(context.applicationContext, asApp = cfg.engine == "app")
            else WebViewTransport(context.applicationContext) { add('W', it) }
            val listener = object : EngineListener {
                override fun onProfile(profile: IgProfile) {
                    scope.launch(Dispatchers.Main) {
                        followersTotal = profile.followers
                        followingTotal = profile.following
                    }
                }

                override fun onPage(kind: String, users: List<IgUser>) {
                    scope.launch(Dispatchers.Main) {
                        if (kind == "followers") followers += users.size else following += users.size
                    }
                }

                override fun onState(state: EngineState) {
                    val text = when (state.phase) {
                        "rest", "retry", "offline" -> "${state.phase} ${state.waitLeftMs / 1000}s"
                        else -> state.phase
                    }
                    scope.launch(Dispatchers.Main) { phase = text }
                }
            }
            try {
                val r = withContext(Dispatchers.Default) {
                    IgEngine(cfg, transport, network.online, listener, EngineLog(::add)).run(RunInput(userId = null, username = username))
                }
                val secs = (System.currentTimeMillis() - started) / 1000
                result = "followers ${r.followersFetched}/${r.followersTotal} · following ${r.followingFetched}/${r.followingTotal} · " +
                    "complete=${r.complete} · ${secs / 60}m ${secs % 60}s"
                add('I', "done: $result")
            } catch (e: CancellationException) {
                result = "cancelled"
                add('W', "cancelled")
            } catch (e: IgError) {
                result = "error ${e.code}: ${e.message}"
                add('E', result)
            } catch (e: Throwable) {
                result = "error: ${e.javaClass.simpleName}: ${e.message}"
                AppLog.e("test", "unexpected error", e)
                log.add(result)
            } finally {
                transport.close()
                running = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.fetch_test)) },
                navigationIcon = {
                    IconButton(onClick = { cancel(); onClose() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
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
                enabled = !running,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !running && username.isNotBlank(), onClick = { start() }, modifier = Modifier.height(48.dp)) {
                    Text(stringResource(R.string.ft_start))
                }
                OutlinedButton(enabled = running, onClick = { cancel() }, modifier = Modifier.height(48.dp)) { Text(stringResource(R.string.cancel)) }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Phase: ${phase.ifEmpty { "-" }}")
                    Text("Followers: $followers / $followersTotal")
                    Text("Following: $following / $followingTotal")
                    if (result.isNotEmpty()) Text(result, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(stringResource(R.string.ft_hint), style = MaterialTheme.typography.bodySmall)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
                items(log) { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}
