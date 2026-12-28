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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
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

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (handleReaderVolumeKey(keyCode, event, turnPage = true)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (handleReaderVolumeKey(keyCode, event, turnPage = false)) return true
        return super.onKeyUp(keyCode, event)
    }

    private fun handleReaderVolumeKey(keyCode: Int, event: KeyEvent, turnPage: Boolean): Boolean {
        val volumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP
        if (!volumeKey || !ReaderVolumeKeys.isActive()) return false
        if (turnPage && event.repeatCount == 0) {
            ReaderVolumeKeys.turn(forward = keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        }
        return true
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
                var showTestNotice by remember {
                    mutableStateOf(BuildConfig.DEBUG && !settingsRepository.hasSeenTestBuildNotice())
                }
                if (showTestNotice) {
                    AlertDialog(
                        onDismissRequest = {
                            settingsRepository.markTestBuildNoticeSeen()
                            showTestNotice = false
                        },
                        title = { Text(stringResource(R.string.test_build_notice_title)) },
                        text = { Text(stringResource(R.string.test_build_notice_body)) },
                        confirmButton = {
                            TextButton(onClick = {
                                settingsRepository.markTestBuildNoticeSeen()
                                showTestNotice = false
                            }) { Text(stringResource(R.string.cd_close)) }
                        }
                    )
                }
            }
        }
    }
}
