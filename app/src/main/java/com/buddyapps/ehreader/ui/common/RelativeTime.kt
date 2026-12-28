package com.buddyapps.ehreader.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.buddyapps.ehreader.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val dateOnly = DateTimeFormatter.ofPattern("yyyy-MM-dd")

fun postedAtMillis(postedAt: String): Long? {
    val value = postedAt.trim()
    if (value.isEmpty()) return null
    return runCatching {
        LocalDateTime.parse(value, dateTime).toInstant(ZoneOffset.UTC).toEpochMilli()
    }.recoverCatching {
        LocalDate.parse(value.take(10), dateOnly).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    }.getOrNull()
}

@Composable
fun relativePostedAt(postedAt: String, nowMillis: Long = System.currentTimeMillis()): String {
    val posted = postedAtMillis(postedAt) ?: return postedAt
    val minutes = ChronoUnit.MINUTES.between(
        java.time.Instant.ofEpochMilli(posted),
        java.time.Instant.ofEpochMilli(nowMillis)
    ).coerceAtLeast(0)
    return when {
        minutes < 1 -> stringResource(R.string.time_just_now)
        minutes < 60 -> stringResource(R.string.time_minutes_ago, minutes.toInt())
        minutes < 60 * 24 -> stringResource(R.string.time_hours_ago, (minutes / 60).toInt())
        minutes < 60 * 48 -> stringResource(R.string.time_yesterday)
        minutes < 60 * 24 * 30 -> stringResource(R.string.time_days_ago, (minutes / (60 * 24)).toInt())
        else -> postedAt
    }
}
