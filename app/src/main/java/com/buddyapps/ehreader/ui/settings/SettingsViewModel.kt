package com.buddyapps.ehreader.ui.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.network.AuthRepository
import com.buddyapps.ehreader.data.network.LoginResult
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.AppSettings
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.LoginStatus
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settings
    val loginStatus: StateFlow<LoginStatus> = authRepository.loginStatus
    val customDownloadFolder: StateFlow<String?> = settingsRepository.customDownloadFolder

    fun setCustomDownloadFolder(uri: String?) = settingsRepository.setCustomDownloadFolder(uri)

    private val _username = MutableStateFlow(settingsRepository.getCredentials().username)
    val username: StateFlow<String> = _username.asStateFlow()

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password.asStateFlow()

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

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
    }

    fun completeWebLogin(cookies: Map<String, String>) {
        if (_isLoggingIn.value) return
        _isLoggingIn.value = true
        _loginError.value = null
        viewModelScope.launch {
            try {
                when (val result = authRepository.completeBrowserLogin(cookies)) {
                    is LoginResult.Success -> {
                        _isWebLoginOpen.value = false
                        _message.value = R.string.settings_login_success
                    }
                    is LoginResult.Failure -> _loginError.value = result.message
                }
            } finally {
                _isLoggingIn.value = false
            }
        }
    }

    init {
        authRepository.refreshStatus()
    }

    fun onUsernameChange(value: String) {
        _username.value = value
        _loginError.value = null
        consumeMessage()
    }

    fun onPasswordChange(value: String) {
        _password.value = value
        _loginError.value = null
        consumeMessage()
    }

    fun login() {
        if (_username.value.isBlank() || _password.value.isBlank()) {
            _message.value = R.string.settings_error_blank
            return
        }
        _isLoggingIn.value = true
        _loginError.value = null
        viewModelScope.launch {
            when (val result = authRepository.login(_username.value, _password.value)) {
                is LoginResult.Success -> {
                    _password.value = ""
                    _message.value = R.string.settings_login_success
                }

                is LoginResult.Failure -> {
                    _loginError.value = result.message
                    _message.value = when (result.error) {
                        SourceError.AuthRequired -> R.string.error_auth_required
                        is SourceError.RateLimited -> R.string.error_rate_limited
                        SourceError.Offline -> R.string.error_offline
                        SourceError.Timeout -> R.string.error_timeout
                        is SourceError.Blocked -> R.string.error_blocked
                        is SourceError.ServiceUnavailable -> R.string.error_service_unavailable
                        is SourceError.Unknown -> R.string.error_unknown
                    }
                }
            }
            _isLoggingIn.value = false
        }
    }

    fun logout() {
        authRepository.logout()
        _password.value = ""
        _loginError.value = null
        _message.value = R.string.settings_logout_done
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun setSourceSite(site: SourceSite) = settingsRepository.updateSourceSite(site)

    fun setThemeFlavor(flavor: ThemeFlavor) = settingsRepository.updateThemeFlavor(flavor)

    fun setThemeMode(mode: ThemeMode) = settingsRepository.updateThemeMode(mode)

    fun setImageQuality(quality: ImageQuality) = settingsRepository.updateImageQuality(quality)

    fun setReadingMode(mode: ReadingMode) = settingsRepository.updateReadingMode(mode)

    @StringRes
    fun messageRes(): Int? = _message.value
}
