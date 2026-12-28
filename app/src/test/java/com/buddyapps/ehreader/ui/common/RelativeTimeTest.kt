package com.buddyapps.ehreader.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class RelativeTimeTest {
    @Test
    fun parsesDateTimeAsUtc() {
        val expected = LocalDateTime.of(2026, 12, 7, 5, 14).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(expected, postedAtMillis("2026-12-07 05:14"))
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
