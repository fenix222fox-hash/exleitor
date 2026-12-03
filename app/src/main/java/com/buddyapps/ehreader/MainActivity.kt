package com.buddyapps.ehreader

import android.os.Bundle
import android.content.Context
import android.content.res.Configuration
import java.util.Locale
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
    override fun attachBaseContext(newBase: Context) {
        val language = newBase.getSharedPreferences("eh_reader_settings", Context.MODE_PRIVATE)
            .getString("interface_language", "system") ?: "system"
        val localized = if (language == "system") newBase else {
            val config = Configuration(newBase.resources.configuration)
            config.setLocale(Locale.forLanguageTag(language))
            newBase.createConfigurationContext(config)
        }
        super.attachBaseContext(localized)
    }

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
