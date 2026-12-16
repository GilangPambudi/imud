package dev.pambudi.imud

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.pambudi.imud.ui.HomeScreen
import dev.pambudi.imud.ui.theme.ImudTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ImudTheme {
                HomeScreen()
            }
        }
    }
}
