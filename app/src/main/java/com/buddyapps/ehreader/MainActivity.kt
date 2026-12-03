package com.buddyapps.ehreader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddyapps.ehreader.ui.navigation.EhReaderRoot
import com.buddyapps.ehreader.ui.settings.SettingsViewModel
import com.buddyapps.ehreader.ui.theme.EhReaderTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

            EhReaderTheme(
                flavor = settings.themeFlavor,
                mode = settings.themeMode
            ) {
                EhReaderRoot(settings = settings)
            }
        }
    }
}
