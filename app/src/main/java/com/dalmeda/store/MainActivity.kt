package com.dalmeda.store

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dalmeda.store.ui.AppRoot
import com.dalmeda.store.ui.theme.DAlmedaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            DAlmedaTheme {
                AppRoot()
            }
        }
    }
}
