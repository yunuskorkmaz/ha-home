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
import dev.yunuskorkmaz.evtile.mobile.datalayer.DataLayerConfigSender
import dev.yunuskorkmaz.evtile.mobile.datalayer.SendToWatchSection
import dev.yunuskorkmaz.evtile.mobile.datalayer.SendToWatchViewModel
import dev.yunuskorkmaz.evtile.mobile.ui.theme.EvTileTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EvTileApp
        setContent {
            EvTileTheme {
                // Diğer ekranlar (entity seçici, düzen editörü) sonraki adımlarda
                // eklenene kadar tek ekran bağlantı ekranı. "Saate gönder" 8. adımda
                // düzen editörüne taşınacak.
                ConnectionScreen(
                    viewModel = viewModel(
                        factory = viewModelFactory {
                            initializer {
                                ConnectionViewModel(app.connectionRepository, HaAddressChecker(app.httpClient))
                            }
                        },
                    ),
                    footer = {
                        SendToWatchSection(
                            viewModel = viewModel(
                                factory = viewModelFactory {
                                    initializer {
                                        SendToWatchViewModel(
                                            app.connectionRepository,
                                            DataLayerConfigSender(app),
                                        )
                                    }
                                },
                            ),
                        )
                    },
                )
            }
        }
    }
}
