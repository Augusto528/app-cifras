package com.augusto.cifras

import com.augusto.cifras.presentation.components.UndoHost
import kotlinx.coroutines.launch
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.augusto.cifras.navigation.AppNavHost
import com.augusto.cifras.presentation.theme.CifrasTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    /** Texto ou link recebido pelo "Compartilhar" do Android, ainda não tratado. */
    private val sharedText = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // A abertura (laranja com a palheta) aparece só enquanto o app carrega.
        setTheme(R.style.Theme_Cifras)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) sharedText.value = extractShared(intent)

        val settingsFlow = appContainer.settingsRepository.settings
        // Lê as preferências antes de desenhar, para não piscar o tema padrão ao abrir.
        val initialSettings = runBlocking { settingsFlow.first() }
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = initialSettings)
            val shared by sharedText
            CifrasTheme(settings) {
                UndoHost { AppNavHost(sharedText = shared, onSharedTextConsumed = { sharedText.value = null }) }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appContainer.updater.checkOnOpen()
        appContainer.driveSync.open()
    }

    override fun onStop() {
        super.onStop()
        // Ao sair do app, grava o backup automático se já for a hora.
        val container = appContainer
        if (!isChangingConfigurations) {
            container.driveSync.close()
            container.applicationScope.launch { runCatching { container.autoBackup.runIfDue() } }
        }
    }

        override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractShared(intent)?.let { sharedText.value = it }
    }

    private fun extractShared(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND || intent.type?.startsWith("text/") != true) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        if (text.isNullOrEmpty()) return null
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()
        // Navegadores mandam o link no texto e o título da página no assunto.
        return if (!subject.isNullOrEmpty() && !text.contains(subject)) "$subject\n$text" else text
    }
}
