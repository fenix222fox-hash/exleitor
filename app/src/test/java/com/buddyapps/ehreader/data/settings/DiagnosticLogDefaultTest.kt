package com.buddyapps.ehreader.data.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticLogDefaultTest {
    @Test
    fun stableReleaseLeavesDiagnosticLogsOffUntilTheUserTurnsThemOn() {
        assertFalse(DiagnosticLogDefaults.enabledByDefault(debugBuild = false))
    }

    @Test
    fun debugBuildLeavesDiagnosticLogsOnUntilTheUserTurnsThemOff() {
        assertTrue(DiagnosticLogDefaults.enabledByDefault(debugBuild = true))
    }
}
