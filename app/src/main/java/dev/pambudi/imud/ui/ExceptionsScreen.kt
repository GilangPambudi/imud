package dev.pambudi.imud.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Excluded
import dev.pambudi.imud.data.IgUser
import dev.pambudi.imud.data.Lists
import dev.pambudi.imud.data.cleanUsername
import dev.pambudi.imud.data.isValidUsername
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun ExceptionsScreen(contentPadding: PaddingValues) {
    val context = LocalContext.current
    val excluded by Lists.excluded.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val q = query.trim().removePrefix("@").lowercase()
    val rows = excluded.filter { q.isEmpty() || it.username.lowercase().contains(q) || it.fullName.lowercase().contains(q) }
    val bottom = contentPadding.calculateBottomPadding()

    fun remove(e: Excluded) {
        Lists.unexclude(IgUser(e.id, e.username, e.fullName, e.pic, false))
        scope.launch {
            if (snackbar.showUndo(context.getString(R.string.exc_removed, e.username), context.getString(R.string.undo))) Lists.restore(e)
        }
    }

    if (adding) {
        AddExceptionDialog(
            onDismiss = { adding = false },
            onAdd = { username ->
                adding = false
                Lists.excludeUsername(username)
                scope.launch { snackbar.showSnackbar(context.getString(R.string.exc_added, username)) }
            },
        )
    }

    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TabPage(stringResource(R.string.tab_exceptions), PaddingValues(bottom = bottom + 72.dp)) {
            item {
                Text(stringResource(R.string.exc_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
            }
            if (rows.isEmpty()) {
                item {
                    Text(
                        if (excluded.isEmpty()) stringResource(R.string.exc_empty) else stringResource(R.string.search_empty, query.trim()),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        rows.forEachIndexed { i, e ->
                            ExceptionRow(e, groupShape(i, rows.size), onRemove = { remove(e) })
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { adding = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = bottom + 16.dp),
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.exc_add))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 72.dp))
    }
}

@Composable
private fun ExceptionRow(e: Excluded, shape: Shape, onRemove: () -> Unit) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 64.dp).padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(e.username, pic = e.pic)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("@${e.username}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val added = stringResource(R.string.exc_added_on, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(e.addedAt)))
                Text(
                    if (e.fullName.isNotBlank()) "${e.fullName} · $added" else added,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, stringResource(R.string.unexclude)) }
        }
    }
}

@Composable
private fun AddExceptionDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    val username = cleanUsername(input)
    val valid = isValidUsername(username)
    val showError = input.isNotBlank() && !valid
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.exc_add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.exc_add_body))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(stringResource(R.string.user_or_link)) },
                    prefix = { Text("@") },
                    singleLine = true,
                    isError = showError,
                    supportingText = { if (showError) Text(stringResource(R.string.invalid_username)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(username) }, enabled = valid) { Text(stringResource(R.string.exc_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
