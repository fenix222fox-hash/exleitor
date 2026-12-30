package com.buddyapps.ehreader.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.buddyapps.ehreader.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale

private val dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val dateTimeSeconds = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val dateOnly = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val commentDate = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.ENGLISH)

/** E-Hentai publishes gallery and comment timestamps in UTC. */
fun postedAtMillis(postedAt: String): Long? {
    val value = postedAt.trim().replace(Regex("\\s+"), " ")
    if (value.isEmpty()) return null
    parseUtc(value, dateTimeSeconds)?.let { return it }
    parseUtc(value, dateTime)?.let { return it }
    parseUtc(value, commentDate)?.let { return it }
    val commentPrefix = Regex("""(?i)posted on\s+(.+?)(?:\s+by:.*)?$""").find(value)?.groupValues?.getOrNull(1)
    if (!commentPrefix.isNullOrBlank()) {
        parseUtc(commentPrefix.trim(), commentDate)?.let { return it }
    }
    return runCatching {
        LocalDate.parse(value.take(10), dateOnly).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    }.getOrNull()
}

fun formatPostedAtLocal(
    postedAt: String,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault()
): String {
    val millis = postedAtMillis(postedAt) ?: return postedAt
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", locale).withZone(zone)
    return formatter.format(Instant.ofEpochMilli(millis))
}

private fun parseUtc(value: String, formatter: DateTimeFormatter): Long? = try {
    LocalDateTime.parse(value, formatter).toInstant(ZoneOffset.UTC).toEpochMilli()
} catch (_: DateTimeParseException) {
    null
}

@Composable
fun relativePostedAt(postedAt: String, nowMillis: Long = System.currentTimeMillis()): String {
    val posted = postedAtMillis(postedAt) ?: return postedAt
    val minutes = ChronoUnit.MINUTES.between(
        Instant.ofEpochMilli(posted),
        Instant.ofEpochMilli(nowMillis)
    )
    if (minutes < 0) return stringResource(R.string.time_just_now)
    return when {
        minutes < 1 -> stringResource(R.string.time_just_now)
        minutes < 60 -> stringResource(R.string.time_minutes_ago, minutes.toInt())
        minutes < 60 * 24 -> stringResource(R.string.time_hours_ago, (minutes / 60).toInt())
        minutes < 60 * 48 -> stringResource(R.string.time_yesterday)
        minutes < 60 * 24 * 30 -> stringResource(R.string.time_days_ago, (minutes / (60 * 24)).toInt())
        else -> formatPostedAtLocal(postedAt)
    }
}
