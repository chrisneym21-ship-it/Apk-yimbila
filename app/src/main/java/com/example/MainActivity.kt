package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ThemeMode
import com.example.ui.MainViewModel
import com.example.ui.YimbilaApp

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        val container = (application as YimbilaApplication).container
        MainViewModel.Factory(
            appContext = applicationContext,
            repository = container.repository,
            preferencesRepository = container.preferencesRepository,
            backupManager = container.backupManager,
            syncRepository = container.syncRepository,
            searchIndexReloadSignal = container.searchIndexReloadSignal,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            YimbilaApp(
                viewModel = viewModel,
                isDarkTheme = darkTheme,
            )
        }
    }
}
