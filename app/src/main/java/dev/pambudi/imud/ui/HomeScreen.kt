package dev.pambudi.imud.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Surface
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.Snapshot
import dev.pambudi.imud.data.Status
import dev.pambudi.imud.engine.FoundUser
import dev.pambudi.imud.engine.LiveSnapshot
import dev.pambudi.imud.engine.SnapshotService
import dev.pambudi.imud.engine.waitText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    loggedIn: Boolean,
    userId: String?,
    onLogin: () -> Unit,
    onOpenResult: (Long) -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val snapshots by Db.snapshots.collectAsStateWithLifecycle()
    val live by SnapshotService.live.collectAsStateWithLifecycle()
    val own = snapshots.filter { it.ownerIgId == userId && it.targetIgId == userId }
    val latest = own.firstOrNull { it.status != Status.RUNNING }
    val others = snapshots
        .filter { it.ownerIgId == userId && it.targetIgId != userId && it.status != Status.RUNNING && it.targetUsername.isNotEmpty() }
        .distinctBy { it.targetUsername.lowercase() }
        .take(5)
    var online by remember { mutableStateOf(SnapshotService.isOnline(context)) }
    val homeSettings by Prefs.settings.collectAsStateWithLifecycle()
    var clock by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            clock = System.currentTimeMillis()
        }
    }
    val allowedAt = remember(clock, homeSettings.snapshotGapMin, live) { Prefs.nextSnapshotAllowedAt() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var pendingUsername by rememberSaveable { mutableStateOf<String?>(null) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        SnapshotService.start(context, pendingUsername)
    }

    fun startSnapshot(username: String? = null) {
        online = SnapshotService.isOnline(context)
        if (!online) return
        pendingUsername = username
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else SnapshotService.start(context, username)
    }

    if (sheetOpen) {
        NewSnapshotSheet(
            ownUsername = Prefs.username(userId),
            recent = others.take(3).map { it.targetUsername },
            running = live != null,
            onStart = {
                sheetOpen = false
                startSnapshot(it)
            },
            onDismiss = { sheetOpen = false },
        )
    }

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                val username = Prefs.username(userId)
                if (loggedIn && username != null) {
                    Text("@$username", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (!loggedIn) {
            item {
                Card(shape = RoundedCornerShape(28.dp)) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.login_title_long), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.login_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.login_button)) }
                    }
                }
            }
            return@LazyColumn
        }
        val current = live
        if (current != null) {
            item { ProgressCard(current) { SnapshotService.stop(context) } }
        } else if (latest != null) {
            if (latest.status == Status.FAILED) {
                item { FailedCard(latest, onRetry = { startSnapshot() }, onLogin = onLogin) }
            }
            item { LatestCard(latest) { onOpenResult(latest.id) } }
        } else {
            item {
                Text(
                    stringResource(R.string.home_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { startSnapshot() },
                    enabled = current == null && online && allowedAt == 0L,
                    modifier = Modifier.weight(1f).height(56.dp),
                ) { Text(stringResource(R.string.new_snapshot)) }
                FilledTonalButton(
                    onClick = { sheetOpen = true },
                    enabled = current == null && online && allowedAt == 0L,
                    modifier = Modifier.height(56.dp),
                ) { Text(stringResource(R.string.other_account)) }
            }
            if (current != null) {
                Text(stringResource(R.string.another_running), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            } else if (!online) {
                TextButton(onClick = { online = SnapshotService.isOnline(context) }) { Text(stringResource(R.string.no_internet)) }
            } else if (allowedAt > 0L) {
                Text(
                    stringResource(R.string.gap_home, java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(allowedAt))),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        item { ScheduleCard() }
        if (current != null && current.recent.isNotEmpty()) {
            item {
                Text(stringResource(R.string.found_live), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
            }
            items(current.recent, key = { it.kind + it.user.id }) { FoundRow(it) }
        }
        if (others.isNotEmpty()) {
            item {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.recent_other), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 8.dp))
                    others.forEachIndexed { i, s ->
                        Surface(
                            onClick = { onOpenResult(s.id) },
                            shape = groupShape(i, others.size),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Avatar(s.targetUsername, pic = s.targetPic)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("@${s.targetUsername}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(fmtDate(s.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge(s)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(live: LiveSnapshot, onCancel: () -> Unit) {
    val context = LocalContext.current
    val phaseText = waitText(context, live) ?: when (live.phase) {
        "followers" -> stringResource(R.string.phase_followers)
        "following" -> stringResource(R.string.phase_following)
        "search" -> stringResource(R.string.phase_search)
        else -> stringResource(R.string.notif_preparing)
    }
    Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(phaseText, style = MaterialTheme.typography.titleMedium)
            ProgressLine(stringResource(R.string.followers), live.followers, live.followersTotal)
            ProgressLine(stringResource(R.string.following), live.following, live.followingTotal)
            OutlinedButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun ProgressLine(label: String, done: Int, total: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(if (total > 0) "${fmt(done)} / ${fmt(total)}" else fmt(done), style = MaterialTheme.typography.bodyMedium)
        }
        LinearProgressIndicator(
            progress = { if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(8.dp),
        )
    }
}

@Composable
private fun FoundRow(found: FoundUser) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(found.user.username, 32.dp, found.user.pic)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("@${found.user.username}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (found.user.fullName.isNotBlank()) {
                Text(found.user.fullName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(
            stringResource(if (found.kind == "followers") R.string.followers else R.string.following),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LatestCard(snapshot: Snapshot, onOpen: () -> Unit) {
    var counts by remember(snapshot.id, snapshot.updatedAt) { mutableStateOf<IntArray?>(null) }
    LaunchedEffect(snapshot.id, snapshot.updatedAt) { counts = withContext(Dispatchers.IO) { Db.counts(snapshot.id) } }
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(snapshot.targetUsername, 48.dp, snapshot.targetPic)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.last_snapshot), style = MaterialTheme.typography.titleMedium)
                    Text(fmtDate(snapshot.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(snapshot)
            }
            val c = counts
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(c?.get(0)?.let { fmt(it) } ?: "-", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.not_following_back), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(stringResource(R.string.fans), c?.get(1), Modifier.weight(1f))
                StatTile(stringResource(R.string.mutuals), c?.get(2), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int?, modifier: Modifier) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(value?.let { fmt(it) } ?: "-", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
    }
}

@Composable
private fun FailedCard(snapshot: Snapshot, onRetry: () -> Unit, onLogin: () -> Unit) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(snapshot.errorMessage ?: stringResource(R.string.err_title), style = MaterialTheme.typography.bodyLarge)
            if (snapshot.errorCode == "session") {
                Button(onClick = onLogin) { Text(stringResource(R.string.login_again)) }
            } else {
                Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}
