package app.nuvio.core.common

import java.net.InetAddress
import java.net.URI

data class UrlValidationResult(
    val isValid: Boolean,
    val normalizedUrl: String? = null,
    val reason: String? = null,
)

/**
 * Strict URL safety checks for remote addon manifests, CloudStream repositories,
 * redirect targets, and package downloads.
 */
object SafeUrlValidator {
    private val blockedSchemes = setOf("javascript", "data", "file", "content", "intent", "ftp")

    fun validateRemoteUrl(
        raw: String?,
        allowHttp: Boolean = true,
        allowPrivateNetwork: Boolean = false,
    ): UrlValidationResult {
        if (raw.isNullOrBlank()) {
            return UrlValidationResult(false, reason = "URL is empty")
        }
        val trimmed = raw.trim()
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return UrlValidationResult(false, reason = "Malformed URI syntax")
        }

        val scheme = uri.scheme?.lowercase()
            ?: return UrlValidationResult(false, reason = "Missing URL scheme")

        if (scheme in blockedSchemes) {
            return UrlValidationResult(false, reason = "Blocked URL scheme: $scheme")
        }
        if (scheme != "https" && !(allowHttp && scheme == "http")) {
            return UrlValidationResult(false, reason = "Unsupported URL scheme: $scheme")
        }

        val host = uri.host?.lowercase()
            ?: return UrlValidationResult(false, reason = "Missing host")

        if (!allowPrivateNetwork && isPrivateOrReservedHost(host)) {
            return UrlValidationResult(false, reason = "Private or loopback host blocked")
        }

        return UrlValidationResult(true, normalizedUrl = uri.normalize().toString())
    }

    fun isRedirectAllowed(
        originUrl: String,
        targetUrl: String,
        allowPrivateNetwork: Boolean = false,
    ): UrlValidationResult {
        val origin = try {
            URI(originUrl)
        } catch (_: Exception) {
            return UrlValidationResult(false, reason = "Invalid origin URL")
        }
        val check = validateRemoteUrl(targetUrl, allowHttp = true, allowPrivateNetwork = allowPrivateNetwork)
        if (!check.isValid) return check
        val target = URI(check.normalizedUrl!!)

        if (origin.scheme.equals("https", ignoreCase = true) &&
            target.scheme.equals("http", ignoreCase = true)
        ) {
            return UrlValidationResult(false, reason = "HTTPS-to-HTTP redirect downgrade blocked")
        }
        return check
    }

    private fun isPrivateOrReservedHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host == "::1" || host == "0.0.0.0") {
            return true
        }
        // Check literal IPv4 ranges without performing blocking DNS lookups in pure validator.
        val ipv4Match = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(host)
        if (ipv4Match != null) {
            val octets = ipv4Match.groupValues.drop(1).map { it.toIntOrNull() ?: 999 }
            if (octets.any { it > 255 }) return true
            val (a, b) = octets[0] to octets[1]
            return a == 10 ||
                a == 127 ||
                a == 0 ||
                (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                (a == 100 && b in 64..127)
        }
        return try {
            if (host.contains(':')) {
                val addr = InetAddress.getByName(host)
                addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
