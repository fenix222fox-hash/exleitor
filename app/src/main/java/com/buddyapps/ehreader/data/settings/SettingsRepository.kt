package com.buddyapps.ehreader.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.buddyapps.ehreader.domain.model.AppSettings
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.GalleryListLayout
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton

data class StoredCredentials(
    val username: String,
    val password: String,
    val storageError: Boolean = false
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val securePrefs: SharedPreferences? by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context, ENCRYPTED_PREFS_NAME, masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.onFailure { Log.e("SettingsRepository", "Encrypted preferences unavailable; credentials remain inaccessible", it) }.getOrNull()
    }

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    private val _savedSearches = MutableStateFlow(readSavedSearches())
    val savedSearches: StateFlow<List<String>> = _savedSearches.asStateFlow()

    @Synchronized
    fun saveSearch(query: String) {
        val normalized = query.trim()
        if (normalized.isBlank()) return
        val updated = (listOf(normalized) + _savedSearches.value.filterNot { it.equals(normalized, true) }).take(10)
        prefs.edit().putString(KEY_SAVED_SEARCHES, JSONArray(updated).toString()).apply()
        _savedSearches.value = updated
    }

    @Synchronized
    fun removeSavedSearch(query: String) {
        val updated = _savedSearches.value.filterNot { it == query }
        prefs.edit().putString(KEY_SAVED_SEARCHES, JSONArray(updated).toString()).apply()
        _savedSearches.value = updated
    }

    private fun readSavedSearches(): List<String> {
        val json = runCatching { JSONArray(prefs.getString(KEY_SAVED_SEARCHES, "[]")) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until json.length()) {
                val value = runCatching { json.optString(index).trim() }.getOrDefault("")
                if (value.isNotBlank() && none { it.equals(value, ignoreCase = true) }) add(value)
                if (size == 10) break
            }
        }
    }

    private val _customDownloadFolder = MutableStateFlow(prefs.getString(KEY_DOWNLOAD_TREE_URI, null))
    val customDownloadFolder: StateFlow<String?> = _customDownloadFolder.asStateFlow()

    fun shouldNotifyDownloadComplete(): Boolean = prefs.getBoolean(KEY_NOTIFY_COMPLETE, true)
    fun shouldNotifyDownloadFailure(): Boolean = prefs.getBoolean(KEY_NOTIFY_FAILURE, true)

    fun setCustomDownloadFolder(uri: String?) {
        prefs.edit().putString(KEY_DOWNLOAD_TREE_URI, uri).apply()
        _customDownloadFolder.value = uri
    }

    private fun loadSettings(): AppSettings {
        val site = prefs.getString(KEY_SOURCE_SITE, null)
            ?.let { runCatching { SourceSite.valueOf(it) }.getOrNull() }
            ?: SourceSite.E_HENTAI
        val listLayout = prefs.getString(KEY_GALLERY_LIST_LAYOUT, null)
            ?.let { runCatching { GalleryListLayout.valueOf(it) }.getOrNull() }
            ?: GalleryListLayout.EXTENDED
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
            galleryListLayout = listLayout,
            themeFlavor = flavor,
            themeMode = mode,
            imageQuality = quality,
            readingMode = readingMode,
            showGalleryPagePreviews = prefs.getBoolean(KEY_GALLERY_PAGE_PREVIEWS, false),
            readerBrightness = prefs.getFloat(KEY_BRIGHTNESS, -1f).coerceIn(-1f, 1f),
            imageSaturation = prefs.getFloat(KEY_SATURATION, 1f).coerceIn(0f, 2f),
            imageContrast = prefs.getFloat(KEY_CONTRAST, 1f).coerceIn(0.5f, 1.5f),
            autoScrollSeconds = prefs.getInt(KEY_AUTO_SCROLL, 0).coerceIn(0, 60),
            lockRotation = prefs.getBoolean(KEY_LOCK_ROTATION, false),
            notifyDownloadComplete = prefs.getBoolean(KEY_NOTIFY_COMPLETE, true),
            notifyDownloadFailure = prefs.getBoolean(KEY_NOTIFY_FAILURE, true),
            notifyUpdates = prefs.getBoolean(KEY_NOTIFY_UPDATES, false),
            interfaceLanguage = prefs.getString(KEY_INTERFACE_LANGUAGE, "system") ?: "system",
            diskCacheSizeMb = prefs.getInt(KEY_DISK_CACHE_SIZE, DEFAULT_DISK_CACHE_MB).coerceIn(64, 2048),
            volumeKeysTurnPages = prefs.getBoolean(KEY_VOLUME_KEYS, false),
            showReaderPageIndicator = prefs.getBoolean(KEY_PAGE_INDICATOR, true),
            includePrereleaseUpdates = prefs.getBoolean(KEY_INCLUDE_PRERELEASE, true),
            diagnosticLogsEnabled = prefs.getBoolean(KEY_DIAGNOSTIC_LOGS, defaultDiagnosticLogs())
        )
    }

    fun diagnosticLogsEnabled(): Boolean = prefs.getBoolean(KEY_DIAGNOSTIC_LOGS, defaultDiagnosticLogs())

    private fun defaultDiagnosticLogs(): Boolean {
        val version = com.buddyapps.ehreader.BuildConfig.VERSION_NAME
        return version.contains("test") || version.contains("beta")
    }

    fun updateSourceSite(site: SourceSite) {
        prefs.edit().putString(KEY_SOURCE_SITE, site.name).apply()
        _settings.value = _settings.value.copy(sourceSite = site)
    }

    fun updateGalleryListLayout(layout: GalleryListLayout) {
        prefs.edit().putString(KEY_GALLERY_LIST_LAYOUT, layout.name).apply()
        _settings.value = _settings.value.copy(galleryListLayout = layout)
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

    fun updateShowGalleryPagePreviews(show: Boolean) = updateSetting(KEY_GALLERY_PAGE_PREVIEWS, show) { it.copy(showGalleryPagePreviews = show) }

    fun updateReadingMode(mode: ReadingMode) {
        prefs.edit().putString(KEY_READING_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(readingMode = mode)
    }


    fun updateReaderBrightness(value: Float) = updateSetting(KEY_BRIGHTNESS, value.coerceIn(-1f, 1f)) { it.copy(readerBrightness = value.coerceIn(-1f, 1f)) }
    fun updateImageSaturation(value: Float) = updateSetting(KEY_SATURATION, value.coerceIn(0f, 2f)) { it.copy(imageSaturation = value.coerceIn(0f, 2f)) }
    fun updateImageContrast(value: Float) = updateSetting(KEY_CONTRAST, value.coerceIn(0.5f, 1.5f)) { it.copy(imageContrast = value.coerceIn(0.5f, 1.5f)) }
    fun updateAutoScrollSeconds(value: Int) = updateSetting(KEY_AUTO_SCROLL, value.coerceIn(0, 60)) { it.copy(autoScrollSeconds = value.coerceIn(0, 60)) }
    fun updateRotationLock(value: Boolean) = updateSetting(KEY_LOCK_ROTATION, value) { it.copy(lockRotation = value) }
    fun updateNotifyComplete(value: Boolean) = updateSetting(KEY_NOTIFY_COMPLETE, value) { it.copy(notifyDownloadComplete = value) }
    fun updateNotifyFailure(value: Boolean) = updateSetting(KEY_NOTIFY_FAILURE, value) { it.copy(notifyDownloadFailure = value) }
    fun updateNotifyUpdates(value: Boolean) = updateSetting(KEY_NOTIFY_UPDATES, value) { it.copy(notifyUpdates = value) }
    fun updateInterfaceLanguage(value: String) = updateSetting(KEY_INTERFACE_LANGUAGE, value) { it.copy(interfaceLanguage = value) }

    fun updateDiskCacheSizeMb(value: Int) = updateSetting(KEY_DISK_CACHE_SIZE, value.coerceIn(64, 2048)) { it.copy(diskCacheSizeMb = value.coerceIn(64, 2048)) }
    fun updateVolumeKeysTurnPages(value: Boolean) = updateSetting(KEY_VOLUME_KEYS, value) { it.copy(volumeKeysTurnPages = value) }
    fun updateShowReaderPageIndicator(value: Boolean) = updateSetting(KEY_PAGE_INDICATOR, value) { it.copy(showReaderPageIndicator = value) }
    fun updateIncludePrereleaseUpdates(value: Boolean) = updateSetting(KEY_INCLUDE_PRERELEASE, value) { it.copy(includePrereleaseUpdates = value) }
    fun updateDiagnosticLogsEnabled(value: Boolean) = updateSetting(KEY_DIAGNOSTIC_LOGS, value) { it.copy(diagnosticLogsEnabled = value) }

    private val _recentSearches = MutableStateFlow(readStringList(KEY_RECENT_SEARCHES))
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun rememberSearch(query: String) {
        val normalized = query.trim()
        if (normalized.isBlank()) return
        val updated = (listOf(normalized) + _recentSearches.value.filterNot { it.equals(normalized, true) }).take(12)
        prefs.edit().putString(KEY_RECENT_SEARCHES, JSONArray(updated).toString()).apply()
        _recentSearches.value = updated
    }

    fun removeRecentSearch(query: String) {
        val updated = _recentSearches.value.filterNot { it == query }
        prefs.edit().putString(KEY_RECENT_SEARCHES, JSONArray(updated).toString()).apply()
        _recentSearches.value = updated
    }

    fun clearRecentSearches() {
        prefs.edit().putString(KEY_RECENT_SEARCHES, "[]").apply()
        _recentSearches.value = emptyList()
    }

    fun rememberTag(tag: String) {
        val normalized = tag.trim()
        if (normalized.isBlank()) return
        val current = readStringList(KEY_TAG_HISTORY)
        val updated = (listOf(normalized) + current.filterNot { it.equals(normalized, true) }).take(30)
        prefs.edit().putString(KEY_TAG_HISTORY, JSONArray(updated).toString()).apply()
    }

    fun tagHistory(): List<String> = readStringList(KEY_TAG_HISTORY)

    fun lastUpdateCheckAt(): Long = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
    fun markUpdateCheck(now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, now).apply()
    }

    private fun readStringList(key: String): List<String> {
        val json = runCatching { JSONArray(prefs.getString(key, "[]")) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until json.length()) {
                val value = json.optString(index).trim()
                if (value.isNotBlank()) add(value)
            }
        }
    }

    @Synchronized
    private fun <T> updateSetting(key: String, value: T, update: (AppSettings) -> AppSettings) {
        val editor = prefs.edit()
        when (value) {
            is Float -> editor.putFloat(key, value)
            is Int -> editor.putInt(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is String -> editor.putString(key, value)
            else -> { Log.w("SettingsRepository", "Unsupported setting value type for $key"); return }
        }
        editor.apply()
        _settings.value = update(_settings.value)
    }

    fun getEncryptedPrefs(): SharedPreferences? = securePrefs

    fun saveCredentials(username: String, password: String): Boolean {
        val encrypted = securePrefs ?: return false
        return runCatching {
            encrypted.edit().putString(KEY_USERNAME, username).putString(KEY_PASSWORD, password).commit()
        }.onFailure { Log.e("SettingsRepository", "Unable to save encrypted credentials", it) }.getOrDefault(false)
    }

    fun getCredentials(): StoredCredentials {
        val encrypted = securePrefs ?: return StoredCredentials("", "", storageError = true)
        return runCatching {
            StoredCredentials(encrypted.getString(KEY_USERNAME, "").orEmpty(), encrypted.getString(KEY_PASSWORD, "").orEmpty())
        }.onFailure { Log.e("SettingsRepository", "Unable to read encrypted credentials", it) }
            .getOrDefault(StoredCredentials("", "", storageError = true))
    }

    fun clearCredentials() {
        securePrefs?.edit()?.remove(KEY_USERNAME)?.remove(KEY_PASSWORD)?.apply()
    }

    fun clearLegacyPassword() {
        val encrypted = securePrefs ?: return
        val password = runCatching { encrypted.getString(KEY_PASSWORD, "").orEmpty() }.getOrDefault("")
        if (password.isNotBlank()) {
            encrypted.edit().putString(KEY_PASSWORD, "").apply()
        }
    }

    fun hasSeenTestBuildNotice(): Boolean = prefs.getBoolean(KEY_TEST_BUILD_NOTICE, false)

    fun markTestBuildNoticeSeen() {
        prefs.edit().putBoolean(KEY_TEST_BUILD_NOTICE, true).apply()
    }

    companion object {
        const val PREFS_NAME = "eh_reader_settings"
        const val KEY_INTERFACE_LANGUAGE = "interface_language"

        fun readInterfaceLanguage(context: Context): String = context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_INTERFACE_LANGUAGE, "system") ?: "system"
        private const val ENCRYPTED_PREFS_NAME = "eh_reader_secure_prefs"
        private const val KEY_SOURCE_SITE = "source_site"
        private const val KEY_THEME_FLAVOR = "theme_flavor"
        private const val KEY_GALLERY_LIST_LAYOUT = "gallery_list_layout"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_IMAGE_QUALITY = "image_quality"
        private const val KEY_READING_MODE = "reading_mode"
        private const val KEY_GALLERY_PAGE_PREVIEWS = "gallery_page_previews"
        private const val KEY_DOWNLOAD_TREE_URI = "download_tree_uri"
        private const val KEY_BRIGHTNESS = "reader_brightness"
        private const val KEY_SATURATION = "reader_saturation"
        private const val KEY_CONTRAST = "reader_contrast"
        private const val KEY_AUTO_SCROLL = "reader_auto_scroll_seconds"
        private const val KEY_LOCK_ROTATION = "reader_lock_rotation"
        private const val KEY_NOTIFY_COMPLETE = "notify_download_complete"
        private const val KEY_NOTIFY_FAILURE = "notify_download_failure"
        private const val KEY_NOTIFY_UPDATES = "notify_updates"

        private const val KEY_SAVED_SEARCHES = "saved_searches"
        private const val KEY_USERNAME = "eh_username"
        private const val KEY_PASSWORD = "eh_password"
        private const val KEY_DISK_CACHE_SIZE = "disk_cache_size_mb"
        private const val KEY_VOLUME_KEYS = "volume_keys_turn_pages"
        private const val KEY_PAGE_INDICATOR = "reader_page_indicator"
        private const val KEY_INCLUDE_PRERELEASE = "include_prerelease_updates"
        private const val KEY_DIAGNOSTIC_LOGS = "diagnostic_logs_enabled"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
        private const val KEY_TAG_HISTORY = "tag_history"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_TEST_BUILD_NOTICE = "test_build_notice_seen"
        private const val DEFAULT_DISK_CACHE_MB = 256
    }
}
