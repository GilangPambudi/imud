package dev.pambudi.imud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Snapshot
import dev.pambudi.imud.data.Status
import dev.pambudi.imud.ui.theme.LocalStatusColors
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

fun fmt(n: Int): String = NumberFormat.getIntegerInstance().format(n)

fun fmtDate(ms: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

@Composable
fun Avatar(name: String, size: Dp = 40.dp, pic: String = "") {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trimStart('@', '_', '.').take(1).uppercase().ifEmpty { "?" },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.4f).sp,
        )
        if (pic.isNotBlank()) {
            AsyncImage(model = pic, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
fun StatusBadge(snapshot: Snapshot) {
    val status = LocalStatusColors.current
    val colors = MaterialTheme.colorScheme
    val (bg, fg, text) = when {
        snapshot.status == Status.RUNNING -> Triple(colors.secondaryContainer, colors.onSecondaryContainer, stringResource(R.string.status_running))
        snapshot.status == Status.FAILED -> Triple(colors.errorContainer, colors.onErrorContainer, stringResource(R.string.status_failed))
        snapshot.status == Status.CANCELLED -> Triple(colors.surfaceVariant, colors.onSurfaceVariant, stringResource(R.string.status_cancelled))
        snapshot.complete -> Triple(status.goodContainer, status.onGoodContainer, stringResource(R.string.complete))
        else -> Triple(status.warnContainer, status.onWarnContainer, stringResource(R.string.missing_n, snapshot.missing))
    }
    Badge(text, bg, fg)
}

@Composable
fun Badge(text: String, bg: Color, fg: Color) {
    Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(8.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}
