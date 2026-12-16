package dev.pambudi.imud.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Snapshot
import kotlinx.coroutines.withTimeoutOrNull

fun groupShape(index: Int, size: Int): RoundedCornerShape = when {
    size == 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(24.dp, 24.dp, 6.dp, 6.dp)
    index == size - 1 -> RoundedCornerShape(6.dp, 6.dp, 24.dp, 24.dp)
    else -> RoundedCornerShape(6.dp)
}

suspend fun SnackbarHostState.showUndo(message: String, undoLabel: String): Boolean =
    withTimeoutOrNull(5_000L) {
        showSnackbar(message, actionLabel = undoLabel, duration = SnackbarDuration.Indefinite)
    } == SnackbarResult.ActionPerformed

@Composable
fun DeleteSnapshotDialog(snapshot: Snapshot, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_title)) },
        text = { Text(stringResource(R.string.delete_body, fmtDate(snapshot.createdAt))) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.snapshot_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
