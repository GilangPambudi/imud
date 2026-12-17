@file:OptIn(ExperimentalMaterial3Api::class)

package dev.pambudi.imud.ui

import android.Manifest
import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.LocaleList
import android.provider.Settings as AndroidSettings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.R
import dev.pambudi.imud.data.Accounts
import dev.pambudi.imud.data.Db
import dev.pambudi.imud.data.IgAccount
import dev.pambudi.imud.data.OwnerData
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.engine.SnapshotService
import dev.pambudi.imud.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    loggedIn: Boolean,
    userId: String?,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onFetchTest: () -> Unit,
    onScroll: () -> Unit,
    onOpenLog: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val snapshots by Db.snapshots.collectAsStateWithLifecycle()
    val live by SnapshotService.live.collectAsStateWithLifecycle()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val notifOk = remember(tick) { hasNotificationPermission(context) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        tick++
        if (!granted) openNotificationSettings(context)
    }
    var owners by remember { mutableStateOf<List<OwnerData>>(emptyList()) }
    LaunchedEffect(snapshots) { owners = withContext(Dispatchers.IO) { Accounts.owners() } }

    var sheet by remember { mutableStateOf<String?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    var deleteOwner by remember { mutableStateOf<OwnerData?>(null) }
    val username = Prefs.username(userId) ?: userId.orEmpty()

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
    ) {
        item {
            Text(
                stringResource(R.string.tab_settings),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        item {
            SettingsGroup(
                stringResource(R.string.s_account),
                buildList<@Composable () -> Unit> {
                    add {
                        LinkRow(
                            stringResource(R.string.settings_account),
                            if (loggedIn) "@$username" else stringResource(R.string.not_signed_in),
                            onClick = { sheet = "account" },
                        )
                    }
                },
            )
        }
        item {
            SettingsGroup(
                stringResource(R.string.s_snapshots),
                buildList<@Composable () -> Unit> {
                    add { LinkRow(stringResource(R.string.schedule), scheduleLine(settings), onClick = { sheet = "schedule" }) }
                    add {
                        SwitchRow(
                            stringResource(R.string.notif_changes),
                            stringResource(if (notifOk) R.string.notif_changes_sub else R.string.notif_off),
                            settings.notifyChanges,
                        ) { on -> Prefs.update { it.copy(notifyChanges = on) } }
                    }
                    if (!notifOk) {
                        add {
                            LinkRow(
                                stringResource(R.string.allow_notifications),
                                stringResource(R.string.notif_off),
                                trailing = stringResource(R.string.ob_allow),
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    else openNotificationSettings(context)
                                },
                            )
                        }
                    }
                },
            )
        }
        item {
            SettingsGroup(
                stringResource(R.string.s_fetch),
                buildList<@Composable () -> Unit> {
                    add {
                        LinkRow(
                            stringResource(R.string.fs_title),
                            fetchSummary(context, settings),
                            enabled = live == null,
                            onClick = { sheet = "fetch" },
                        )
                    }
                    add { LinkRow(stringResource(R.string.sc_title), stringResource(R.string.sc_row_sub), onClick = onScroll) }
                    add { LinkRow(stringResource(R.string.log_title), stringResource(R.string.log_sub), onClick = onOpenLog) }
                    add { LinkRow(stringResource(R.string.fetch_test), stringResource(R.string.fetch_test_sub), onClick = onFetchTest) }
                },
            )
        }
        item {
            SettingsGroup(
                stringResource(R.string.s_look),
                buildList<@Composable () -> Unit> {
                    add {
                        SegRow(
                            stringResource(R.string.theme),
                            listOf(
                                "light" to stringResource(R.string.theme_light),
                                "dark" to stringResource(R.string.theme_dark),
                                "system" to stringResource(R.string.theme_system),
                            ),
                            settings.theme,
                        ) { v -> Prefs.update { it.copy(theme = v) } }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add {
                            SwitchRow(stringResource(R.string.dynamic_color), stringResource(R.string.dynamic_color_sub), settings.dynamicColor) { on ->
                                Prefs.update { it.copy(dynamicColor = on) }
                            }
                        }
                    }
                    add {
                        SegRow(
                            stringResource(R.string.nav_style),
                            listOf(
                                "classic" to stringResource(R.string.nav_classic),
                                "pill" to stringResource(R.string.nav_pill),
                                "pill_label" to stringResource(R.string.nav_pill_label),
                            ),
                            settings.navStyle,
                        ) { v -> Prefs.update { it.copy(navStyle = v) } }
                    }
                    add {
                        SwitchRow(stringResource(R.string.nav_autohide), stringResource(R.string.nav_autohide_sub), settings.navAutoHide) { on ->
                            Prefs.update { it.copy(navAutoHide = on) }
                        }
                    }
                    add {
                        val names = orderedTabs(settings.tabOrder).map { stringResource(it.label) }
                        LinkRow(stringResource(R.string.tab_order), names.joinToString(", "), onClick = { sheet = "tabs" })
                    }
                    if (Build.VERSION.SDK_INT >= 33) {
                        add { LanguageRow(context) }
                    }
                },
            )
        }
        item {
            SettingsGroup(
                stringResource(R.string.s_data),
                buildList<@Composable () -> Unit> {
                    if (owners.isEmpty()) {
                        add { LinkRow(stringResource(R.string.s_data), stringResource(R.string.data_empty), enabled = false) }
                    }
                    owners.forEach { o ->
                        add {
                            LinkRow(
                                stringResource(R.string.data_for, Prefs.username(o.ownerId) ?: o.ownerId),
                                pluralStringResource(R.plurals.data_size, o.snapshots, o.snapshots, Formatter.formatShortFileSize(context, o.bytes)),
                                trailing = stringResource(R.string.delete),
                                enabled = live == null,
                                onClick = { deleteOwner = o },
                            )
                        }
                    }
                },
            )
        }
        item {
            SettingsGroup(
                stringResource(R.string.s_about),
                buildList<@Composable () -> Unit> {
                    add { UpdateRow() }
                    add {
                        LinkRow(
                            stringResource(R.string.github),
                            stringResource(R.string.licence),
                            trailing = stringResource(R.string.open),
                            onClick = { openUrl(context, Updater.REPO_URL) },
                        )
                    }
                },
            )
        }
    }

    when (sheet) {
        "schedule" -> ScheduleSheet(onDismiss = { sheet = null })
        "fetch" -> FetchSettingsSheet(onDismiss = { sheet = null })
        "tabs" -> TabOrderSheet(settings.tabOrder, onDismiss = { sheet = null })
        "account" -> AccountSheet(
            loggedIn = loggedIn,
            userId = userId,
            username = username,
            onSwitch = {
                sheet = null
                val current = userId
                scope.launch {
                    if (current != null) withContext(Dispatchers.IO) { Accounts.signOut(current, false) }
                    if (loggedIn) onLogout()
                    onLogin()
                }
            },
            onLogout = {
                sheet = null
                confirmLogout = true
            },
            onDismiss = { sheet = null },
        )
    }

    if (confirmLogout && userId != null) {
        var alsoDelete by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.logout_title, username)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.logout_body))
                    Row(
                        Modifier.fillMaxWidth().clickable { alsoDelete = !alsoDelete },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = alsoDelete, onCheckedChange = { alsoDelete = it })
                        Text(stringResource(R.string.logout_delete))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    val delete = alsoDelete
                    scope.launch {
                        withContext(Dispatchers.IO) { Accounts.signOut(userId, delete) }
                        onLogout()
                    }
                }) { Text(stringResource(R.string.logout)) }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    deleteOwner?.let { o ->
        AlertDialog(
            onDismissRequest = { deleteOwner = null },
            title = { Text(stringResource(R.string.del_all_title, Prefs.username(o.ownerId) ?: o.ownerId)) },
            text = { Text(pluralStringResource(R.plurals.del_all_body, o.snapshots, o.snapshots)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteOwner = null
                    scope.launch { withContext(Dispatchers.IO) { Accounts.deleteSnapshots(o.ownerId) } }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteOwner = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

internal fun rowShape(index: Int, count: Int): Shape = when {
    count == 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(24.dp, 24.dp, 6.dp, 6.dp)
    index == count - 1 -> RoundedCornerShape(6.dp, 6.dp, 24.dp, 24.dp)
    else -> RoundedCornerShape(6.dp)
}

@Composable
private fun SettingsGroup(title: String, rows: List<@Composable () -> Unit>) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 6.dp),
        )
        rows.forEachIndexed { i, row ->
            Surface(shape = rowShape(i, rows.size), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                row()
            }
        }
    }
}

