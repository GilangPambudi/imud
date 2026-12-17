@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package dev.pambudi.imud.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Changes
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgUser
import dev.pambudi.imud.data.Lists
import dev.pambudi.imud.data.Status
import dev.pambudi.imud.engine.SnapshotService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAB_CHANGES = 3

@Composable
fun ResultScreen(snapshotId: Long, onBack: () -> Unit, onOpenLog: () -> Unit = {}) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val snapshots by Db.snapshots.collectAsStateWithLifecycle()
    val live by SnapshotService.live.collectAsStateWithLifecycle()
    val snapshot = snapshots.firstOrNull { it.id == snapshotId }
    val previous = remember(snapshot, snapshots) { snapshot?.let { Lists.previousComplete(it) } }
    var users by remember { mutableStateOf<List<IgUser>?>(null) }
    var changes by remember { mutableStateOf<Changes?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var sortAz by rememberSaveable { mutableStateOf(false) }
    var showExcluded by rememberSaveable { mutableStateOf(false) }
    val excluded by Lists.excluded.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val liveTick = live?.takeIf { it.snapshotId == snapshotId }?.let { (it.followers + it.following) / 60 } ?: -1

    LaunchedEffect(snapshotId, snapshot?.updatedAt, liveTick, previous?.id) {
        val prevId = previous?.id
        val (current, diff) = withContext(Dispatchers.IO) {
            val current = Db.users(snapshotId)
            current to prevId?.let { Lists.changes(current, Db.users(it)) }
        }
        users = current
        changes = diff
    }

    val all = users.orEmpty()
    val nfbAll = remember(all) { all.filter { it.following && !it.follower } }
    val nfbExcluded = remember(nfbAll, excluded) { nfbAll.count { Lists.isExcluded(it, excluded) } }
    val lists = remember(all, nfbAll, excluded, showExcluded) {
        listOf(
            if (showExcluded) nfbAll else nfbAll.filterNot { Lists.isExcluded(it, excluded) },
            all.filter { it.follower && !it.following },
            all.filter { it.follower && it.following },
        )
    }
    val visibleChanges = remember(changes, excluded) {
        changes?.let { c ->
            fun List<IgUser>.keep() = filterNot { Lists.isExcluded(it, excluded) }
            Changes(c.unfollowedYou.keep(), c.newFollowers.keep(), c.youUnfollowed.keep(), c.youFollowed.keep())
        }
    }
    val labels = listOf(R.string.not_following_back, R.string.fans, R.string.mutuals)
    val listNames = listOf("not-following-back", "fans", "mutuals")
    val emptyTexts = listOf(R.string.empty_nfb, R.string.empty_fans, R.string.empty_mutuals)
    val q = query.trim().removePrefix("@").lowercase()
    val shown = remember(lists, tab, q, sortAz) {
        if (tab == TAB_CHANGES) {
            emptyList()
        } else {
            val found = lists[tab].filter { q.isEmpty() || it.username.lowercase().contains(q) || it.fullName.lowercase().contains(q) }
            if (sortAz) found.sortedBy { it.username.lowercase() } else found
        }
    }
    val rowActions = RowActions(
        isExcluded = { Lists.isExcluded(it, excluded) },
        onOpen = { openProfile(context, it.username) },
        onCopy = { copyUsername(context, it, snackbar, scope) },
        onExclude = { user ->
            Lists.exclude(user)
            scope.launch {
                if (snackbar.showUndo(context.getString(R.string.exc_added, user.username), context.getString(R.string.undo))) Lists.unexclude(user)
            }
        },
        onUnexclude = { user ->
            Lists.unexclude(user)
            scope.launch { snackbar.showSnackbar(context.getString(R.string.exc_removed, user.username)) }
        },
    )

    fun export() {
        val s = snapshot ?: return
        if (tab == TAB_CHANGES) return
        val list = lists[tab]
        val name = listNames[tab]
        scope.launch {
            val uri = withContext(Dispatchers.IO) { exportCsv(context, s.targetUsername, name, list) }
            shareFile(context, uri, "text/csv")
        }
    }
    val canFill = snapshot != null && snapshot.status != Status.RUNNING && (snapshot.status != Status.DONE || !snapshot.complete)

    fun fillIn() {
        val s = snapshot ?: return
        if (live == null && SnapshotService.isOnline(context)) SnapshotService.start(context, resumeId = s.id)
    }

    fun setArchived(archived: Boolean) {
        Lists.setArchived(snapshotId, archived)
        scope.launch {
            val msg = context.getString(if (archived) R.string.snapshot_archived else R.string.snapshot_unarchived)
            if (snackbar.showUndo(msg, context.getString(R.string.undo))) Lists.setArchived(snapshotId, !archived)
        }
    }

    if (confirmDelete && snapshot != null) {
        DeleteSnapshotDialog(
            snapshot,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    withContext(Dispatchers.IO) { Lists.delete(snapshotId) }
                    onBack()
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("@${snapshot?.targetUsername.orEmpty()}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
                actions = {
                    if (snapshot != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more_options)) }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.fill_in)) },
                                    onClick = { menuOpen = false; fillIn() },
                                    enabled = canFill && live == null,
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.log_open)) },
                                    onClick = { menuOpen = false; onOpenLog() },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.export_csv)) },
                                    onClick = { menuOpen = false; export() },
                                    enabled = tab != TAB_CHANGES && users != null,
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(if (snapshot.archived) R.string.snapshot_unarchive else R.string.snapshot_archive)) },
                                    onClick = { menuOpen = false; setArchived(!snapshot.archived) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.snapshot_delete), color = MaterialTheme.colorScheme.error) },
                                    onClick = { menuOpen = false; confirmDelete = true },
                                    enabled = snapshot.status != Status.RUNNING,
                                )
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            if (snapshot != null) {
                item {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(snapshot.targetUsername, 64.dp, snapshot.targetPic)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (snapshot.targetFullName.isNotBlank()) Text(snapshot.targetFullName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.result_meta, fmtDate(snapshot.createdAt), fmt(snapshot.followersCount), fmt(snapshot.followingCount)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                StatusBadge(snapshot)
                            }
                        }
                        if (snapshot.errorCode == "repeating" && !snapshot.complete) {
                            Text(
                                stringResource(
                                    if (snapshot.targetIgId == snapshot.ownerIgId) R.string.repeating_own else R.string.repeating_other,
                                    snapshot.targetUsername,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (canFill) {
                            Text(stringResource(R.string.fill_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FilledTonalButton(onClick = { fillIn() }, enabled = live == null) { Text(stringResource(R.string.fill_in)) }
                            if (live != null) {
                                Text(stringResource(R.string.another_running), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            stickyHeader {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(bottom = 4.dp)) {
                    PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 16.dp, containerColor = MaterialTheme.colorScheme.surface) {
                        labels.forEachIndexed { i, label ->
                            val n = if (i == 0) nfbAll.size - nfbExcluded else lists[i].size
                            Tab(selected = tab == i, onClick = { tab = i }, text = { Text("${stringResource(label)} ${fmt(n)}") })
                        }
                        Tab(
                            selected = tab == TAB_CHANGES,
                            onClick = { tab = TAB_CHANGES },
                            text = { Text(stringResource(R.string.changes) + (visibleChanges?.let { " ${fmt(it.total)}" } ?: "")) },
                        )
                    }
                    if (tab != TAB_CHANGES) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(stringResource(R.string.search_hint)) },
                            leadingIcon = { Icon(Icons.Filled.Search, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                        )
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = sortAz,
                                onClick = { sortAz = !sortAz },
                                label = { Text(stringResource(if (sortAz) R.string.sort_az else R.string.sort_instagram)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(18.dp)) },
                            )
                            if (tab == 0 && nfbExcluded > 0) {
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { showExcluded = !showExcluded }) {
                                    Text(
                                        stringResource(R.string.excluded_n, nfbExcluded) + " · " +
                                            stringResource(if (showExcluded) R.string.excluded_hide else R.string.excluded_show),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (tab == TAB_CHANGES) {
                val diff = visibleChanges
                if (users != null && diff == null) {
                    item { EmptyText(stringResource(R.string.no_base)) }
                } else if (diff != null) {
                    changeGroup(R.string.unfollowed_you, diff.unfollowedYou, rowActions)
                    changeGroup(R.string.new_followers, diff.newFollowers, rowActions)
                    changeGroup(R.string.you_unfollowed, diff.youUnfollowed, rowActions)
                    changeGroup(R.string.you_followed, diff.youFollowed, rowActions)
                }
            } else {
                if (users != null && shown.isEmpty()) {
                    item { EmptyText(if (q.isNotEmpty()) stringResource(R.string.search_empty, query.trim()) else stringResource(emptyTexts[tab])) }
                }
                items(shown, key = { it.id }) { user -> UserRow(user, rowActions) }
            }
        }
    }
}

private class RowActions(
    val isExcluded: (IgUser) -> Boolean,
    val onOpen: (IgUser) -> Unit,
    val onCopy: (IgUser) -> Unit,
    val onExclude: (IgUser) -> Unit,
    val onUnexclude: (IgUser) -> Unit,
)

private fun LazyListScope.changeGroup(title: Int, group: List<IgUser>, actions: RowActions) {
    item(key = "h$title") {
        Text(
            "${stringResource(title)} ${fmt(group.size)}",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
    }
    if (group.isEmpty()) {
        item(key = "n$title") { EmptyText(stringResource(R.string.changes_none)) }
    }
    items(group, key = { "$title:${it.id}" }) { user -> UserRow(user, actions) }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}

private fun copyUsername(context: Context, user: IgUser, snackbar: SnackbarHostState, scope: CoroutineScope) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("username", user.username))
    scope.launch { snackbar.showSnackbar(context.getString(R.string.copied, user.username)) }
}

@Composable
private fun UserRow(user: IgUser, actions: RowActions) {
    val excluded = actions.isExcluded(user)
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { actions.onOpen(user) }.padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).alpha(if (excluded) 0.6f else 1f), verticalAlignment = Alignment.CenterVertically) {
            Avatar(user.username, pic = user.pic)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(user.username, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (user.verified) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.Verified, stringResource(R.string.verified), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                    if (excluded) {
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.excluded_tag), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (user.fullName.isNotBlank()) {
                    Text(user.fullName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        IconButton(onClick = { actions.onCopy(user) }) { Icon(Icons.Filled.ContentCopy, stringResource(R.string.copy)) }
        Box {
            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.more_options)) }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.open_in_instagram)) },
                    onClick = { menuOpen = false; actions.onOpen(user) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy)) },
                    onClick = { menuOpen = false; actions.onCopy(user) },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(if (excluded) R.string.unexclude else R.string.exclude)) },
                    onClick = {
                        menuOpen = false
                        if (excluded) actions.onUnexclude(user) else actions.onExclude(user)
                    },
                    leadingIcon = { Icon(if (excluded) Icons.Filled.PersonAdd else Icons.Filled.PersonOff, null) },
                )
            }
        }
    }
}
