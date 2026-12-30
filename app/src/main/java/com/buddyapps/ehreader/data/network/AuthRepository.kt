package com.buddyapps.ehreader.data.network

import android.content.Context
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.data.parser.EHentaiParser
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.LoginStatus
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.SourceSite
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CancellationException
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
    @ApplicationContext private val context: Context,
    private val cookieJar: PersistentCookieJar,
    private val requestCoordinator: RequestCoordinator,
    private val settingsRepository: SettingsRepository,
    private val parser: EHentaiParser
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
                context.getString(R.string.settings_error_blank)
            )
        }

        // Não apaga as credenciais salvas antes de verificar: falha transitória
        // (rede/rate limit) não pode destruir um login que ainda é válido.
        cookieJar.clearAuthCookies()

        var eHSessionVerified = false
        return try {
            // 1) Abre o formulário para receber os cookies de sessão do fórum.
            requestCoordinator.getHtml(url = LOGIN_PAGE_URL, referer = FORUMS_HOME_URL)

            // 2) POST real na página de login, com Referer e Origin do fórum.
            val formBody = FormBody.Builder()
                .add("CookieDate", "1")
                .add("b", "d")
                .add("bt", "1-1")
                .add("UserName", cleanUser)
                .add("PassWord", password)
                .add("ipb_login_submit", "Login!")
                .build()

            val response = requestCoordinator.postForm(
                url = LOGIN_SUBMIT_URL,
                body = formBody,
                referer = LOGIN_PAGE_URL,
                origin = FORUMS_ORIGIN
            )

            val lowerBody = response.body.lowercase()
            if (lowerBody.contains("username or password incorrect") ||
                lowerBody.contains("wrong password") ||
                lowerBody.contains("could not locate a member")
            ) {
                cookieJar.clearAuthCookies()
                settingsRepository.clearCredentials()
                _loginStatus.value = buildCurrentStatus()
                return LoginResult.Failure(
                    SourceError.AuthRequired,
                    context.getString(R.string.login_error_invalid)
                )
            }

            if (!cookieJar.hasValidAuthCookies()) {
                _loginStatus.value = buildCurrentStatus()
                return LoginResult.Failure(
                    SourceError.AuthRequired,
                    context.getString(R.string.login_error_no_cookies)
                )
            }

            // 3) Verifica a sessão no E-Hentai lendo o nome da conta no cabeçalho.
            val home = requestCoordinator.getHtml(url = E_HENTAI_URL, referer = FORUMS_HOME_URL)
            parser.checkForErrorPage(home.body, SourceSite.E_HENTAI)
            val accountName = parser.parseAccountName(home.body)
                ?.takeIf { it.isNotBlank() }
                ?: cleanUser
            if (home.code !in 200..299 || !cookieJar.hasValidAuthCookies()) {
                cookieJar.clearAuthCookies()
                _loginStatus.value = buildCurrentStatus()
                return LoginResult.Failure(
                    SourceError.AuthRequired,
                    context.getString(R.string.login_error_session)
                )
            }

            eHSessionVerified = true
            if (!settingsRepository.saveCredentials(cleanUser, password)) {
                throw IllegalStateException(context.getString(R.string.settings_credentials_storage_error))
            }

            // 4) ExHentai usa outro domínio: visitar o site obtém o cookie igneous.
            //    Falha aqui não invalida a sessão já confirmada no E-Hentai.
            var hasExHentaiAccess = false
            try {
                val ex = requestCoordinator.getHtml(url = EXHENTAI_URL, referer = E_HENTAI_URL)
                parser.checkForErrorPage(ex.body, SourceSite.EX_HENTAI)
                hasExHentaiAccess = cookieJar.hasExHentaiCookie() && ex.body.isNotBlank()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SourceException) {
                hasExHentaiAccess = false
            } catch (_: Exception) {
                hasExHentaiAccess = false
            }

            val updated = LoginStatus(
                isLoggedIn = true,
                memberId = cookieJar.getMemberId(),
                hasExHentaiAccess = hasExHentaiAccess,
                username = accountName
            )
            _loginStatus.value = updated
            LoginResult.Success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SourceException) {
            if (!eHSessionVerified) {
                settingsRepository.clearCredentials()
                cookieJar.clearAuthCookies()
            }
            _loginStatus.value = buildCurrentStatus()
            LoginResult.Failure(e.error, e.message)
        } catch (e: Exception) {
            if (!eHSessionVerified) {
                settingsRepository.clearCredentials()
                cookieJar.clearAuthCookies()
            }
            _loginStatus.value = buildCurrentStatus()
            LoginResult.Failure(
                SourceError.Unknown(e.message.orEmpty()),
                e.message?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.login_error_session)
            )
        }
    }

    suspend fun loginWithCookies(memberId: String, passHash: String, igneous: String): LoginResult {
        val id = memberId.trim()
        val hash = passHash.trim()
        if (id.isBlank() || hash.isBlank()) {
            return LoginResult.Failure(SourceError.AuthRequired, context.getString(R.string.login_cookie_blank))
        }
        val headers = mutableMapOf(
            "https://e-hentai.org/" to "ipb_member_id=$id; ipb_pass_hash=$hash",
            "https://forums.e-hentai.org/" to "ipb_member_id=$id; ipb_pass_hash=$hash"
        )
        if (igneous.isNotBlank()) {
            headers["https://exhentai.org/"] = "ipb_member_id=$id; ipb_pass_hash=$hash; igneous=${igneous.trim()}"
        }
        return completeBrowserLogin(headers)
    }

    suspend fun completeBrowserLogin(cookieHeaders: Map<String, String>): LoginResult {
        val priorUsername = settingsRepository.getCredentials().username
        settingsRepository.clearCredentials()
        cookieJar.clearAuthCookies()
        cookieJar.importBrowserCookies(cookieHeaders)
        if (!cookieJar.hasValidAuthCookies()) {
            _loginStatus.value = buildCurrentStatus()
            return LoginResult.Failure(
                SourceError.AuthRequired,
                context.getString(R.string.login_error_no_cookies)
            )
        }
        var eHSessionVerified = false
        return try {
            val home = requestCoordinator.getHtml(url = E_HENTAI_URL, referer = FORUMS_HOME_URL)
            parser.checkForErrorPage(home.body, SourceSite.E_HENTAI)
            if (home.code !in 200..299 || !cookieJar.hasValidAuthCookies()) {
                cookieJar.clearAuthCookies()
                _loginStatus.value = buildCurrentStatus()
                return LoginResult.Failure(SourceError.AuthRequired, context.getString(R.string.login_error_session))
            }
            val username = parser.parseAccountName(home.body)?.takeIf { it.isNotBlank() }
                ?: priorUsername.takeIf { it.isNotBlank() }
                ?: cookieJar.getMemberId()
            eHSessionVerified = true
            settingsRepository.saveCredentials(username, "")
            var hasExAccess = false
            try {
                val ex = requestCoordinator.getHtml(url = EXHENTAI_URL, referer = E_HENTAI_URL)
                parser.checkForErrorPage(ex.body, SourceSite.EX_HENTAI)
                hasExAccess = ex.code in 200..299 && cookieJar.hasExHentaiCookie()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SourceException) {
                hasExAccess = false
            } catch (_: Exception) {
                hasExAccess = false
            }
            val status = LoginStatus(
                isLoggedIn = true,
                memberId = cookieJar.getMemberId(),
                hasExHentaiAccess = hasExAccess,
                username = username
            )
            _loginStatus.value = status
            LoginResult.Success(status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SourceException) {
            if (!eHSessionVerified) {
                cookieJar.clearAuthCookies()
            }
            _loginStatus.value = buildCurrentStatus()
            LoginResult.Failure(e.error, e.message)
        } catch (e: Exception) {
            if (!eHSessionVerified) {
                cookieJar.clearAuthCookies()
            }
            _loginStatus.value = buildCurrentStatus()
            LoginResult.Failure(SourceError.Unknown(e.message.orEmpty()), e.message ?: context.getString(R.string.login_error_session))
        }
    }

    fun authExpirationTime(): Long? = cookieJar.authExpirationTime()

    suspend fun renewSession(): Boolean {
        return try {
            val response = requestCoordinator.getHtml(url = E_HENTAI_URL, referer = FORUMS_HOME_URL)
            parser.checkForErrorPage(response.body, SourceSite.E_HENTAI)
            val valid = response.code in 200..299 && cookieJar.hasValidAuthCookies()
            if (!valid) cookieJar.clearAuthCookies()
            _loginStatus.value = buildCurrentStatus()
            valid
        } catch (e: CancellationException) {
            throw e
        } catch (e: SourceException) {
            _loginStatus.value = buildCurrentStatus()
            if (e.error is SourceError.RateLimited || e.error is SourceError.Blocked) throw e
            false
        } catch (_: Exception) {
            _loginStatus.value = buildCurrentStatus()
            false
        }
    }

    /**
     * Garante que há uma sessão válida antes de uma operação que exige autenticação.
     *
     * Se já houver cookies válidos, retorna sucesso imediatamente.
     * Se não houver mas existirem credenciais salvas, tenta [renewSession] de forma transparente
     * antes de reportar erro ao usuário — assim uma sessão expirada não interrompe o fluxo.
     */
    suspend fun ensureAuthenticated(): LoginResult {
        // Já autenticado com cookies válidos.
        if (cookieJar.hasValidAuthCookies()) {
            return LoginResult.Success(buildCurrentStatus())
        }

        // Sessão do WebView não guarda senha. Tenta renovar visitando o site
        // antes de pedir login de novo.
        if (renewSession()) {
            return LoginResult.Success(buildCurrentStatus())
        }

        // A senha antiga não é mais usada. O login atual é só pelo WebView.
        settingsRepository.clearLegacyPassword()

        return LoginResult.Failure(
            SourceError.AuthRequired,
            context.getString(R.string.login_error_session)
        )
    }

    fun logout() {
        cookieJar.clearAuthCookies()
        settingsRepository.clearCredentials()
        settingsRepository.updateSourceSite(com.buddyapps.ehreader.data.network.ImageRefererPolicy.siteAfterLogout())
        clearBrowserCookies()
        _loginStatus.value = buildCurrentStatus()
    }

    fun clearBrowserCookies() {
        runCatching {
            val manager = android.webkit.CookieManager.getInstance()
            manager.removeAllCookies(null)
            manager.flush()
        }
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
        private const val FORUMS_HOME_URL = "https://forums.e-hentai.org/"
        private const val LOGIN_PAGE_URL = "https://forums.e-hentai.org/index.php?act=Login&CODE=00"
        private const val LOGIN_SUBMIT_URL = "https://forums.e-hentai.org/index.php?act=Login&CODE=01"
        private const val FORUMS_ORIGIN = "https://forums.e-hentai.org"
        private const val E_HENTAI_URL = "https://e-hentai.org/"
        private const val EXHENTAI_URL = "https://exhentai.org/"
    }
}
