package com.buddyapps.ehreader.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class RelativeTimeTest {
    @Test
    fun parsesDateTimeAsUtc() {
        val expected = LocalDateTime.of(2026, 12, 7, 5, 14).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(expected, postedAtMillis("2026-12-07 05:14"))
    }

    @Test
    fun parsesSecondsAsUtc() {
        val expected = LocalDateTime.of(2026, 12, 7, 5, 14, 9).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(expected, postedAtMillis("2026-12-07 05:14:09"))
    }

    @Test
    fun convertsUtcToSaoPaulo() {
        assertEquals(
            "2026-12-07 02:14",
            formatPostedAtLocal("2026-12-07 05:14", ZoneId.of("America/Sao_Paulo"), Locale.US)
        )
    }

    @Test
    fun convertsCommentTimestampToLocalZone() {
        assertEquals(
            "2026-12-28 17:43",
            formatPostedAtLocal("Posted on 28 December 2026, 20:43 by:", ZoneId.of("America/Sao_Paulo"), Locale.US)
        )
    }

    @Test
    fun parsesDateOnly() {
        val expected = LocalDateTime.of(2024, 1, 15, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(expected, postedAtMillis("2024-01-15"))
    }

    @Test
    fun rejectsUnknownText() {
        assertNull(postedAtMillis("not available"))
    }
}
