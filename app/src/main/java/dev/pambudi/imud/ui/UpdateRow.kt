package dev.pambudi.imud.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.pambudi.imud.BuildConfig
import dev.pambudi.imud.R
import dev.pambudi.imud.update.ChecksumMismatch
import dev.pambudi.imud.update.MissingChecksum
import dev.pambudi.imud.update.Release
import dev.pambudi.imud.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class NeedsPermission(val release: Release) : UpdateState
    data class Downloading(val percent: Int) : UpdateState
    data object Installing : UpdateState
    data class DebugOnly(val release: Release) : UpdateState
    data class Failed(val message: Int) : UpdateState
}

private const val NOTES_MAX = 600

@Composable
fun UpdateRow() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing

    fun startDownload(release: Release) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            state = UpdateState.NeedsPermission(release)
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        state = UpdateState.Downloading(0)
        scope.launch {
            state = try {
                val apk = withContext(Dispatchers.IO) {
                    Updater.download(context, release) { pct -> state = UpdateState.Downloading(pct) }
                }
                withContext(Dispatchers.IO) { Updater.install(context, apk) }
                UpdateState.Installing
            } catch (e: ChecksumMismatch) {
                UpdateState.Failed(R.string.update_error_checksum)
            } catch (e: MissingChecksum) {
                UpdateState.Failed(R.string.update_error_no_checksum)
            } catch (e: Exception) {
                UpdateState.Failed(R.string.update_error_network)
            }
        }
    }

    fun check() {
        state = UpdateState.Checking
        scope.launch {
            state = try {
                val release = withContext(Dispatchers.IO) { Updater.latest() }
                when {
                    release == null -> UpdateState.Failed(R.string.update_error_none)
                    !Updater.isNewer(release, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE) -> UpdateState.UpToDate
                    BuildConfig.DEBUG -> UpdateState.DebugOnly(release)
                    else -> UpdateState.Available(release)
                }
            } catch (e: Exception) {
                UpdateState.Failed(R.string.update_error_network)
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val pending = state
        if (pending is UpdateState.NeedsPermission && context.packageManager.canRequestPackageInstalls()) {
            startDownload(pending.release)
        }
    }

    val status: String? = when (val s = state) {
        UpdateState.Checking -> null
        UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
        is UpdateState.NeedsPermission -> stringResource(R.string.update_permission)
        is UpdateState.Downloading -> stringResource(R.string.update_downloading, s.percent)
        UpdateState.Installing -> stringResource(R.string.update_installing)
        is UpdateState.DebugOnly -> stringResource(R.string.update_debug_only, s.release.label)
        UpdateState.Idle, is UpdateState.Available, is UpdateState.Failed -> null
    }
    val version = stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
    LinkRow(
        title = stringResource(R.string.update_app),
        subtitle = if (status == null) version else "$version\n$status",
        trailing = stringResource(if (state is UpdateState.Checking) R.string.update_checking else R.string.update_check),
        enabled = !busy,
        onClick = {
            when (val s = state) {
                is UpdateState.NeedsPermission -> startDownload(s.release)
                else -> check()
            }
        },
    ) {
        val s = state
        if (s is UpdateState.Downloading) {
            LinearProgressIndicator(progress = { s.percent / 100f }, modifier = Modifier.fillMaxWidth())
        }
        if (s is UpdateState.Failed) {
            Text(stringResource(s.message), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }

    val available = state as? UpdateState.Available
    if (available != null) {
        val release = available.release
        val notes = release.notes.trim().let { if (it.length > NOTES_MAX) it.take(NOTES_MAX).trimEnd() + "…" else it }
        AlertDialog(
            onDismissRequest = { state = UpdateState.Idle },
            icon = { Icon(Icons.Filled.SystemUpdate, null) },
            title = { Text(stringResource(R.string.update_available_title, release.label)) },
            text = {
                Text(
                    notes.ifEmpty { stringResource(R.string.update_no_notes) },
                    modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { startDownload(release) }) { Text(stringResource(R.string.update_action_update)) }
            },
            dismissButton = {
                TextButton(onClick = { state = UpdateState.Idle }) { Text(stringResource(R.string.update_action_later)) }
            },
        )
    }
}
