package dev.yunuskorkmaz.evtile.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.yunuskorkmaz.evtile.mobile.ui.theme.EvTileTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EvTileApp
        setContent {
            EvTileTheme {
                AppNavigation(app)
            }
        }
    }
}
