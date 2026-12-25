package app.nuvio.core.common

import java.net.URI

/**
 * Redacts query parameters, userinfo credentials, and long token-like path segments
 * before any URL or diagnostic record is persisted or exported.
 */
object LogRedactor {
    private val tokenSegmentRegex = Regex("""^[A-Za-z0-9_\-]{20,}$""")

    fun redactUrl(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            val uri = URI(raw.trim())
            val scheme = uri.scheme ?: "url"
            val host = uri.host ?: "unknown-host"
            val segments = (uri.path ?: "")
                .split('/')
                .filter { it.isNotEmpty() }
                .joinToString("/") { seg ->
                    if (tokenSegmentRegex.matches(seg)) "<redacted>" else seg
                }
            val queryNote = if (!uri.rawQuery.isNullOrEmpty()) "?<redacted>" else ""
            "$scheme://$host/$segments$queryNote"
        } catch (_: Exception) {
            "<invalid-url>"
        }
    }

    fun redactHeaders(headers: Map<String, String>): Map<String, String> =
        headers.keys.associateWith { "<redacted>" }
}
