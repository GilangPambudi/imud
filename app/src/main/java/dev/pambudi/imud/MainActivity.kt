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
import dev.pambudi.imud.ui.HomeScreen
import dev.pambudi.imud.ui.LoginScreen
import dev.pambudi.imud.ui.theme.ImudTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ImudTheme {
                var showLogin by rememberSaveable { mutableStateOf(false) }
                var loggedIn by rememberSaveable { mutableStateOf(Session.isLoggedIn()) }
                if (showLogin) {
                    LoginScreen(
                        onLoggedIn = {
                            loggedIn = true
                            showLogin = false
                            Toast.makeText(this, R.string.login_success, Toast.LENGTH_SHORT).show()
                        },
                        onClose = { showLogin = false },
                    )
                } else {
                    HomeScreen(
                        loggedIn = loggedIn,
                        userId = if (loggedIn) Session.userId() else null,
                        onLogin = { showLogin = true },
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
