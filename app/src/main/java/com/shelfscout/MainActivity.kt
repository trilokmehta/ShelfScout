package com.shelfscout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.shelfscout.data.local.pref.ThemeMode
import com.shelfscout.di.ServiceLocator
import com.shelfscout.theme.AppTheme
import com.shelfscout.ui.navigation.AppNavigator
import com.shelfscout.ui.navigation.isMusicRoute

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
            // The nav controller lives here so the theme can follow the selected tab (Music switches the whole app).
            val navController = rememberNavController()
            val route = navController.currentBackStackEntryAsState().value?.destination?.route
            AppTheme(darkTheme = dark, musicActive = isMusicRoute(route)) {
                com.shelfscout.ui.common.SplashIntro { AppNavigator(navController) }
                com.shelfscout.ui.common.UpdatePrompt()
            }
        }
    }
}
