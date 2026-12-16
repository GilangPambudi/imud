package dev.pambudi.imud

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.pambudi.imud.engine.Notifier
import dev.pambudi.imud.ui.AppRoot
import dev.pambudi.imud.ui.theme.ImudTheme

class MainActivity : ComponentActivity() {
    private var openRequest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openRequest = intent?.getStringExtra(Notifier.EXTRA_OPEN)
        setContent {
            ImudTheme {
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openRequest = intent.getStringExtra(Notifier.EXTRA_OPEN)
    }
}
