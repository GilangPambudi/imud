@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pambudi.imud.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.cleanUsername
import dev.pambudi.imud.data.isValidUsername
import dev.pambudi.imud.engine.AppScrollService
import dev.pambudi.imud.engine.EngineListener
import dev.pambudi.imud.engine.EngineLog
import dev.pambudi.imud.engine.FetchConfig
import dev.pambudi.imud.engine.IgEngine
import dev.pambudi.imud.engine.IgError
import dev.pambudi.imud.engine.IgProfile
import dev.pambudi.imud.engine.RequestBudget
import dev.pambudi.imud.engine.ScrollCapture
import dev.pambudi.imud.engine.ScrollState
import dev.pambudi.imud.engine.Session
import dev.pambudi.imud.engine.SnapshotService
import dev.pambudi.imud.engine.WebScroller
import dev.pambudi.imud.engine.WebViewTransport
import dev.pambudi.imud.log.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun budget(): RequestBudget =
    RequestBudget(Prefs.settings.value.hourlyCap.coerceAtLeast(0), { Prefs.requestTimes }, { Prefs.requestTimes = it })

/** The target's id and counts, through the same hidden WebView the snapshot engine uses. Null when it failed. */
private suspend fun lookupProfile(context: Context, username: String, budget: RequestBudget): Result<IgProfile> {
    val cfg = FetchConfig.from(Prefs.settings.value).copy(engine = "webview", profileSource = "auto", maxRetries = 2)
    val transport = WebViewTransport(context.applicationContext) { AppLog.w(ScrollCapture.TAG, it) }
    return try {
        Result.success(
            withContext(Dispatchers.Default) {
                IgEngine(cfg, transport, null, object : EngineListener {}, EngineLog { level, msg -> if (level != 'I') AppLog.w(ScrollCapture.TAG, msg) }, budget = budget)
                    .lookup(username)
            },
        )
    } catch (e: Exception) {
        AppLog.w(ScrollCapture.TAG, "profile lookup failed: ${e.message}")
        Result.failure(e)
    } finally {
        budget.flush()
        transport.close()
    }
}

/**
 * Scroll mode (experiment): takes a snapshot by scrolling the lists like a person instead of asking
 * Instagram's API page by page. "web" scrolls instagram.com inside imud, "app" drives the Instagram app.
 */
