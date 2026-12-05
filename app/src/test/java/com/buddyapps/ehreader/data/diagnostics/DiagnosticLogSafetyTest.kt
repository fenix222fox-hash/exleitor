package com.buddyapps.ehreader.data.diagnostics

import com.buddyapps.ehreader.domain.model.SourceError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticLogSafetyTest {
    @Test fun logFieldsAreAllowlistedCodes() {
        (DiagnosticOperation.entries.map { it.code } + DiagnosticOutcome.entries.map { it.code } + DiagnosticDetail.entries.map { it.code })
            .forEach { assertTrue(it.matches(Regex("[a-z_]+"))) }
    }

    @Test fun sourceErrorDetailsNeverEnterLogOutcome() {
        val secretDetail = "gallery title, query, https://example.test/?cookie=secret"
        assertEquals(DiagnosticOutcome.ERROR, SourceError.Unknown(secretDetail).toDiagnosticOutcome())
        assertEquals(DiagnosticOutcome.BLOCKED, SourceError.Blocked(secretDetail).toDiagnosticOutcome())
        assertEquals(DiagnosticOutcome.RATE_LIMITED, SourceError.RateLimited(detail = secretDetail).toDiagnosticOutcome())
    }
}
