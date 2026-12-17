@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pambudi.imud.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import dev.pambudi.imud.R
import dev.pambudi.imud.log.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** One log entry: the first line plus the indented lines of a stack trace under it. */
private data class Entry(val head: String, val body: String) {
    val level: Char get() = head.getOrNull(24) ?: 'I'
    val text: String get() = if (body.isEmpty()) head else "$head\n$body"
}

private fun group(lines: List<String>): List<Entry> {
    val out = ArrayList<Entry>()
    lines.forEach { line ->
        if (line.startsWith("    ") && out.isNotEmpty()) {
            val last = out.removeAt(out.lastIndex)
            out += last.copy(body = if (last.body.isEmpty()) line else last.body + "\n" + line)
        } else {
            out += Entry(line, "")
        }
    }
    return out
}

/**
 * The app's own log. [filter] narrows it to one snapshot (e.g. "snap#12") when opened from a result.
 */
@Composable
fun LogScreen(filter: String?, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<Entry>>(emptyList()) }
    var onlySnapshot by remember { mutableStateOf(filter != null) }
    var onlyProblems by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    val list = rememberLazyListState()

    LaunchedEffect(reload) {
        while (true) {
            entries = withContext(Dispatchers.IO) { group(AppLog.lines()) }
            delay(2_000)
        }
    }
    val shown = entries.filter { e ->
        (!onlySnapshot || filter == null || e.head.contains("$filter:")) && (!onlyProblems || e.level == 'W' || e.level == 'E')
    }
    LaunchedEffect(shown.size) { if (shown.isNotEmpty()) list.scrollToItem(shown.lastIndex) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.log_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    IconButton(onClick = {
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("imud log", shown.joinToString("\n") { it.text }))
                        Toast.makeText(context, context.getString(R.string.log_copied), Toast.LENGTH_SHORT).show()
                    }) { Icon(Icons.Filled.ContentCopy, stringResource(R.string.log_copy)) }
                    IconButton(onClick = {
                        runCatching {
                            val file = AppLog.exportFile(context)
                            shareFile(context, FileProvider.getUriForFile(context, "${context.packageName}.files", file), "text/plain")
                        }
                    }) { Icon(Icons.Filled.Share, stringResource(R.string.log_share)) }
                    IconButton(onClick = { confirmClear = true }) { Icon(Icons.Filled.DeleteOutline, stringResource(R.string.log_clear)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (filter != null) {
                    FilterChip(selected = onlySnapshot, onClick = { onlySnapshot = !onlySnapshot }, label = { Text(stringResource(R.string.log_only_this, filter)) })
                }
                FilterChip(selected = onlyProblems, onClick = { onlyProblems = !onlyProblems }, label = { Text(stringResource(R.string.log_only_problems)) })
            }
            if (shown.isEmpty()) {
                Text(
                    stringResource(R.string.log_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(shown) { e ->
                    val color = when (e.level) {
                        'E' -> MaterialTheme.colorScheme.error
                        'W' -> Color(0xFFB26A00)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(e.text, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp, color = color)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.log_clear_title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    AppLog.clear()
                    reload++
                }) { Text(stringResource(R.string.log_clear), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
