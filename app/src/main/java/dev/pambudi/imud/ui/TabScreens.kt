package dev.pambudi.imud.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.BuildConfig
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.Prefs

@Composable
private fun TabPage(title: String, contentPadding: PaddingValues, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 8.dp))
        }
        content()
    }
}

@Composable
fun HistoryScreen(onOpenResult: (Long) -> Unit, contentPadding: PaddingValues) {
    val snapshots by Db.snapshots.collectAsStateWithLifecycle()
    TabPage(stringResource(R.string.tab_history), contentPadding) {
        if (snapshots.isEmpty()) {
            item { Text(stringResource(R.string.history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(snapshots, key = { it.id }) { s ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { onOpenResult(s.id) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(s.targetUsername)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("@${s.targetUsername}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${fmtDate(s.createdAt)} · ${fmt(s.fetchedFollowers)} / ${fmt(s.fetchedFollowing)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(s)
            }
        }
    }
}

@Composable
fun ExceptionsScreen(contentPadding: PaddingValues) {
    TabPage(stringResource(R.string.tab_exceptions), contentPadding) {
        item { Text(stringResource(R.string.exceptions_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun SettingsScreen(
    loggedIn: Boolean,
    userId: String?,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onFetchTest: () -> Unit,
    contentPadding: PaddingValues,
) {
    TabPage(stringResource(R.string.tab_settings), contentPadding) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.settings_account), style = MaterialTheme.typography.titleSmall)
                if (loggedIn) {
                    Text("@${Prefs.username(userId) ?: userId.orEmpty()}", style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = onLogout) { Text(stringResource(R.string.logout)) }
                } else {
                    OutlinedButton(onClick = onLogin) { Text(stringResource(R.string.login_button)) }
                }
            }
        }
        item { TextButton(onClick = onFetchTest) { Text(stringResource(R.string.fetch_test)) } }
        item {
            Text(
                stringResource(R.string.home_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
