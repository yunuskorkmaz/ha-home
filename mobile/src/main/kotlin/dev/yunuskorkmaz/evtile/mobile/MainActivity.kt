package dev.yunuskorkmaz.evtile.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionScreen
import dev.yunuskorkmaz.evtile.mobile.connection.ConnectionViewModel
import dev.yunuskorkmaz.evtile.mobile.connection.HaAddressChecker
import dev.yunuskorkmaz.evtile.mobile.ui.theme.EvTileTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EvTileApp
        setContent {
            EvTileTheme {
                // Diğer ekranlar (entity seçici, düzen editörü) sonraki adımlarda
                // eklenene kadar tek ekran bağlantı ekranı.
                ConnectionScreen(
                    viewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                ConnectionViewModel(app.connectionRepository, HaAddressChecker(app.httpClient))
                            }
                        },
                    ),
                )
            }
        }
    }
}
