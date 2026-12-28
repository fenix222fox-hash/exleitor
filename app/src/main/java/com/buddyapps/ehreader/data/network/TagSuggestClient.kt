package com.buddyapps.ehreader.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TagSuggestClient @Inject constructor(
    private val client: OkHttpClient
) {
    suspend fun suggest(text: String): List<String> = withContext(Dispatchers.IO) {
        val query = text.trim()
        if (query.length < 2) return@withContext emptyList()
        val body = """{"method":"tagsuggest","text":${Json.encodeToString(kotlinx.serialization.serializer<String>(), query)}}"""
        val request = Request.Builder()
            .url("https://api.e-hentai.org/api.php")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                parse(response.body?.string().orEmpty())
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        fun parse(raw: String): List<String> {
            val tags = runCatching { Json.parseToJsonElement(raw).jsonObject["tags"]?.jsonObject }.getOrNull() ?: return emptyList()
            return tags.values.mapNotNull { element ->
                val item = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
                val ns = item["ns"]?.jsonPrimitive?.content.orEmpty()
                val name = item["tn"]?.jsonPrimitive?.content.orEmpty()
                if (name.isBlank()) null else if (ns.isBlank()) name else "$ns:$name"
            }.take(8)
        }
    }
}