@Composable
internal fun LinkRow(
    title: String,
    subtitle: String? = null,
    trailing: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    extra: @Composable () -> Unit = {},
) {
    val alpha = if (enabled) 1f else 0.5f
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                    )
                }
            }
            if (trailing != null) {
                Text(
                    trailing,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = alpha),
                )
            }
        }
        extra()
    }
}

@Composable
internal fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
internal fun SegRow(title: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (value, label) ->
                SegmentedButton(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(label, maxLines = 1) }
            }
        }
    }
}

@RequiresApi(33)
private fun appLanguage(context: Context): String {
    val tags = context.getSystemService(LocaleManager::class.java)?.applicationLocales?.toLanguageTags().orEmpty()
    val lang = tags.ifEmpty { context.resources.configuration.locales.get(0).language }
    return if (lang.startsWith("id") || lang.startsWith("in")) "id" else "en"
}

@RequiresApi(33)
@Composable
private fun LanguageRow(context: Context) {
    var current by remember { mutableStateOf(appLanguage(context)) }
    SegRow(
        stringResource(R.string.language),
        listOf("en" to stringResource(R.string.lang_en), "id" to stringResource(R.string.lang_id)),
        current,
    ) { tag ->
        current = tag
        context.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(tag)
    }
}

@Composable
private fun TabOrderSheet(order: List<String>, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tabs = orderedTabs(order)
    fun move(from: Int, to: Int) {
        val names = tabs.map { it.name.lowercase() }.toMutableList()
        names.add(to, names.removeAt(from))
        Prefs.update { it.copy(tabOrder = names) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.tab_order), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.tab_order_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
            )
            tabs.forEachIndexed { i, tab ->
                Surface(shape = rowShape(i, tabs.size), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(tab.icon, null)
                        Text(stringResource(tab.label), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { move(i, i - 1) }, enabled = i > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.move_up))
                        }
                        IconButton(onClick = { move(i, i + 1) }, enabled = i < tabs.lastIndex) {
                            Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.move_down))
                        }
                    }
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 18.dp).height(52.dp)) {
                Text(stringResource(R.string.schedule_done))
            }
        }
    }
}

@Composable
private fun AccountSheet(
    loggedIn: Boolean,
    userId: String?,
    username: String,
    onSwitch: () -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var accounts by remember { mutableStateOf<List<IgAccount>>(emptyList()) }
    LaunchedEffect(Unit) { accounts = withContext(Dispatchers.IO) { Accounts.list() } }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.settings_account),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            accounts.forEachIndexed { i, a ->
                val on = loggedIn && a.id == userId
                Surface(
                    onClick = { if (!on) onSwitch() },
                    shape = rowShape(i, accounts.size),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Avatar(a.username, 40.dp)
                        Column(Modifier.weight(1f)) {
                            Text("@${a.username}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (on) stringResource(R.string.account_active) else stringResource(R.string.last_login, fmtDate(a.lastLoginAt)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        RadioButton(selected = on, onClick = null)
                    }
                }
            }
            FilledTonalButton(onClick = onSwitch, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp)) {
                Icon(Icons.Filled.PersonAdd, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_account))
            }
            if (loggedIn) {
                TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(52.dp)) {
                    Icon(Icons.AutoMirrored.Filled.Logout, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.logout_named, username), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun openNotificationSettings(context: Context) {
    val intent = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
