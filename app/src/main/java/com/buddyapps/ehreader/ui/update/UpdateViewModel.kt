package com.buddyapps.ehreader.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.data.update.ApkInstaller
import com.buddyapps.ehreader.data.update.AppUpdate
import com.buddyapps.ehreader.data.update.AppUpdateChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val checker: AppUpdateChecker,
    private val installer: ApkInstaller,
    private val settings: SettingsRepository,
    private val diagnostics: com.buddyapps.ehreader.data.diagnostics.DiagnosticLogger
) : ViewModel() {
    private val _available = MutableStateFlow<AppUpdate?>(null)
    val available: StateFlow<AppUpdate?> = _available.asStateFlow()
    private val _progress = MutableStateFlow<Int?>(null)
    val progress: StateFlow<Int?> = _progress.asStateFlow()
    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    fun check(manual: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (!manual && now - settings.lastUpdateCheckAt() < 12L * 60L * 60L * 1000L) return@launch
            settings.markUpdateCheck(now)
            diagnostics.event("updater", if (manual) "manual check" else "startup check")
            runCatching { checker.latest(settings.settings.value.includePrereleaseUpdates) }
                .onSuccess { update ->
                    if (update != null) _available.value = update
                    else if (manual) _message.value = com.buddyapps.ehreader.R.string.update_none
                }
                .onFailure { if (manual) _message.value = com.buddyapps.ehreader.R.string.update_check_failed }
        }
    }

    fun logNavigation(route: String) { diagnostics.event("nav", route) }

    fun dismiss() { _available.value = null }

    fun downloadAndInstall() {
        val update = _available.value ?: return
        viewModelScope.launch {
            _progress.value = 0
            runCatching {
                val apk = installer.download(update.apkUrl) { _progress.value = it }
                if (!installer.verifyDownloadedApk(apk, com.buddyapps.ehreader.BuildConfig.VERSION_CODE)) {
                    _message.value = com.buddyapps.ehreader.R.string.update_apk_rejected
                    return@runCatching
                }
                if (!installer.install(apk)) {
                    _message.value = com.buddyapps.ehreader.R.string.update_need_install_permission
                }
            }.onFailure { _message.value = com.buddyapps.ehreader.R.string.update_download_failed }
            _progress.value = null
        }
    }

    fun consumeMessage() { _message.value = null }
}
