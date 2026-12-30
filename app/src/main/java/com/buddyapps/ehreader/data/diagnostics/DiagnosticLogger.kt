package com.buddyapps.ehreader.data.diagnostics

import android.content.Context
import android.os.Build
import android.util.Log
import com.buddyapps.ehreader.BuildConfig
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.GalleryListLayout
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceSite
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DiagnosticLogger @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val lock = Any()
    private val logDir = File(context.filesDir, "logs")
    private val logFile = File(logDir, "app-events.log")

    fun isEnabled(): Boolean = settingsRepository.diagnosticLogsEnabled()

    fun record(
        operation: DiagnosticOperation,
        outcome: DiagnosticOutcome,
        detail: DiagnosticDetail = DiagnosticDetail.NONE,
        sourceSite: SourceSite? = null,
        layout: GalleryListLayout? = null,
        coverCount: Int? = null,
        reason: String? = null
    ) {
        val source = sourceSite?.name?.lowercase(Locale.ROOT) ?: "na"
        val selectedLayout = layout?.name?.lowercase(Locale.ROOT) ?: "na"
        val covers = coverCount?.coerceIn(0, 200)?.toString() ?: "na"
        val detailText = reason?.let { LogRedactor.redact(it).replace(Regex("\\s+"), " ").take(80) }?.ifBlank { null } ?: detail.code
        append("operation=${operation.code} outcome=${outcome.code} detail=$detailText source=$source layout=$selectedLayout covers=$covers")
    }

    fun event(tag: String, message: String) {
        append("$tag ${LogRedactor.redact(message)}")
    }

    fun crash(thread: Thread, error: Throwable) {
        val writer = StringWriter()
        error.printStackTrace(PrintWriter(writer))
        val detail = LogRedactor.redact("crash thread=${thread.name} exception=${error.javaClass.name} message=${error.message.orEmpty()}\n${writer}")
        appendSync(detail)
        runCatching {
            logDir.mkdirs()
            File(logDir, "crash.log").writeText(detail)
        }
    }

    fun notePreviousCrash() {
        val crashFile = File(logDir, "crash.log")
        if (crashFile.isFile && crashFile.length() > 0L) {
            appendSync("previous crash file present")
        }
    }

    fun logSizeBytes(): Long = synchronized(lock) {
        logDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun clear() = synchronized(lock) {
        logDir.listFiles()?.forEach { it.delete() }
    }

    fun exportText(): String = synchronized(lock) {
        buildString {
            appendLine("ExLeitor diagnostic logs")
            appendLine("version=${BuildConfig.VERSION_NAME} versionCode=${BuildConfig.VERSION_CODE}")
            appendLine("android=${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT}")
            appendLine("device=${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Cookies, authorization headers, and passwords are redacted.")
            appendLine()
            logDir.listFiles()?.sortedBy { it.name }?.forEach { file ->
                appendLine("## ${file.name}")
                appendLine(LogRedactor.redact(file.readText()))
            }
        }
    }

    private fun append(line: String) {
        if (!isEnabled()) return
        appendSync(line)
    }

    private fun appendSync(line: String) {
        synchronized(lock) {
            runCatching {
                logDir.mkdirs()
                rotateIfNeeded()
                val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.format(Date())
                logFile.appendText("$timestamp ${LogRedactor.redact(line)}\n")
            }.onFailure { Log.w("DiagnosticLogger", "Could not append diagnostic event", it) }
        }
    }

    private fun rotateIfNeeded() {
        val files = logDir.listFiles()?.filter { it.name.startsWith("app-events") }.orEmpty()
        val total = files.sumOf { it.length() }
        if (logFile.length() < MAX_FILE_BYTES && total < MAX_TOTAL_BYTES) return
        File(logDir, "app-events.3.log").delete()
        File(logDir, "app-events.2.log").renameTo(File(logDir, "app-events.3.log"))
        File(logDir, "app-events.1.log").renameTo(File(logDir, "app-events.2.log"))
        if (logFile.exists()) logFile.renameTo(File(logDir, "app-events.1.log"))
    }

    companion object {
        private const val MAX_FILE_BYTES = 512 * 1024L
        private const val MAX_TOTAL_BYTES = 2 * 1024 * 1024L
    }
}

enum class DiagnosticOperation(val code: String) {
    APP_START("app_start"), SEARCH("search"), POPULAR("popular"), GALLERY_DETAIL("gallery_detail"),
    READER_CHUNK("reader_chunk"), IMAGE_RESOLVE("image_resolve"), LOGIN("login"), LOGOUT("logout"), FAVORITE("favorite"), DOWNLOAD("download"), DIAGNOSTIC_EXPORT("diagnostic_export"), SETTINGS_CHANGE("settings_change"), BACKUP("backup"), BETA_IMAGE_RETRY("image_retry")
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
