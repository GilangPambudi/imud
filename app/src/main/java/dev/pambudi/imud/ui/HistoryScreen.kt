@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pambudi.imud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.Lists
import dev.pambudi.imud.data.Snapshot
import dev.pambudi.imud.data.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HistoryScreen(onOpenResult: (Long) -> Unit, contentPadding: PaddingValues) {
    val context = LocalContext.current
    val snapshots by Db.snapshots.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Snapshot?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val targets = snapshots.map { it.targetUsername }.distinct()
    val groups = snapshots
        .filter { (showArchived || !it.archived) && (filter == null || it.targetUsername == filter) }
        .groupBy { it.targetUsername }

    fun setArchived(s: Snapshot, archived: Boolean) {
        Lists.setArchived(s.id, archived)
        scope.launch {
            val msg = context.getString(if (archived) R.string.snapshot_archived else R.string.snapshot_unarchived)
            if (snackbar.showUndo(msg, context.getString(R.string.undo))) Lists.setArchived(s.id, !archived)
        }
    }

    deleting?.let { s ->
        DeleteSnapshotDialog(
            s,
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                scope.launch {
                    withContext(Dispatchers.IO) { Lists.delete(s.id) }
                    snackbar.showSnackbar(context.getString(R.string.snapshot_deleted))
                }
            },
        )
    }

    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TabPage(stringResource(R.string.tab_history), contentPadding) {
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(stringResource(R.string.all_accounts)) })
                    targets.forEach { t ->
                        FilterChip(selected = filter == t, onClick = { filter = if (filter == t) null else t }, label = { Text("@$t") })
                    }
                    FilterChip(selected = showArchived, onClick = { showArchived = !showArchived }, label = { Text(stringResource(R.string.show_archived)) })
                }
            }
            if (groups.isEmpty()) {
                item { Text(stringResource(R.string.history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            groups.forEach { (target, rows) ->
                item(key = "g:$target") {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("@$target", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 6.dp))
                        rows.forEachIndexed { i, s ->
                            key(s.id) {
                                HistoryRow(
                                    s,
                                    groupShape(i, rows.size),
                                    onOpen = { onOpenResult(s.id) },
                                    onArchive = { setArchived(s, !s.archived) },
                                    onDelete = { deleting = s },
                                )
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding()),
        )
    }
}

@Composable
private fun HistoryRow(s: Snapshot, shape: RoundedCornerShape, onOpen: () -> Unit, onArchive: () -> Unit, onDelete: () -> Unit) {
    val swipe = rememberSwipeToDismissBoxState()
    val archive by rememberUpdatedState(onArchive)
    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(swipe.settledValue) {
        if (swipe.settledValue == SwipeToDismissBoxValue.EndToStart) {
            archive()
            swipe.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    SwipeToDismissBox(
        state = swipe,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().clip(shape).background(MaterialTheme.colorScheme.secondaryContainer).padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    if (s.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                    stringResource(if (s.archived) R.string.snapshot_unarchive else R.string.snapshot_archive),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        },
    ) {
        Surface(
            onClick = onOpen,
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.heightIn(min = 64.dp).padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(fmtDate(s.createdAt), style = MaterialTheme.typography.titleSmall)
                    val source = stringResource(
                        when (s.source) {
                            "scheduled" -> R.string.source_scheduled
                            "scroll_web" -> R.string.source_scroll_web
                            "scroll_app" -> R.string.source_scroll_app
                            else -> R.string.source_manual
                        },
                    )
                    Text(
                        "${fmt(s.followersCount)} / ${fmt(s.followingCount)} · $source" + if (s.archived) " · ${stringResource(R.string.archived_tag)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(s)
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more_options)) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.snapshot_open)) }, onClick = { menuOpen = false; onOpen() })
                        DropdownMenuItem(
                            text = { Text(stringResource(if (s.archived) R.string.snapshot_unarchive else R.string.snapshot_archive)) },
                            onClick = { menuOpen = false; onArchive() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.snapshot_delete), color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; onDelete() },
                            enabled = s.status != Status.RUNNING,
                        )
                    }
                }
            }
        }
    }
}
