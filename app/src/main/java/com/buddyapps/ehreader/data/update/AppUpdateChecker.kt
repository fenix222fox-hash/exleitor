package com.buddyapps.ehreader.data.update

import com.buddyapps.ehreader.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

data class AppUpdate(
    val tag: String,
    val notes: String,
    val apkUrl: String,
    val versionCode: Int?
)

@Singleton
class AppUpdateChecker @Inject constructor(
    private val client: OkHttpClient
) {
    suspend fun latest(includePrerelease: Boolean): AppUpdate? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/fenix222fox-hash/exleitor/releases?per_page=15")
            .header("Accept", "application/vnd.github+json")
            .build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
        parse(body, includePrerelease, BuildConfig.VERSION_CODE)
    }

    companion object {
        private val versionCodePattern = Regex("""versionCode:\s*(\d+)""")

        fun parse(raw: String, includePrerelease: Boolean, currentVersionCode: Int): AppUpdate? {
            val releases = Json.parseToJsonElement(raw).jsonArray
            for (element in releases) {
                val item = element.jsonObject
                if (item["draft"]?.jsonPrimitive?.booleanOrNull == true) continue
                val prerelease = item["prerelease"]?.jsonPrimitive?.booleanOrNull == true
                if (!includePrerelease && prerelease) continue
                val tag = item["tag_name"]?.jsonPrimitive?.content.orEmpty()
                val notes = item["body"]?.jsonPrimitive?.content.orEmpty()
                val remoteCode = versionCodePattern.find(notes)?.groupValues?.getOrNull(1)?.toIntOrNull()
                val assets = item["assets"]?.jsonArray ?: continue
                val apk = assets.firstNotNullOfOrNull { assetElement ->
                    val asset = assetElement.jsonObject
                    val name = asset["name"]?.jsonPrimitive?.content.orEmpty()
                    val url = asset["browser_download_url"]?.jsonPrimitive?.content.orEmpty()
                    if (name.startsWith("ExLeitor-") && name.endsWith(".apk") && UpdateApkPolicy.isAllowedDownloadUrl(url)) url else null
                }
                if (apk.isNullOrBlank()) continue
                val newer = when {
                    remoteCode != null -> remoteCode > currentVersionCode
                    else -> tag.removePrefix("v") != BuildConfig.VERSION_NAME && !prerelease
                }
                if (newer) return AppUpdate(tag, notes, apk, remoteCode)
            }
            return null
        }
    }
}
