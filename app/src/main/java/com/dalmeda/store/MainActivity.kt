package com.dalmeda.store

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dalmeda.store.ui.AppRoot
import com.dalmeda.store.ui.i18n.LocalAppLanguage
import com.dalmeda.store.ui.theme.DAlmedaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settings = (application as DAlmedaApp).container.appSettings
        setContent {
            // Language comes only from the saved Settings choice (English by default).
            val language by settings.language.collectAsStateWithLifecycle()
            val themeMode by settings.themeMode.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalAppLanguage provides language) {
                DAlmedaTheme(themeMode) {
                    AppRoot()
                }
            }
        }
    }
}
