package com.augusto.cifras

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.augusto.cifras.navigation.AppNavHost
import com.augusto.cifras.presentation.theme.CifrasTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CifrasTheme {
                AppNavHost()
            }
        }
    }
}
