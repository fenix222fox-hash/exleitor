package com.buddyapps.ehreader.data.network

import android.util.Log
import com.buddyapps.ehreader.data.settings.SettingsRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import javax.inject.Inject
import javax.inject.Singleton

private const val SESSION_COOKIE_EXPIRY = Long.MIN_VALUE
private const val OKHTTP_SESSION_MAX_DATE = 253402300799999L

internal object CookieExpiryPolicy {
    fun isSession(expiresAt: Long): Boolean = expiresAt == SESSION_COOKIE_EXPIRY || expiresAt >= OKHTTP_SESSION_MAX_DATE
    fun isValid(expiresAt: Long, now: Long): Boolean = isSession(expiresAt) || expiresAt >= now
}

object BrowserAuthCookieParser {
    private val allowedNames = setOf("ipb_member_id", "ipb_pass_hash", "igneous", "ipb_session_id", "sk")

    /** CookieManager exposes a request-cookie header per URL, not Set-Cookie attributes. */
    fun parse(headersByUrl: Map<String, String>): List<Cookie> = buildList {
        headersByUrl.forEach { (rawUrl, header) ->
            val url = runCatching { rawUrl.toHttpUrl() }.getOrNull() ?: return@forEach
            if (url.host !in setOf("forums.e-hentai.org", "e-hentai.org", "exhentai.org")) return@forEach
            splitCookieHeader(header).forEach { part ->
                val split = part.trim().split('=', limit = 2)
                if (split.size != 2) return@forEach
                val name = split[0].trim()
                val value = split[1].trim().removeSurrounding("\"")
                if (name !in allowedNames || value.isBlank() || value.equals("deleted", true)) return@forEach
                Cookie.parse(url, "$name=$value; Path=/; Secure")?.let(::add)
            }
        }
    }

