package com.buddyapps.ehreader.data.network

import com.buddyapps.ehreader.data.settings.SettingsRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import javax.inject.Inject
import javax.inject.Singleton

object BrowserAuthCookieParser {
    private val allowedNames = setOf("ipb_member_id", "ipb_pass_hash", "igneous", "ipb_session_id", "sk")

    fun parse(headers: Map<String, String>): Map<String, String> = headers.values.asSequence()
        .flatMap { it.split(';').asSequence() }
        .mapNotNull { part ->
            val split = part.trim().split('=', limit = 2)
            if (split.size == 2) split[0].trim() to split[1].trim() else null
        }
        .filter { (name, value) -> name in allowedNames && value.isNotBlank() && value != "deleted" }
        .toMap()
}

@Serializable
private data class StoredCookie(
    val name: String,
    val value: String,
    val expiresAt: Long,
    val domain: String,
    val path: String,
    val secure: Boolean,
    val httpOnly: Boolean,
    val hostOnly: Boolean
) {
    fun toOkHttpCookie(): Cookie {
        val builder = Cookie.Builder()
            .name(name)
            .value(value)
            .expiresAt(expiresAt)
            .path(path)
        if (hostOnly) builder.hostOnlyDomain(domain) else builder.domain(domain)
        if (secure) builder.secure()
        if (httpOnly) builder.httpOnly()
        return builder.build()
    }

    companion object {
        fun from(cookie: Cookie): StoredCookie = StoredCookie(
            name = cookie.name,
            value = cookie.value,
            expiresAt = cookie.expiresAt,
            domain = cookie.domain,
            path = cookie.path,
            secure = cookie.secure,
            httpOnly = cookie.httpOnly,
            hostOnly = cookie.hostOnly
        )
    }
}

@Singleton
class PersistentCookieJar @Inject constructor(
    private val settingsRepository: SettingsRepository
) : CookieJar {

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private val cookiesByKey = LinkedHashMap<String, Cookie>()

    init {
        loadFromPrefs()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            for (cookie in cookies) {
                val key = cookieKey(cookie)
                if (cookie.expiresAt < now || cookie.value == "deleted") {
                    cookiesByKey.remove(key)
                } else {
                    cookiesByKey[key] = cookie
                }
            }
            persistToPrefs()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val expired = cookiesByKey.entries.filter { it.value.expiresAt < now }.map { it.key }
            if (expired.isNotEmpty()) {
                expired.forEach { cookiesByKey.remove(it) }
                persistToPrefs()
            }

            val matched = cookiesByKey.values.filter { it.matches(url) }.toMutableList()
            if (url.host.endsWith("e-hentai.org") || url.host.endsWith("exhentai.org")) {
                if (matched.none { it.name == "nw" }) {
                    matched += Cookie.Builder()
                        .name("nw")
                        .value("1")
                        .domain(url.host)
                        .path("/")
                        .build()
                }
                if (matched.none { it.name == "sl" }) {
                    matched += Cookie.Builder()
                        .name("sl")
                        .value("dm_2")
                        .domain(url.host)
                        .path("/")
                        .build()
                }
                if (url.host.endsWith("exhentai.org")) {
                    // Propagate ipb_* auth cookies from e-hentai.org if ExHentai needs them
                    val authCookies = cookiesByKey.values.filter {
                        it.name == "ipb_member_id" || it.name == "ipb_pass_hash"
                    }
                    for (auth in authCookies) {
                        if (matched.none { it.name == auth.name }) {
                            matched += Cookie.Builder()
                                .name(auth.name)
                                .value(auth.value)
                                .domain("exhentai.org")
                                .path("/")
                                .build()
                        }
                    }
                }
            }
            return matched
        }
    }

    fun importBrowserCookies(cookieHeaders: Map<String, String>) {
        val collected = BrowserAuthCookieParser.parse(cookieHeaders)
        synchronized(lock) {
            val expires = System.currentTimeMillis() + BROWSER_COOKIE_LIFETIME_MS
            collected.forEach { (name, value) ->
                val domain = if (name == "igneous") "exhentai.org" else "e-hentai.org"
                val cookie = Cookie.Builder()
                    .name(name)
                    .value(value)
                    .domain(domain)
                    .path("/")
                    .expiresAt(expires)
                    .secure()
                    .build()
                cookiesByKey[cookieKey(cookie)] = cookie
            }
            persistToPrefs()
        }
    }

    fun hasValidAuthCookies(): Boolean {
        synchronized(lock) {
            val memberId = getCookieValue("ipb_member_id")
            val passHash = getCookieValue("ipb_pass_hash")
            return !memberId.isNullOrBlank() && memberId != "0" && !passHash.isNullOrBlank()
        }
    }

    fun authExpirationTime(): Long? = synchronized(lock) {
        val now = System.currentTimeMillis()
        cookiesByKey.values.filter { it.name in setOf("ipb_member_id", "ipb_pass_hash") && it.expiresAt > now }
            .minOfOrNull { it.expiresAt }
    }

    fun getMemberId(): String {
        synchronized(lock) {
            return getCookieValue("ipb_member_id").orEmpty()
        }
    }

    fun hasExHentaiCookie(): Boolean {
        synchronized(lock) {
            val igneous = getCookieValue("igneous")
            return hasValidAuthCookies() && !igneous.isNullOrBlank() && igneous != "mystery"
        }
    }

    fun clearAuthCookies() {
        synchronized(lock) {
            val authNames = setOf("ipb_member_id", "ipb_pass_hash", "igneous", "ipb_session_id", "sk")
            val keysToRemove = cookiesByKey.entries
                .filter { it.value.name in authNames }
                .map { it.key }
            keysToRemove.forEach { cookiesByKey.remove(it) }
            persistToPrefs()
        }
    }

    private fun getCookieValue(name: String): String? {
        val now = System.currentTimeMillis()
        return cookiesByKey.values.firstOrNull { it.name == name && it.expiresAt >= now }?.value
    }

    private fun cookieKey(cookie: Cookie): String =
        "${cookie.domain}|${cookie.path}|${cookie.name}"

    private fun loadFromPrefs() {
        val raw = settingsRepository.getEncryptedPrefs().getString(KEY_COOKIES_JSON, null) ?: return
        val stored = runCatching { json.decodeFromString<List<StoredCookie>>(raw) }.getOrNull() ?: return
        val now = System.currentTimeMillis()
        var changed = false
        for (item in stored) {
            if (item.expiresAt >= now) {
                val cookie = item.toOkHttpCookie()
                cookiesByKey[cookieKey(cookie)] = cookie
            } else {
                changed = true
            }
        }
        if (changed) persistToPrefs()
    }

    private fun persistToPrefs() {
        val stored = cookiesByKey.values.map { StoredCookie.from(it) }
        val raw = json.encodeToString(stored)
        settingsRepository.getEncryptedPrefs()
            .edit()
            .putString(KEY_COOKIES_JSON, raw)
            .apply()
    }

    companion object {
        private const val KEY_COOKIES_JSON = "persisted_cookies_json"
        private const val BROWSER_COOKIE_LIFETIME_MS = 30L * 24L * 60L * 60L * 1000L

    }
}
