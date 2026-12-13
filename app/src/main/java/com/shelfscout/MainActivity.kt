package com.shelfscout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.shelfscout.data.local.pref.ThemeMode
import com.shelfscout.di.ServiceLocator
import com.shelfscout.theme.AppTheme
import com.shelfscout.ui.navigation.AppNavigator

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ServiceLocator.init(this)
        setContent {
            val settings by ServiceLocator.settings.collectAsState()
            val dark = when (settings.theme) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            AppTheme(darkTheme = dark) {
                com.shelfscout.ui.common.SplashIntro { AppNavigator() }
                com.shelfscout.ui.common.UpdatePrompt()
            }
        }
    }
}