@Composable
fun ScrollScreen(onBack: () -> Unit, onOpenLog: () -> Unit, onOpenResult: (Long) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by ScrollCapture.state.collectAsStateWithLifecycle()
    val live by SnapshotService.live.collectAsStateWithLifecycle()
    val own = remember { Prefs.username(Session.userId()).orEmpty() }
    var input by rememberSaveable { mutableStateOf(own) }
    var accOn by remember { mutableStateOf(AppScrollService.isEnabled(context)) }
    var showWeb by rememberSaveable { mutableStateOf(false) }
    val username = cleanUsername(input)
    val valid = isValidUsername(username)
    val running = state?.running == true

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) accOn = AppScrollService.isEnabled(context) }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    BackHandler {
        if (running && state?.mode == "web") ScrollCapture.requestStop() else onBack()
    }

    fun start(mode: String) {
        if (running || live != null) return
        ScrollCapture.begin(mode, username)
        scope.launch {
            val b = budget()
            val p = lookupProfile(context, username, b)
            val err = p.exceptionOrNull() as? IgError
            if (err != null && err.code in setOf("not_logged_in", "checkpoint", "private", "not_found")) {
                ScrollCapture.fail("${err.code}: ${err.message}")
                return@launch
            }
            p.getOrNull()?.let { ScrollCapture.setProfile(it) }
            if (mode == "web") {
                showWeb = true
            } else {
                AppScrollService.armed = username
                if (!AppScrollService.openProfile(context, username)) {
                    AppScrollService.armed = null
                    ScrollCapture.fail("Instagram app not installed")
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sc_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = { TextButton(onClick = onOpenLog) { Text(stringResource(R.string.sc_log)) } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            state?.let { StatusCard(it, onStop = ScrollCapture::requestStop, onOpenResult = onOpenResult, onClear = { ScrollCapture.clear(); showWeb = false }) }
            if (showWeb && state?.mode == "web" && state?.running == true) {
                WebPane(username = state?.target ?: username, modifier = Modifier.fillMaxWidth().weight(1f))
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(stringResource(R.string.sc_intro), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text(stringResource(R.string.user_or_link)) },
                        prefix = { Text("@") },
                        singleLine = true,
                        isError = input.isNotBlank() && !valid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (live != null) Text(stringResource(R.string.another_running), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

                    MethodCard(stringResource(R.string.sc_web), stringResource(R.string.sc_web_sub)) {
                        Button(onClick = { start("web") }, enabled = valid && !running && live == null, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text(stringResource(R.string.sc_start_web))
                        }
                    }
                    MethodCard(stringResource(R.string.sc_app), stringResource(R.string.sc_app_sub)) {
                        if (!accOn) {
                            Text(stringResource(R.string.sc_acc_off), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            FilledTonalButton(
                                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.sc_acc_open)) }
                            Text(stringResource(R.string.sc_acc_restricted), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(stringResource(R.string.sc_app_info)) }
                        }
                        Button(onClick = { start("app") }, enabled = accOn && valid && !running && live == null, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text(stringResource(R.string.sc_start_app))
                        }
                    }
                    Text(stringResource(R.string.sc_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MethodCard(title: String, sub: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun StatusCard(s: ScrollState, onStop: () -> Unit, onOpenResult: (Long) -> Unit, onClear: () -> Unit) {
    val phase = when (s.phase) {
        "profile" -> stringResource(R.string.sc_ph_profile)
        "open" -> stringResource(R.string.sc_ph_open, s.note)
        "followers" -> stringResource(R.string.sc_ph_followers)
        "following" -> stringResource(R.string.sc_ph_following)
        "cooldown" -> stringResource(R.string.sc_ph_cooldown, s.note)
        "saving" -> stringResource(R.string.sc_ph_saving)
        "done" -> stringResource(R.string.sc_ph_done)
        else -> stringResource(R.string.sc_ph_failed, s.note)
    }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("@${s.target} · ${if (s.mode == "web") stringResource(R.string.sc_web) else stringResource(R.string.sc_app)}", fontWeight = FontWeight.Bold)
            Text(phase, style = MaterialTheme.typography.bodyMedium)
            if (s.running) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                stringResource(R.string.sc_counts, fmt(s.followers), if (s.followersTotal > 0) fmt(s.followersTotal) else "?", fmt(s.following), if (s.followingTotal > 0) fmt(s.followingTotal) else "?", s.scrolls),
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.running && s.phase != "saving") OutlinedButton(onClick = onStop) { Text(stringResource(R.string.sc_stop)) }
                if (s.phase == "done" && s.snapshotId > 0) Button(onClick = { onOpenResult(s.snapshotId) }) { Text(stringResource(R.string.sc_open_result)) }
                if (!s.running) TextButton(onClick = onClear) { Text(stringResource(R.string.sc_clear)) }
            }
        }
    }
}

@Composable
private fun WebPane(username: String, modifier: Modifier) {
    val appContext = LocalContext.current.applicationContext
    var web by remember { mutableStateOf<WebView?>(null) }
    AndroidView(factory = { ctx -> WebView(ctx).also { web = it } }, modifier = modifier)
    val view = web
    LaunchedEffect(view) {
        if (view == null) return@LaunchedEffect
        val b = budget()
        val scroller = WebScroller(view, username, b)
        scroller.attach()
        try {
            scroller.run()
        } finally {
            b.flush()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            // Leaving the screen ends the run; whatever was seen is saved.
            if (ScrollCapture.running) ScrollCapture.requestStop()
            web?.let { w ->
                runCatching { w.stopLoading(); w.loadUrl("about:blank"); w.destroy() }
            }
            if (ScrollCapture.running) ScrollCapture.finish(appContext, "screen closed")
        }
    }
}
