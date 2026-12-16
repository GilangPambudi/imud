package dev.pambudi.imud.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.pambudi.imud.R
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

enum class MainTab(@StringRes val label: Int, val selected: ImageVector, val icon: ImageVector) {
    HOME(R.string.tab_home, Icons.Filled.Home, Icons.Outlined.Home),
    HISTORY(R.string.tab_history, Icons.Filled.History, Icons.Outlined.History),
    EXCEPTIONS(R.string.tab_exceptions, Icons.Filled.PersonOff, Icons.Outlined.PersonOff),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
}

@Composable
fun PillNavBar(
    tabs: List<MainTab>,
    pagePosition: Float,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
) {
    val slots = remember(tabs) { mutableStateMapOf<Int, Rect>() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val position = pagePosition.coerceIn(0f, tabs.lastIndex.coerceAtLeast(0).toFloat())
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(68.dp),
            shape = CircleShape,
            color = colors.surfaceContainer,
            tonalElevation = 4.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f)),
        ) {
            Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
                val from = slots[floor(position).toInt()]
                val to = slots[ceil(position).toInt()]
                if (from != null && to != null) {
                    val rect = lerp(from, to, position - floor(position))
                    Box(
                        Modifier
                            .offset { IntOffset((rect.left - origin.x).roundToInt(), (rect.top - origin.y).roundToInt()) }
                            .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.18f)),
                    )
                }
                Row(
                    Modifier.fillMaxSize().padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val selected = index == position.roundToInt()
                        val tint = if (selected) colors.primary else colors.onSurfaceVariant
                        val label = stringResource(tab.label)
                        val interaction = remember { MutableInteractionSource() }
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .onGloballyPositioned { slots[index] = it.boundsInRoot() }
                                .clip(CircleShape)
                                .clickable(interactionSource = interaction, indication = ripple(bounded = true), onClick = { onSelect(index) }),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                        ) {
                            Icon(if (selected) tab.selected else tab.icon, contentDescription = label, tint = tint, modifier = Modifier.size(if (showLabels) 22.dp else 24.dp))
                            if (showLabels) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                    color = tint,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClassicNavBar(tabs: List<MainTab>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    NavigationBar(modifier) {
        tabs.forEachIndexed { index, tab ->
            val on = index == selected
            NavigationBarItem(
                selected = on,
                onClick = { onSelect(index) },
                icon = { Icon(if (on) tab.selected else tab.icon, null) },
                label = { Text(stringResource(tab.label), maxLines = 1) },
            )
        }
    }
}

fun orderedTabs(order: List<String>): List<MainTab> {
    val saved = order.mapNotNull { name -> MainTab.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } }.distinct()
    return saved + MainTab.entries.filterNot { it in saved }
}
