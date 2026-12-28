package com.buddyapps.ehreader

import android.os.Bundle
import android.content.Context
import android.content.res.Configuration
import android.view.KeyEvent
import java.util.Locale
import com.buddyapps.ehreader.ui.reader.ReaderVolumeKeys
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.getValue
import com.buddyapps.ehreader.data.settings.SettingsRepository
import javax.inject.Inject
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddyapps.ehreader.ui.navigation.EhReaderRoot
import com.buddyapps.ehreader.ui.theme.EhReaderTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settingsRepository: SettingsRepository

    override fun attachBaseContext(newBase: Context) {
        val language = SettingsRepository.readInterfaceLanguage(newBase)
        val localized = if (language == "system") newBase else {
            val config = Configuration(newBase.resources.configuration)
            config.setLocale(Locale.forLanguageTag(language))
            newBase.createConfigurationContext(config)
        }
        super.attachBaseContext(localized)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val volumeKey = event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (volumeKey && ReaderVolumeKeys.isActive()) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                ReaderVolumeKeys.turn(forward = event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle()

            EhReaderTheme(
                flavor = settings.themeFlavor,
                mode = settings.themeMode
            ) {
                EhReaderRoot(settings = settings)
            }
        }
    }
}
