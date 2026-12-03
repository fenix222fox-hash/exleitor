package com.buddyapps.ehreader.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.buddyapps.ehreader.domain.model.AppSettings
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class StoredCredentials(
    val username: String,
    val password: String
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val encryptedPrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            ENCRYPTED_PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        val site = prefs.getString(KEY_SOURCE_SITE, null)
            ?.let { runCatching { SourceSite.valueOf(it) }.getOrNull() }
            ?: SourceSite.E_HENTAI
        val flavor = prefs.getString(KEY_THEME_FLAVOR, null)
            ?.let { runCatching { ThemeFlavor.valueOf(it) }.getOrNull() }
            ?: ThemeFlavor.DYNAMIC
        val mode = prefs.getString(KEY_THEME_MODE, null)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val quality = prefs.getString(KEY_IMAGE_QUALITY, null)
            ?.let { runCatching { ImageQuality.valueOf(it) }.getOrNull() }
            ?: ImageQuality.STANDARD
        val readingMode = prefs.getString(KEY_READING_MODE, null)
            ?.let { runCatching { ReadingMode.valueOf(it) }.getOrNull() }
            ?: ReadingMode.HORIZONTAL

        return AppSettings(
            sourceSite = site,
            themeFlavor = flavor,
            themeMode = mode,
            imageQuality = quality,
            readingMode = readingMode
        )
    }

    fun updateSourceSite(site: SourceSite) {
        prefs.edit().putString(KEY_SOURCE_SITE, site.name).apply()
        _settings.value = _settings.value.copy(sourceSite = site)
    }

    fun updateThemeFlavor(flavor: ThemeFlavor) {
        prefs.edit().putString(KEY_THEME_FLAVOR, flavor.name).apply()
        _settings.value = _settings.value.copy(themeFlavor = flavor)
    }

    fun updateThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun updateImageQuality(quality: ImageQuality) {
        prefs.edit().putString(KEY_IMAGE_QUALITY, quality.name).apply()
        _settings.value = _settings.value.copy(imageQuality = quality)
    }

    fun updateReadingMode(mode: ReadingMode) {
        prefs.edit().putString(KEY_READING_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(readingMode = mode)
    }

    fun getEncryptedPrefs(): SharedPreferences = encryptedPrefs

    fun saveCredentials(username: String, password: String) {
        encryptedPrefs.edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_PASSWORD, password)
            .apply()
    }

    fun getCredentials(): StoredCredentials {
        return StoredCredentials(
            username = encryptedPrefs.getString(KEY_USERNAME, "").orEmpty(),
            password = encryptedPrefs.getString(KEY_PASSWORD, "").orEmpty()
        )
    }

    fun clearCredentials() {
        encryptedPrefs.edit()
            .remove(KEY_USERNAME)
            .remove(KEY_PASSWORD)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "eh_reader_settings"
        private const val ENCRYPTED_PREFS_NAME = "eh_reader_secure_prefs"
        private const val KEY_SOURCE_SITE = "source_site"
        private const val KEY_THEME_FLAVOR = "theme_flavor"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_IMAGE_QUALITY = "image_quality"
        private const val KEY_READING_MODE = "reading_mode"
        private const val KEY_USERNAME = "eh_username"
        private const val KEY_PASSWORD = "eh_password"
    }
}
