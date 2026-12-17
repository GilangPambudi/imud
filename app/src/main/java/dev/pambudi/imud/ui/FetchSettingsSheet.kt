@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pambudi.imud.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.data.Settings

/** One line for the Settings row: what the fetch is set to right now. */
fun fetchSummary(context: Context, s: Settings): String {
    val engine = context.getString(
        when (s.fetchEngine) {
            "native" -> R.string.fs_engine_native
            "app" -> R.string.fs_engine_app
            else -> R.string.fs_engine_webview
        },
    )
    val speed = context.getString(
        when (s.fetchSpeed) {
            "slow" -> R.string.fs_speed_slow
            "fast" -> R.string.fs_speed_fast
            else -> R.string.fs_speed_normal
        },
    )
    val cap = if (s.hourlyCap > 0) "≤${s.hourlyCap}/h" else "∞/h"
    return "$engine · $speed · ${s.pageSize}/page · $cap"
}

@Composable
private fun Group(title: String, hint: String?, rows: List<@Composable () -> Unit>) {
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 4.dp),
        )
        if (hint != null) {
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
        }
        rows.forEachIndexed { i, row ->
            Surface(shape = rowShape(i, rows.size), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                row()
            }
        }
    }
}

@Composable
fun FetchSettingsSheet(onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val s by Prefs.settings.collectAsStateWithLifecycle()
    fun set(change: (Settings) -> Settings) = Prefs.update(change)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Text(stringResource(R.string.fs_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.fs_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Group(
                stringResource(R.string.fs_g_method),
                stringResource(R.string.fs_g_method_hint),
                listOf<@Composable () -> Unit>(
                    {
                        Column {
                        SegRow(
                            stringResource(R.string.fs_engine),
                            listOf(
                                "webview" to stringResource(R.string.fs_engine_webview),
                                "native" to stringResource(R.string.fs_engine_native),
                                "app" to stringResource(R.string.fs_engine_app),
                            ),
                            s.fetchEngine,
                        ) { v -> set { it.copy(fetchEngine = v) } }
                        if (s.fetchEngine == "app") {
                            Text(
                                stringResource(R.string.fs_engine_app_warn),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            )
                        }
                        }
                    },
                    {
                        SegRow(
                            stringResource(R.string.fs_profile),
                            listOf(
                                "auto" to stringResource(R.string.fs_profile_auto),
                                "api" to stringResource(R.string.fs_profile_api),
                                "html" to stringResource(R.string.fs_profile_html),
                            ),
                            s.profileSource,
                        ) { v -> set { it.copy(profileSource = v) } }
                    },
                    {
                        SwitchRow(stringResource(R.string.fs_gap), stringResource(R.string.fs_gap_sub), s.gapSearch) { on ->
                            set { it.copy(gapSearch = on) }
                        }
                    },
                    {
                        SegRow(
                            stringResource(R.string.fs_depth),
                            listOf(
                                "save" to stringResource(R.string.fs_depth_save),
                                "normal" to stringResource(R.string.fs_depth_normal),
                                "deep" to stringResource(R.string.fs_depth_deep),
                            ),
                            s.searchDepth,
                        ) { v -> set { it.copy(searchDepth = v) } }
                    },
                ),
            )

            Group(
                stringResource(R.string.fs_g_pace),
                stringResource(R.string.fs_g_pace_hint),
                listOf<@Composable () -> Unit>(
                    {
                        SegRow(
                            stringResource(R.string.fs_speed),
                            listOf(
                                "slow" to stringResource(R.string.fs_speed_slow),
                                "normal" to stringResource(R.string.fs_speed_normal),
                                "fast" to stringResource(R.string.fs_speed_fast),
                            ),
                            s.fetchSpeed,
                        ) { v -> set { it.copy(fetchSpeed = v) } }
                    },
                    {
                        SegRow(stringResource(R.string.fs_page), listOf("12" to "12", "25" to "25", "50" to "50"), s.pageSize.toString()) { v ->
                            set { it.copy(pageSize = v.toInt()) }
                        }
                    },
                    {
                        SwitchRow(stringResource(R.string.fs_adaptive), stringResource(R.string.fs_adaptive_sub), s.adaptivePace) { on ->
                            set { it.copy(adaptivePace = on) }
                        }
                    },
                    {
                        SegRow(stringResource(R.string.fs_rest), listOf("72" to "72 s", "180" to "3 min", "300" to "5 min"), s.restSec.toString()) { v ->
                            set { it.copy(restSec = v.toInt()) }
                        }
                    },
                    {
                        SegRow(stringResource(R.string.fs_max_rests), listOf("3" to "3×", "5" to "5×", "8" to "8×"), s.maxRests.toString()) { v ->
                            set { it.copy(maxRests = v.toInt()) }
                        }
                    },
                ),
            )

            Group(
                stringResource(R.string.fs_g_resilience),
                stringResource(R.string.fs_g_resilience_hint),
                listOf<@Composable () -> Unit>(
                    {
                        SegRow(stringResource(R.string.fs_timeout), listOf("15" to "15 s", "30" to "30 s", "60" to "60 s"), s.requestTimeoutSec.toString()) { v ->
                            set { it.copy(requestTimeoutSec = v.toInt()) }
                        }
                    },
                    {
                        SegRow(stringResource(R.string.fs_retries), listOf("3" to "3×", "6" to "6×", "10" to "10×"), s.maxRetries.toString()) { v ->
                            set { it.copy(maxRetries = v.toInt()) }
                        }
                    },
                    {
                        SegRow(stringResource(R.string.fs_offline), listOf("5" to "5 min", "15" to "15 min", "30" to "30 min"), s.offlineWaitMin.toString()) { v ->
                            set { it.copy(offlineWaitMin = v.toInt()) }
                        }
                    },
                    {
                        SwitchRow(stringResource(R.string.fs_recover), stringResource(R.string.fs_recover_sub), s.autoRecover) { on ->
                            set { it.copy(autoRecover = on) }
                        }
                    },
                ),
            )

            Group(
                stringResource(R.string.fs_g_brake),
                stringResource(R.string.fs_g_brake_hint),
                listOf<@Composable () -> Unit>(
                    {
                        SegRow(
                            stringResource(R.string.fs_cap),
                            listOf("100" to "100", "200" to "200", "400" to "400", "0" to stringResource(R.string.fs_off)),
                            s.hourlyCap.toString(),
                        ) { v -> set { it.copy(hourlyCap = v.toInt()) } }
                    },
                    {
                        SegRow(
                            stringResource(R.string.fs_gap_between),
                            listOf("0" to stringResource(R.string.fs_off), "60" to "1 h", "360" to "6 h", "1440" to "24 h"),
                            s.snapshotGapMin.toString(),
                        ) { v -> set { it.copy(snapshotGapMin = v.toInt()) } }
                    },
                ),
            )

            Group(
                stringResource(R.string.fs_g_log),
                null,
                listOf<@Composable () -> Unit>(
                    {
                        SwitchRow(stringResource(R.string.fs_verbose), stringResource(R.string.fs_verbose_sub), s.verboseLog) { on ->
                            set { it.copy(verboseLog = on) }
                        }
                    },
                ),
            )

            TextButton(
                onClick = {
                    val d = Settings()
                    set {
                        it.copy(
                            fetchEngine = d.fetchEngine, profileSource = d.profileSource, fetchSpeed = d.fetchSpeed,
                            pageSize = d.pageSize, requestTimeoutSec = d.requestTimeoutSec, maxRetries = d.maxRetries,
                            offlineWaitMin = d.offlineWaitMin, restSec = d.restSec, maxRests = d.maxRests,
                            adaptivePace = d.adaptivePace, gapSearch = d.gapSearch, autoRecover = d.autoRecover,
                            verboseLog = d.verboseLog, searchDepth = d.searchDepth, hourlyCap = d.hourlyCap,
                            snapshotGapMin = d.snapshotGapMin,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) { Text(stringResource(R.string.fs_reset)) }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(52.dp)) {
                Text(stringResource(R.string.schedule_done))
            }
        }
    }
}
