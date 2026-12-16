package dev.pambudi.imud.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.pambudi.imud.engine.Session
import kotlinx.coroutines.launch

@Composable
fun AppRoot(onLoggedIn: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf("tabs") }
    var resultId by rememberSaveable { mutableStateOf(0L) }
    var loggedIn by rememberSaveable { mutableStateOf(Session.isLoggedIn()) }
    val userId = if (loggedIn) Session.userId() else null
    val tabs = MainTab.entries
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    val openResult: (Long) -> Unit = { resultId = it; screen = "result" }

    when (screen) {
        "login" -> LoginScreen(
            onLoggedIn = {
                loggedIn = true
                screen = "tabs"
                onLoggedIn()
            },
            onClose = { screen = "tabs" },
        )
        "fetch" -> FetchTestScreen(onClose = { screen = "tabs" })
        "result" -> ResultScreen(resultId, onBack = { screen = "tabs" })
        else -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            val bottom = PaddingValues(bottom = 96.dp)
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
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
                        contentPadding = bottom,
                    )
                }
            }
            PillNavBar(
                tabs = tabs,
                pagePosition = pager.currentPage + pager.currentPageOffsetFraction,
                onSelect = { scope.launch { pager.animateScrollToPage(it) } },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
