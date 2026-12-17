package dev.pambudi.imud.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.data.Accounts
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.engine.Notifier
import dev.pambudi.imud.engine.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val HIDE_SCROLL_THRESHOLD = 6f

@Composable
fun AppRoot(onLoggedIn: () -> Unit, openRequest: String? = null, onOpenHandled: () -> Unit = {}) {
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf("tabs") }
    var resultId by rememberSaveable { mutableStateOf(0L) }
    var logFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var logBack by rememberSaveable { mutableStateOf("tabs") }
    var loggedIn by rememberSaveable { mutableStateOf(Session.isLoggedIn()) }
    var onboardingStep by rememberSaveable { mutableIntStateOf(if (loggedIn) 1 else 0) }
    val userId = if (loggedIn) Session.userId() else null
    val tabs = remember(settings.tabOrder) { orderedTabs(settings.tabOrder) }
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    val openResult: (Long) -> Unit = { resultId = it; screen = "result" }

    LaunchedEffect(userId) {
        val id = userId ?: return@LaunchedEffect
        withContext(Dispatchers.IO) { runCatching { Accounts.activate(id) } }
    }

    LaunchedEffect(openRequest) {
        val req = openRequest ?: return@LaunchedEffect
        when {
            req == Notifier.OPEN_LOGIN -> screen = "login"
            req.startsWith(Notifier.OPEN_RESULT) -> req.removePrefix(Notifier.OPEN_RESULT).toLongOrNull()?.let(openResult)
        }
        onOpenHandled()
    }

    var navHidden by remember { mutableStateOf(false) }
    val autoHide by rememberUpdatedState(settings.navAutoHide)
    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (autoHide) {
                    if (available.y < -HIDE_SCROLL_THRESHOLD) navHidden = true
                    if (available.y > HIDE_SCROLL_THRESHOLD) navHidden = false
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(pager.currentPage) { navHidden = false }
    val hide by animateFloatAsState(
        targetValue = if (settings.navAutoHide && navHidden) 1f else 0f,
        animationSpec = tween(200, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)),
        label = "nav_hide",
    )
    var barHeight by remember { mutableIntStateOf(0) }

    when {
        screen == "login" -> LoginScreen(
            onLoggedIn = {
                loggedIn = true
                screen = "tabs"
                if (onboardingStep == 0) onboardingStep = 1
                onLoggedIn()
            },
            onClose = { screen = "tabs" },
        )
        screen == "fetch" -> FetchTestScreen(onClose = { screen = "tabs" })
        screen == "scroll" -> ScrollScreen(
            onBack = { screen = "tabs" },
            onOpenLog = {
                logFilter = "scroll"
                logBack = "scroll"
                screen = "log"
            },
            onOpenResult = openResult,
        )
        screen == "result" -> ResultScreen(
            resultId,
            onBack = { screen = "tabs" },
            onOpenLog = {
                logFilter = "snap#$resultId"
                logBack = "result"
                screen = "log"
            },
        )
        screen == "log" -> LogScreen(logFilter, onBack = { screen = logBack })
        !settings.onboardingDone -> OnboardingScreen(
            step = onboardingStep,
            loggedIn = loggedIn,
            onStep = { onboardingStep = it },
            onLogin = { screen = "login" },
            onDone = { Prefs.update { it.copy(onboardingDone = true) } },
        )
        else -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            val bottom = PaddingValues(bottom = 96.dp)
            HorizontalPager(
                pager,
                Modifier.fillMaxSize().nestedScroll(hideOnScroll),
                beyondViewportPageCount = 1,
                key = { tabs[it].name },
            ) { page ->
                when (tabs[page]) {
                    MainTab.HOME -> HomeScreen(loggedIn, userId, onLogin = { screen = "login" }, onOpenResult = openResult, contentPadding = bottom)
                    MainTab.HISTORY -> HistoryScreen(onOpenResult = openResult, contentPadding = bottom)
                    MainTab.EXCEPTIONS -> ExceptionsScreen(contentPadding = bottom)
                    MainTab.SETTINGS -> SettingsScreen(
                        loggedIn = loggedIn,
                        userId = userId,
                        onLogin = { screen = "login" },
                        onLogout = {
                            Session.logout()
                            loggedIn = false
                        },
                        onFetchTest = { screen = "fetch" },
                        onScroll = { screen = "scroll" },
                        onOpenLog = {
                            logFilter = null
                            logBack = "tabs"
                            screen = "log"
                        },
                        contentPadding = bottom,
                    )
                }
            }
            val barModifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { barHeight = it.height }
                .offset { IntOffset(0, (barHeight * hide).roundToInt()) }
            val onSelect: (Int) -> Unit = { scope.launch { pager.animateScrollToPage(it) } }
            val position = pager.currentPage + pager.currentPageOffsetFraction
            if (settings.navStyle == "classic") {
                ClassicNavBar(tabs = tabs, selected = position.roundToInt(), onSelect = onSelect, modifier = barModifier)
            } else {
                PillNavBar(
                    tabs = tabs,
                    pagePosition = position,
                    onSelect = onSelect,
                    modifier = barModifier,
                    showLabels = settings.navStyle != "pill",
                )
            }
        }
    }
}
