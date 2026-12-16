@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pambudi.imud.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.Settings
import dev.pambudi.imud.engine.Scheduler
import dev.pambudi.imud.ui.theme.LocalStatusColors
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val PRESET_TIMES = listOf("07:00", "09:00", "12:00", "21:00")

fun changeSchedule(context: Context, change: (Settings) -> Settings) {
    Prefs.update(change)
    Scheduler.arm(context)
}

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales.get(0) ?: Locale.getDefault()

@Composable
fun scheduleLine(settings: Settings): String {
    val next = Scheduler.nextAt(settings) ?: return stringResource(R.string.schedule_off)
    val at = next.format(DateTimeFormatter.ofPattern("EEEE, d MMM HH:mm", locale()))
    return stringResource(R.string.schedule_next, at)
}

@Composable
fun ScheduleCard() {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val batteryOk = remember(tick) { Scheduler.isIgnoringBatteryOptimizations(context) }
    var open by remember { mutableStateOf(false) }
    val warn = LocalStatusColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = { open = true },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Schedule, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Text(scheduleLine(settings), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, modifier = Modifier.size(18.dp))
            }
        }
        if (settings.scheduleMode != "off" && !batteryOk) {
            Surface(
                onClick = { Scheduler.requestBatteryExemption(context) },
                shape = RoundedCornerShape(20.dp),
                color = warn.warnContainer,
                contentColor = warn.onWarnContainer,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.BatteryAlert, null, modifier = Modifier.size(22.dp))
                    Text(stringResource(R.string.battery_warn), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.battery_fix), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (open) ScheduleSheet(onDismiss = { open = false })
}

@Composable
fun ScheduleSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var picking by remember { mutableStateOf(false) }
    val loc = locale()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.schedule), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.schedule_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val modes = listOf("off" to R.string.schedule_mode_off, "daily" to R.string.schedule_daily, "weekly" to R.string.schedule_weekly)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                modes.forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = settings.scheduleMode == value,
                        onClick = { changeSchedule(context) { it.copy(scheduleMode = value) } },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                    ) { Text(stringResource(label), maxLines = 1) }
                }
            }
            if (settings.scheduleMode == "weekly") {
                Text(stringResource(R.string.schedule_day), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { day ->
                        Choice(
                            label = day.getDisplayName(TextStyle.SHORT, loc).take(3),
                            selected = settings.scheduleDay == day.value,
                            strong = true,
                            onClick = { changeSchedule(context) { it.copy(scheduleDay = day.value) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (settings.scheduleMode != "off") {
                Text(stringResource(R.string.schedule_time), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
                val custom = settings.scheduleTime !in PRESET_TIMES
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PRESET_TIMES.forEach { t ->
                        Choice(
                            label = t,
                            selected = settings.scheduleTime == t,
                            onClick = { changeSchedule(context) { it.copy(scheduleTime = t) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Choice(
                        label = if (custom) settings.scheduleTime else stringResource(R.string.schedule_other_time),
                        selected = custom,
                        onClick = { picking = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.Schedule, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text(scheduleLine(settings), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.schedule_done)) }
        }
    }

    if (picking) {
        val m = Scheduler.minutes(settings.scheduleTime)
        val state = rememberTimePickerState(m / 60, m % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = false },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val t = String.format(Locale.ROOT, "%02d:%02d", state.hour, state.minute)
                    changeSchedule(context) { it.copy(scheduleTime = t) }
                    picking = false
                }) { Text(stringResource(R.string.schedule_done)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, strong: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val bg = when {
        !selected -> colors.surfaceContainerLow
        strong -> colors.primary
        else -> colors.secondaryContainer
    }
    val fg = when {
        !selected -> colors.onSurface
        strong -> colors.onPrimary
        else -> colors.onSecondaryContainer
    }
    Surface(
        onClick = onClick,
        selected = selected,
        shape = RoundedCornerShape(if (strong) 22.dp else 12.dp),
        color = bg,
        contentColor = fg,
        border = if (selected) null else BorderStroke(1.dp, colors.outline),
        modifier = modifier.height(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
