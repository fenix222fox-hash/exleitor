package com.buddyapps.ehreader.data.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogRedactorTest {
    @Test
    fun redactsCookiesAndPasswords() {
        val raw = "Cookie: ipb_member_id=123; ipb_pass_hash=secret; igneous=abc\nAuthorization: Bearer tok\npassword=hunter2"
        val redacted = LogRedactor.redact(raw)
        assertFalse(redacted.contains("secret"))
        assertFalse(redacted.contains("hunter2"))
        assertFalse(redacted.contains("Bearer tok"))
        assertFalse(redacted.contains("igneous=abc"))
        assertTrue(redacted.contains("[redacted]"))
    }
}
