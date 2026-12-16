package dev.pambudi.imud

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.pambudi.imud.engine.Session
import dev.pambudi.imud.ui.FetchTestScreen
import dev.pambudi.imud.ui.HomeScreen
import dev.pambudi.imud.ui.LoginScreen
import dev.pambudi.imud.ui.theme.ImudTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ImudTheme {
                var screen by rememberSaveable { mutableStateOf("home") }
                var loggedIn by rememberSaveable { mutableStateOf(Session.isLoggedIn()) }
                when (screen) {
                    "login" -> LoginScreen(
                        onLoggedIn = {
                            loggedIn = true
                            screen = "home"
                            Toast.makeText(this, R.string.login_success, Toast.LENGTH_SHORT).show()
                        },
                        onClose = { screen = "home" },
                    )
                    "fetch" -> FetchTestScreen(onClose = { screen = "home" })
                    else -> HomeScreen(
                        loggedIn = loggedIn,
                        userId = if (loggedIn) Session.userId() else null,
                        onLogin = { screen = "login" },
                        onFetchTest = { screen = "fetch" },
                        onLogout = {
                            Session.logout()
                            loggedIn = false
                        },
                    )
                }
            }
        }
    }
}
