package dev.pambudi.imud

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.pambudi.imud.ui.AppRoot
import dev.pambudi.imud.ui.theme.ImudTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ImudTheme {
                AppRoot(onLoggedIn = { Toast.makeText(this, R.string.login_success, Toast.LENGTH_SHORT).show() })
            }
        }
    }
}
