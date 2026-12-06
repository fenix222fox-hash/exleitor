package com.buddyapps.ehreader.data.diagnostics

import android.content.Context
import android.util.Log
import com.buddyapps.ehreader.BuildConfig
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.GalleryListLayout
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Beta diagnostics only. Values are enums so user content, URLs, cookies and credentials cannot enter the log. */
@Singleton
class DiagnosticLogger @Inject constructor(
    @ApplicationContext context: Context
) {
    private val lock = Any()
    private val logFile = File(context.filesDir, "diagnostics/app-events.log")

    fun record(operation: DiagnosticOperation, outcome: DiagnosticOutcome, detail: DiagnosticDetail = DiagnosticDetail.NONE, sourceSite: SourceSite? = null, layout: GalleryListLayout? = null, coverCount: Int? = null) {
        if (!BuildConfig.BETA_DIAGNOSTICS) return
        synchronized(lock) {
            runCatching {
                logFile.parentFile?.mkdirs()
                if (logFile.length() > MAX_LOG_BYTES) {
                    val previous = File(logFile.parentFile, "app-events.previous.log")
                    previous.delete()
                    logFile.renameTo(previous)
                }
                val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.format(Date())
                if (!logFile.exists() || logFile.length() == 0L) {
                    logFile.appendText("# ExLeitor beta diagnostics; version=${BuildConfig.VERSION_NAME}; sdk=${android.os.Build.VERSION.SDK_INT}; personal content excluded\n")
                }
                val source = sourceSite?.name?.lowercase(Locale.ROOT) ?: "na"
                val selectedLayout = layout?.name?.lowercase(Locale.ROOT) ?: "na"
                val covers = coverCount?.coerceIn(0, 200)?.toString() ?: "na"
                logFile.appendText("$timestamp operation=${operation.code} outcome=${outcome.code} detail=${detail.code} source=$source layout=$selectedLayout covers=$covers\n")
            }.onFailure { Log.w("DiagnosticLogger", "Could not append diagnostic event", it) }
        }
    }

    fun exportText(): String = synchronized(lock) {
        buildString {
            append("ExLeitor beta diagnostics\n")
            append("version=${BuildConfig.VERSION_NAME}; sdk=${android.os.Build.VERSION.SDK_INT}\n")
            append("These logs contain only operation names and generic result categories.\n\n")
            val previous = File(logFile.parentFile, "app-events.previous.log")
            if (previous.exists()) append(previous.readText()).append('\n')
            if (logFile.exists()) append(logFile.readText())
        }
    }

    companion object { private const val MAX_LOG_BYTES = 512 * 1024L }
}

enum class DiagnosticOperation(val code: String) {
    APP_START("app_start"), SEARCH("search"), POPULAR("popular"), GALLERY_DETAIL("gallery_detail"),
    READER_CHUNK("reader_chunk"), IMAGE_RESOLVE("image_resolve"), LOGIN("login"), FAVORITE("favorite"), DOWNLOAD("download"), DIAGNOSTIC_EXPORT("diagnostic_export"), SETTINGS_CHANGE("settings_change"), BACKUP("backup"), BETA_IMAGE_RETRY("image_retry")
}

enum class DiagnosticOutcome(val code: String) {
    START("start"), SUCCESS("success"), EMPTY("empty"), RETRY("retry"),
    OFFLINE("offline"), RATE_LIMITED("rate_limited"), BLOCKED("blocked"), AUTH_REQUIRED("auth_required"), ERROR("error")
}

enum class DiagnosticDetail(val code: String) {
    NONE("none"), TRANSIENT_HTTP("transient_http"), CONNECTION("connection"), HTTP_OTHER("http_other"), PERMISSION("permission"),
    THUMBNAIL_BATCH("thumbnail_batch"), IMAGE_BATCH("image_batch")
}

fun SourceError.toDiagnosticOutcome(): DiagnosticOutcome = when (this) {
    SourceError.Offline, SourceError.Timeout -> DiagnosticOutcome.OFFLINE
    is SourceError.RateLimited -> DiagnosticOutcome.RATE_LIMITED
    is SourceError.Blocked -> DiagnosticOutcome.BLOCKED
    SourceError.AuthRequired -> DiagnosticOutcome.AUTH_REQUIRED
    is SourceError.ServiceUnavailable, is SourceError.Unknown -> DiagnosticOutcome.ERROR
}
