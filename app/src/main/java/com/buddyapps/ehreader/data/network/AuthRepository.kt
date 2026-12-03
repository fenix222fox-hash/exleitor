package com.buddyapps.ehreader.data.network

import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.LoginStatus
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.FormBody
import javax.inject.Inject
import javax.inject.Singleton

sealed interface LoginResult {
    data class Success(val status: LoginStatus) : LoginResult
    data class Failure(val error: SourceError, val message: String) : LoginResult
}

@Singleton
class AuthRepository @Inject constructor(
    private val cookieJar: PersistentCookieJar,
    private val requestCoordinator: RequestCoordinator,
    private val settingsRepository: SettingsRepository
) {
    private val _loginStatus = MutableStateFlow(buildCurrentStatus())
    val loginStatus: StateFlow<LoginStatus> = _loginStatus.asStateFlow()

    fun refreshStatus() {
        _loginStatus.value = buildCurrentStatus()
    }

    suspend fun login(username: String, password: String): LoginResult {
        val cleanUser = username.trim()
        if (cleanUser.isBlank() || password.isBlank()) {
            return LoginResult.Failure(
                SourceError.AuthRequired,
                "Usuário e senha são obrigatórios"
            )
        }

        settingsRepository.saveCredentials(cleanUser, password)
        cookieJar.clearAuthCookies()

        val formBody = FormBody.Builder()
            .add("CookieDate", "1")
            .add("b", "d")
            .add("bt", "1-1")
            .add("UserName", cleanUser)
            .add("PassWord", password)
            .add("ipb_login_submit", "Login!")
            .build()

        return try {
            val response = requestCoordinator.postForm(
                url = LOGIN_URL,
                body = formBody,
                referer = LOGIN_REFERER
            )

            val lowerBody = response.body.lowercase()
            if (lowerBody.contains("username or password incorrect") ||
                lowerBody.contains("wrong password") ||
                lowerBody.contains("could not locate a member")
            ) {
                cookieJar.clearAuthCookies()
                _loginStatus.value = buildCurrentStatus()
                return LoginResult.Failure(
                    SourceError.AuthRequired,
                    "Usuário ou senha inválidos"
                )
            }

            if (!cookieJar.hasValidAuthCookies()) {
                _loginStatus.value = buildCurrentStatus()
                return LoginResult.Failure(
                    SourceError.AuthRequired,
                    "Cookies de sessão não recebidos (ipb_member_id/ipb_pass_hash)"
                )
            }

            // Probe ExHentai to acquire/validate igneous cookie
            runCatching {
                requestCoordinator.getHtml(
                    url = EXHENTAI_URL,
                    referer = E_HENTAI_URL
                )
            }

            val updated = buildCurrentStatus()
            _loginStatus.value = updated
            LoginResult.Success(updated)
        } catch (e: SourceException) {
            _loginStatus.value = buildCurrentStatus()
            LoginResult.Failure(e.error, e.message)
        }
    }

    fun logout() {
        cookieJar.clearAuthCookies()
        settingsRepository.clearCredentials()
        _loginStatus.value = buildCurrentStatus()
    }

    private fun buildCurrentStatus(): LoginStatus {
        val creds = settingsRepository.getCredentials()
        return LoginStatus(
            isLoggedIn = cookieJar.hasValidAuthCookies(),
            memberId = cookieJar.getMemberId(),
            hasExHentaiAccess = cookieJar.hasExHentaiCookie(),
            username = creds.username
        )
    }

    companion object {
        private const val LOGIN_URL = "https://forums.e-hentai.org/index.php?act=Login&CODE=01"
        private const val LOGIN_REFERER = "https://forums.e-hentai.org/index.php?act=Login&CODE=00"
        private const val E_HENTAI_URL = "https://e-hentai.org/"
        private const val EXHENTAI_URL = "https://exhentai.org/"
    }
}
