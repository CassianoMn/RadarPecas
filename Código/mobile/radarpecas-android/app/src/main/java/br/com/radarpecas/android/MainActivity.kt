package br.com.radarpecas.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import br.com.radarpecas.android.ui.screens.ScaffoldHomeScreen
import br.com.radarpecas.android.ui.theme.RadarPecasTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as RadarPecasApp
        setContent {
            RadarPecasTheme {
                ScaffoldHomeScreen(
                    api = app.api,
                    locationProvider = app.locationProvider,
                )
            }
        }
    }
}
