package com.buddyapps.ehreader.data.diagnostics

object LogRedactor {
    private val patterns = listOf(
        Regex("""(?i)(cookie|set-cookie|authorization)\s*[:=]\s*[^\r\n]+"""),
        Regex("""(?i)(ipb_member_id|ipb_pass_hash|igneous|ipb_session_id)\s*[=:]\s*[^;\s\r\n]+"""),
        Regex("""(?i)(password|passwd|pass_hash)\s*[=:]\s*[^;\s\r\n]+""")
    )

    fun redact(raw: String): String {
        var value = raw
        patterns.forEach { pattern ->
            value = pattern.replace(value) { match ->
                val label = match.value.substringBefore('=').substringBefore(':').trim()
                "$label=[redacted]"
            }
        }
        return value
    }
}
