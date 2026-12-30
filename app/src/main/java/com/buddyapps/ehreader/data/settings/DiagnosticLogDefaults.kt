package com.buddyapps.ehreader.data.settings

object DiagnosticLogDefaults {
    fun enabledByDefault(debugBuild: Boolean): Boolean = debugBuild
}
