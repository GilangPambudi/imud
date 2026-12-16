package dev.pambudi.imud.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.pambudi.imud.R
import dev.pambudi.imud.engine.Scheduler

fun hasNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

@Composable
fun OnboardingScreen(step: Int, loggedIn: Boolean, onStep: (Int) -> Unit, onLogin: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var askedBattery by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        tick++
        if (step == 2 && askedBattery && Scheduler.isIgnoringBatteryOptimizations(context)) onDone()
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        tick++
        onStep(2)
    }
    val notifOk = remember(tick) { hasNotificationPermission(context) }
    val batteryOk = remember(tick) { Scheduler.isIgnoringBatteryOptimizations(context) }

    val title: String
    val desc: String
    val done: Boolean
    val icon: ImageVector?
    when (step) {
        0 -> {
            title = stringResource(R.string.login_title_long)
            desc = stringResource(R.string.login_desc)
            done = loggedIn
            icon = null
        }
        1 -> {
            title = stringResource(R.string.ob_notif_title)
            desc = stringResource(R.string.ob_notif_desc)
            done = notifOk
            icon = Icons.Filled.Notifications
        }
        else -> {
            title = stringResource(R.string.ob_battery_title)
            desc = stringResource(R.string.ob_battery_desc)
            done = batteryOk
            icon = Icons.Filled.BatteryChargingFull
        }
    }
    val next = { if (step < 2) onStep(step + 1) else onDone() }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            repeat(3) { i ->
                val w by animateDpAsState(if (i == step) 24.dp else 8.dp, label = "dot")
                Box(
                    Modifier
                        .width(w)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (i == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            if (icon == null) {
                Image(painterResource(R.drawable.ic_logo), null, Modifier.size(96.dp))
            } else {
                Box(
                    Modifier.size(112.dp).clip(RoundedCornerShape(32.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(64.dp))
                }
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                desc,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
        }
        when {
            step == 0 && done -> Button(onClick = { onStep(1) }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.ob_next))
            }
            step == 0 -> Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text(stringResource(R.string.ob_sign_in))
            }
            done -> Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Icon(Icons.Filled.Check, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.ob_allowed))
            }
            else -> Button(
                onClick = {
                    if (step == 1) {
                        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else onStep(2)
                    } else {
                        askedBattery = true
                        Scheduler.requestBatteryExemption(context)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(stringResource(R.string.ob_allow)) }
        }
        if (step == 0) {
            Spacer(Modifier.height(56.dp))
        } else {
            TextButton(onClick = next, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp)) {
                Text(
                    stringResource(
                        when {
                            !done -> R.string.ob_skip
                            step == 2 -> R.string.ob_finish
                            else -> R.string.ob_next
                        },
                    ),
                )
            }
        }
    }
}
