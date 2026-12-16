package dev.pambudi.imud

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pambudi.imud.data.Prefs
import dev.pambudi.imud.engine.Notifier
import dev.pambudi.imud.ui.AppRoot
import dev.pambudi.imud.ui.theme.ImudTheme

class MainActivity : ComponentActivity() {
    private var openRequest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Prefs.init(this)
        if (savedInstanceState == null) openRequest = intent?.getStringExtra(Notifier.EXTRA_OPEN)
        setContent {
            val settings by Prefs.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            ImudTheme(dark = dark, dynamic = settings.dynamicColor) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                AppRoot(
                    onLoggedIn = { Toast.makeText(this, R.string.login_success, Toast.LENGTH_SHORT).show() },
                    openRequest = openRequest,
                    onOpenHandled = {
                        openRequest = null
                        intent?.removeExtra(Notifier.EXTRA_OPEN)
                    },
                )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openRequest = intent.getStringExtra(Notifier.EXTRA_OPEN)
    }
}
