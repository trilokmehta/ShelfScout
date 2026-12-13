package com.shelfscout

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.shelfscout.di.ServiceLocator
import com.shelfscout.theme.AppTheme
import com.shelfscout.ui.navigation.AppNavigator

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ServiceLocator.init(this)
        setContent {
            AppTheme { AppNavigator() }
        }
    }
}