    private fun splitCookieHeader(header: String): List<String> {
        val parts = mutableListOf<String>()
        var quoted = false
        var start = 0
        header.forEachIndexed { index, char ->
            if (char == '\"') quoted = !quoted
            if (char == ';' && !quoted) {
                parts += header.substring(start, index)
                start = index + 1
            }
        }
        if (start <= header.length) parts += header.substring(start)
        return parts
    }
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
            .path(path)
        if (!CookieExpiryPolicy.isSession(expiresAt)) builder.expiresAt(expiresAt)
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
    private var loaded = false

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            ensureLoaded()
            val now = System.currentTimeMillis()
            for (cookie in cookies) {
                val key = cookieKey(cookie)
                if (isExpired(cookie, now) || cookie.value.equals("deleted", true)) {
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
            ensureLoaded()
            val now = System.currentTimeMillis()
            val expired = cookiesByKey.entries.filter { isExpired(it.value, now) }.map { it.key }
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
                if (url.host.endsWith("e-hentai.org") || url.host.endsWith("exhentai.org")) {
                    // Cookies de login do fórum precisam acompanhar os dois catálogos.
                    val targetDomain = if (url.host.endsWith("exhentai.org")) "exhentai.org" else "e-hentai.org"
                    val authCookies = cookiesByKey.values.filter {
                        it.name == "ipb_member_id" || it.name == "ipb_pass_hash"
                    }
                    for (auth in authCookies) {
                        val propagated = Cookie.Builder()
                            .name(auth.name)
                            .value(auth.value)
                            .domain(targetDomain)
                            .path(auth.path)
                        if (auth.expiresAt != SESSION_COOKIE_EXPIRY) propagated.expiresAt(auth.expiresAt)
                        if (auth.secure) propagated.secure()
                        if (auth.httpOnly) propagated.httpOnly()
                        val copy = propagated.build()
                        matched.removeAll { it.name == auth.name }
                        matched += copy
                    }
                }
            }
            return matched
        }
    }

    fun importBrowserCookies(cookieHeaders: Map<String, String>) {
        val collected = BrowserAuthCookieParser.parse(cookieHeaders)
        synchronized(lock) {
            ensureLoaded()
            collected.forEach { cookie -> cookiesByKey[cookieKey(cookie)] = cookie }
            persistToPrefs()
        }
    }

    fun hasValidAuthCookies(): Boolean {
        synchronized(lock) {
            ensureLoaded()
            val memberId = getCookieValue("ipb_member_id")
            val passHash = getCookieValue("ipb_pass_hash")
            return !memberId.isNullOrBlank() && memberId != "0" && !passHash.isNullOrBlank()
        }
    }

    fun authExpirationTime(): Long? = synchronized(lock) {
        ensureLoaded()
        val now = System.currentTimeMillis()
        cookiesByKey.values.filter { it.name in setOf("ipb_member_id", "ipb_pass_hash") && !CookieExpiryPolicy.isSession(it.expiresAt) && it.expiresAt > now }
            .minOfOrNull { it.expiresAt }
    }

    fun getMemberId(): String {
        synchronized(lock) {
            ensureLoaded()
            return getCookieValue("ipb_member_id").orEmpty()
        }
    }

    fun hasExHentaiCookie(): Boolean {
        synchronized(lock) {
            ensureLoaded()
            val igneous = getCookieValue("igneous")
            return hasValidAuthCookies() && !igneous.isNullOrBlank() && igneous != "mystery"
        }
    }

    fun clearAuthCookies() {
        synchronized(lock) {
            ensureLoaded()
            val authNames = AUTH_COOKIE_NAMES
            val keysToRemove = cookiesByKey.entries
                .filter { it.value.name in authNames }
                .map { it.key }
            keysToRemove.forEach { cookiesByKey.remove(it) }
            persistToPrefs()
        }
    }

    private fun getCookieValue(name: String): String? {
        val now = System.currentTimeMillis()
        return cookiesByKey.values.firstOrNull { it.name == name && !isExpired(it, now) }?.value
    }

    private fun cookieKey(cookie: Cookie): String =
        "${cookie.domain}|${cookie.path}|${cookie.name}"

    private fun isExpired(cookie: Cookie, now: Long): Boolean =
        !CookieExpiryPolicy.isValid(cookie.expiresAt, now)

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        loadFromPrefs()
    }

    private fun loadFromPrefs() {
        val prefs = settingsRepository.getEncryptedPrefs() ?: return
        val primary = prefs.getString(KEY_COOKIES_JSON, null) ?: return
        val decoded = runCatching { json.decodeFromString<List<StoredCookie>>(primary) }
        val raw = if (decoded.isSuccess) primary else {
            Log.w(TAG, "Cookie store is unreadable; trying the last valid backup")
            prefs.getString(KEY_COOKIES_BACKUP, null)?.takeIf { backup ->
                runCatching { json.decodeFromString<List<StoredCookie>>(backup) }.isSuccess
            } ?: run {
                Log.e(TAG, "Cookie store and backup are unreadable")
                return
            }
        }
        val stored = runCatching { json.decodeFromString<List<StoredCookie>>(raw) }.getOrElse {
            Log.e(TAG, "Unable to decode cookie store", it)
            return
        }
        val now = System.currentTimeMillis()
        var changed = false
        for (item in stored) {
            if (CookieExpiryPolicy.isValid(item.expiresAt, now)) {
                runCatching { item.toOkHttpCookie() }
                    .onSuccess { cookiesByKey[cookieKey(it)] = it }
                    .onFailure { Log.w(TAG, "Skipping invalid stored cookie") }
            } else changed = true
        }
        if (changed || raw != primary) persistToPrefs()
    }

    @Suppress("ApplySharedPref")
    private fun persistToPrefs() {
        val stored = cookiesByKey.values.map { StoredCookie.from(it) }
        val raw = json.encodeToString(stored)
        val prefs = settingsRepository.getEncryptedPrefs() ?: return
        val editor = prefs.edit()
        val previous = prefs.getString(KEY_COOKIES_JSON, null)
        if (previous != null && runCatching { json.decodeFromString<List<StoredCookie>>(previous) }.isSuccess) {
            editor.putString(KEY_COOKIES_BACKUP, previous)
        }
        editor.putString(KEY_COOKIES_JSON, raw)
        // commit() evita perder a sessão se o processo morrer logo após o login.
        editor.commit()
    }

    companion object {
        private const val KEY_COOKIES_JSON = "persisted_cookies_json"
        private const val KEY_COOKIES_BACKUP = "persisted_cookies_backup"
        private const val TAG = "PersistentCookieJar"
        val AUTH_COOKIE_NAMES = setOf("ipb_member_id", "ipb_pass_hash", "igneous", "ipb_session_id", "sk")
    }
}
