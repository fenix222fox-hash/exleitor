package com.buddyapps.ehreader.ui.settings

import android.content.Context
import androidx.annotation.StringRes
import coil.imageLoader
import com.buddyapps.ehreader.data.repository.LibraryRepository
import com.buddyapps.ehreader.data.notification.NewGalleryNotificationScheduler
import com.buddyapps.ehreader.data.local.LibraryDao
import com.buddyapps.ehreader.data.local.GalleryEntity
import org.json.JSONArray
import org.json.JSONObject
import android.net.Uri
import kotlinx.coroutines.withContext
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOperation
import com.buddyapps.ehreader.data.diagnostics.DiagnosticOutcome
import com.buddyapps.ehreader.data.network.AuthRepository
import com.buddyapps.ehreader.data.network.LoginResult
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.AppSettings
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.GalleryListLayout
import com.buddyapps.ehreader.domain.model.LoginStatus
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val libraryRepository: LibraryRepository,
    private val libraryDao: LibraryDao,
    private val diagnostics: DiagnosticLogger,
    private val hentaiSource: com.buddyapps.ehreader.domain.source.HentaiSource,
    private val catalogSwitcher: com.buddyapps.ehreader.data.settings.CatalogSwitcher,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
    val loginStatus: StateFlow<LoginStatus> = authRepository.loginStatus
    val customDownloadFolder: StateFlow<String?> = settingsRepository.customDownloadFolder

    fun setCustomDownloadFolder(uri: String?) = updateSetting { settingsRepository.setCustomDownloadFolder(uri) }
    fun showFolderPermissionError() { _message.value = R.string.settings_folder_permission_error }
    fun showNotificationPermissionDenied() { _message.value = R.string.settings_notifications_permission_denied }

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _sessionExpiration = MutableStateFlow(authRepository.authExpirationTime())
    val sessionExpiration: StateFlow<Long?> = _sessionExpiration.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()
    private val _availableBytes = MutableStateFlow(0L)
    val availableBytes: StateFlow<Long> = _availableBytes.asStateFlow()

    private val _isLoggingIn = MutableStateFlow(false)
    val isLoggingIn: StateFlow<Boolean> = _isLoggingIn.asStateFlow()

    private val _isWebLoginOpen = MutableStateFlow(false)
    val isWebLoginOpen: StateFlow<Boolean> = _isWebLoginOpen.asStateFlow()

    fun startWebLogin() {
        _loginError.value = null
        _isWebLoginOpen.value = true
    }

    fun cancelWebLogin() {
        _isWebLoginOpen.value = false
        authRepository.clearBrowserCookies()
    }

    fun renewSession() {
        viewModelScope.launch {
            try {
                val active = authRepository.renewSession()
                _sessionExpiration.value = authRepository.authExpirationTime()
                if (active) _message.value = R.string.settings_session_renewed
                else _loginError.value = context.getString(R.string.settings_session_renew_failed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _loginError.value = e.message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.settings_session_renew_failed)
            }
        }
    }

    fun completeWebLogin(cookies: Map<String, String>) {
        if (_isLoggingIn.value) return
        _isLoggingIn.value = true
        _loginError.value = null
        viewModelScope.launch {
            try {
                when (val result = authRepository.completeBrowserLogin(cookies)) {
                    is LoginResult.Success -> {
                        diagnostics.record(DiagnosticOperation.LOGIN, DiagnosticOutcome.SUCCESS)
                        _sessionExpiration.value = authRepository.authExpirationTime()
                        _isWebLoginOpen.value = false
                        authRepository.clearBrowserCookies()
                        _message.value = R.string.settings_login_success
                    }
                    is LoginResult.Failure -> {
                        diagnostics.record(DiagnosticOperation.LOGIN, DiagnosticOutcome.AUTH_REQUIRED)
                        authRepository.clearBrowserCookies()
                        _loginError.value = result.message
                    }
                }
            } finally {
                _isLoggingIn.value = false
            }
        }
    }

    init {
        authRepository.refreshStatus()
        if (settingsRepository.getCredentials().storageError) {
            _loginError.value = context.getString(R.string.settings_credentials_storage_error)
        }
    }

    fun logout() {
        authRepository.logout()
        hentaiSource.clearImageCaches()
        clearImageCache()
        diagnostics.record(DiagnosticOperation.LOGOUT, DiagnosticOutcome.SUCCESS)
        diagnostics.event("session", "logout source=e_hentai caches_cleared")
        _loginError.value = null
        _message.value = R.string.settings_logout_done
    }

    fun consumeMessage() {
        _message.value = null
    }

    private inline fun updateSetting(update: () -> Unit) {
        update()
        diagnostics.record(DiagnosticOperation.SETTINGS_CHANGE, DiagnosticOutcome.SUCCESS)
    }

    fun setSourceSite(site: SourceSite) = updateSetting {
        if (!catalogSwitcher.select(site, authRepository.loginStatus.value.isLoggedIn)) {
            _loginError.value = context.getString(R.string.settings_exhentai_needs_login)
            return@updateSetting
        }
        viewModelScope.launch(Dispatchers.IO) { catalogSwitcher.clearDiskCache() }
        diagnostics.event("session", "source=${site.name.lowercase()}")
    }
    fun setGalleryListLayout(layout: GalleryListLayout) = updateSetting { settingsRepository.updateGalleryListLayout(layout) }
    fun setThemeFlavor(flavor: ThemeFlavor) = updateSetting { settingsRepository.updateThemeFlavor(flavor) }
    fun setThemeMode(mode: ThemeMode) = updateSetting { settingsRepository.updateThemeMode(mode) }
    fun setImageQuality(quality: ImageQuality) = updateSetting { settingsRepository.updateImageQuality(quality) }
    fun setReadingMode(mode: ReadingMode) = updateSetting { settingsRepository.updateReadingMode(mode) }
    fun setShowGalleryPagePreviews(show: Boolean) = updateSetting { settingsRepository.updateShowGalleryPagePreviews(show) }
    fun setReaderBrightness(value: Float) = settingsRepository.updateReaderBrightness(value)
    fun setImageSaturation(value: Float) = settingsRepository.updateImageSaturation(value)
    fun setImageContrast(value: Float) = settingsRepository.updateImageContrast(value)
    fun setAutoScrollSeconds(value: Int) = updateSetting { settingsRepository.updateAutoScrollSeconds(value) }
    fun setRotationLock(value: Boolean) = updateSetting { settingsRepository.updateRotationLock(value) }
    fun setNotifyComplete(value: Boolean) = updateSetting { settingsRepository.updateNotifyComplete(value) }
    fun setNotifyFailure(value: Boolean) = updateSetting { settingsRepository.updateNotifyFailure(value) }
    fun setNotifyUpdates(value: Boolean) = updateSetting {
        settingsRepository.updateNotifyUpdates(value)
        NewGalleryNotificationScheduler.update(context, value, replaceExisting = true)
    }
    fun setInterfaceLanguage(value: String) = updateSetting { settingsRepository.updateInterfaceLanguage(value) }
    fun setDiskCacheSizeMb(value: Int) = updateSetting { settingsRepository.updateDiskCacheSizeMb(value) }
    fun setVolumeKeysTurnPages(value: Boolean) = updateSetting { settingsRepository.updateVolumeKeysTurnPages(value) }
    fun setShowReaderPageIndicator(value: Boolean) = updateSetting { settingsRepository.updateShowReaderPageIndicator(value) }
    fun setIncludePrereleaseUpdates(value: Boolean) = updateSetting { settingsRepository.updateIncludePrereleaseUpdates(value) }
    fun setDiagnosticLogsEnabled(value: Boolean) = updateSetting { settingsRepository.updateDiagnosticLogsEnabled(value) }

    fun logLoginPage(message: String) {
        diagnostics.event("login-webview", message)
    }

    private val _logSizeBytes = MutableStateFlow(diagnostics.logSizeBytes())
    val logSizeBytes: StateFlow<Long> = _logSizeBytes.asStateFlow()

    fun refreshLogSize() { _logSizeBytes.value = diagnostics.logSizeBytes() }

    fun clearDiagnostics() {
        diagnostics.clear()
        refreshLogSize()
        _message.value = R.string.settings_diagnostics_cleared
    }

    fun loginWithCookies(memberId: String, passHash: String, igneous: String) {
        if (_isLoggingIn.value) return
        _isLoggingIn.value = true
        _loginError.value = null
        viewModelScope.launch {
            try {
                when (val result = authRepository.loginWithCookies(memberId, passHash, igneous)) {
                    is LoginResult.Success -> {
                        diagnostics.record(DiagnosticOperation.LOGIN, DiagnosticOutcome.SUCCESS)
                        _sessionExpiration.value = authRepository.authExpirationTime()
                        _message.value = R.string.settings_login_success
                    }
                    is LoginResult.Failure -> {
                        diagnostics.record(DiagnosticOperation.LOGIN, DiagnosticOutcome.AUTH_REQUIRED)
                        _loginError.value = result.message
                    }
                }
            } finally {
                _isLoggingIn.value = false
            }
        }
    }

    fun refreshStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            _storageBytes.value = libraryRepository.downloadedStorageBytes()
            _availableBytes.value = android.os.StatFs(android.os.Environment.getDataDirectory().path).availableBytes
        }
    }

    fun clearOldDownloads() {
        viewModelScope.launch {
            libraryRepository.clearOldDownloads()
            _storageBytes.value = libraryRepository.downloadedStorageBytes()
            _availableBytes.value = android.os.StatFs(android.os.Environment.getDataDirectory().path).availableBytes
            _message.value = R.string.settings_storage_cleaned
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearImageCache() {
        viewModelScope.launch(Dispatchers.IO) {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
            _message.value = R.string.settings_cache_cleared
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val galleries = JSONArray()
                libraryDao.getAllGalleries().forEach { row -> galleries.put(row.toJson()) }
                val config = JSONObject().apply {
                    val s = settingsRepository.settings.value
                    put("sourceSite", s.sourceSite.name); put("galleryListLayout", s.galleryListLayout.name); put("themeFlavor", s.themeFlavor.name)
                    put("themeMode", s.themeMode.name); put("imageQuality", s.imageQuality.name)
                    put("readingMode", s.readingMode.name); put("showGalleryPagePreviews", s.showGalleryPagePreviews); put("interfaceLanguage", s.interfaceLanguage)
                    put("notifyDownloadComplete", s.notifyDownloadComplete); put("notifyDownloadFailure", s.notifyDownloadFailure)
                    put("notifyUpdates", s.notifyUpdates); put("autoScrollSeconds", s.autoScrollSeconds)
                    put("lockRotation", s.lockRotation); put("readerBrightness", s.readerBrightness)
                    put("imageSaturation", s.imageSaturation); put("imageContrast", s.imageContrast)
                }
                val payload = JSONObject().put("formatVersion", 1).put("createdAt", System.currentTimeMillis()).put("galleries", galleries).put("settings", config)
                context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(payload.toString(2)) }
                    ?: error(context.getString(R.string.settings_backup_create_failed))
                diagnostics.record(DiagnosticOperation.BACKUP, DiagnosticOutcome.SUCCESS)
                _message.value = R.string.settings_backup_saved
            }.onFailure { diagnostics.record(DiagnosticOperation.BACKUP, DiagnosticOutcome.ERROR); _loginError.value = it.message }
        }
    }

    fun exportDiagnostics(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                diagnostics.record(DiagnosticOperation.DIAGNOSTIC_EXPORT, DiagnosticOutcome.START)
                context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(diagnostics.exportText()) }
                    ?: error(context.getString(R.string.settings_diagnostics_write_failed))
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    clipData = android.content.ClipData.newRawUri("ExLeitor beta diagnostics", uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(android.content.Intent.createChooser(shareIntent, context.getString(R.string.settings_diagnostics_share)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                _message.value = R.string.settings_diagnostics_saved
            }.onFailure { _message.value = R.string.settings_diagnostics_failed }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error(context.getString(R.string.settings_backup_read_failed))
                val payload = JSONObject(raw)
                require(payload.optInt("formatVersion") == 1) { context.getString(R.string.settings_backup_version_unsupported) }
                val rows = payload.optJSONArray("galleries") ?: JSONArray()
                var rejectedRows = 0
                val entities = buildList {
                    for (i in 0 until rows.length()) {
                        val item = rows.optJSONObject(i)
                        if (item == null) rejectedRows++
                        else runCatching { item.toGalleryEntity() }
                            .onSuccess(::add)
                            .onFailure { rejectedRows++ }
                    }
                }
                val merged = entities.map { imported ->
                    com.buddyapps.ehreader.data.repository.BackupMerge.merge(libraryDao.getGallery(imported.gid), imported)
                }
                libraryDao.upsertGalleries(merged)
                diagnostics.record(DiagnosticOperation.BACKUP, DiagnosticOutcome.SUCCESS)
                payload.optJSONObject("settings")?.let { config ->
                    runCatching { settingsRepository.updateSourceSite(com.buddyapps.ehreader.domain.model.SourceSite.valueOf(config.optString("sourceSite"))) }
                    runCatching { settingsRepository.updateGalleryListLayout(com.buddyapps.ehreader.domain.model.GalleryListLayout.valueOf(config.optString("galleryListLayout", "EXTENDED"))) }
                    runCatching { settingsRepository.updateThemeFlavor(com.buddyapps.ehreader.domain.model.ThemeFlavor.valueOf(config.optString("themeFlavor"))) }
                    runCatching { settingsRepository.updateThemeMode(com.buddyapps.ehreader.domain.model.ThemeMode.valueOf(config.optString("themeMode"))) }
                    runCatching { settingsRepository.updateImageQuality(com.buddyapps.ehreader.domain.model.ImageQuality.valueOf(config.optString("imageQuality"))) }
                    runCatching { settingsRepository.updateReadingMode(com.buddyapps.ehreader.domain.model.ReadingMode.valueOf(config.optString("readingMode"))) }
                    settingsRepository.updateShowGalleryPagePreviews(config.optBoolean("showGalleryPagePreviews", false))
                    settingsRepository.updateInterfaceLanguage(config.optString("interfaceLanguage", "system"))
                    settingsRepository.updateNotifyComplete(config.optBoolean("notifyDownloadComplete", true))
                    settingsRepository.updateNotifyFailure(config.optBoolean("notifyDownloadFailure", true))
                    settingsRepository.updateNotifyUpdates(config.optBoolean("notifyUpdates", false))
                    settingsRepository.updateAutoScrollSeconds(config.optInt("autoScrollSeconds", 0))
                    settingsRepository.updateRotationLock(config.optBoolean("lockRotation", false))
                    settingsRepository.updateReaderBrightness(config.optDouble("readerBrightness", -1.0).toFloat())
                    settingsRepository.updateImageSaturation(config.optDouble("imageSaturation", 1.0).toFloat())
                    settingsRepository.updateImageContrast(config.optDouble("imageContrast", 1.0).toFloat())
                }
                _message.value = if (rejectedRows > 0) R.string.settings_backup_partial else R.string.settings_backup_restored
            }.onFailure { _message.value = R.string.settings_backup_invalid }
        }
    }

    private fun GalleryEntity.toJson() = JSONObject().apply {
        put("gid", gid); put("token", token); put("title", title); put("subtitle", subtitle); put("coverUrl", coverUrl)
        put("category", category); put("uploader", uploader); put("rating", rating); put("pageCount", pageCount)
        put("postedAt", postedAt); put("language", language); put("fileSize", fileSize); put("sourceSite", sourceSite)
        put("isFavorite", isFavorite); put("favoritedAt", favoritedAt); put("lastReadPage", lastReadPage); put("lastReadAt", lastReadAt)
    }

    private fun JSONObject.toGalleryEntity() = GalleryEntity(
        gid = getLong("gid"), token = optString("token"), title = optString("title"), subtitle = optString("subtitle"), coverUrl = optString("coverUrl"),
        category = optString("category", "MISC"), uploader = optString("uploader"), rating = optDouble("rating").toFloat(), pageCount = optInt("pageCount"),
        postedAt = optString("postedAt"), language = optString("language"), fileSize = optString("fileSize"), sourceSite = optString("sourceSite", "E_HENTAI"),
        isFavorite = optBoolean("isFavorite"), favoritedAt = optLong("favoritedAt"), lastReadPage = optInt("lastReadPage", 1), lastReadAt = optLong("lastReadAt")
    )

    @StringRes
    fun messageRes(): Int? = _message.value
}
