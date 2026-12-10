package com.augusto.cifras

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.navigation.AppNavHost
import com.augusto.cifras.presentation.theme.CifrasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsFlow = appContainer.settingsRepository.settings
        // Lê as preferências antes de desenhar, para não piscar o tema padrão ao abrir.
        val initialSettings = runBlocking { settingsFlow.first() }
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = initialSettings)
            CifrasTheme(settings) {
                AppNavHost()
            }
        }
    }
}
