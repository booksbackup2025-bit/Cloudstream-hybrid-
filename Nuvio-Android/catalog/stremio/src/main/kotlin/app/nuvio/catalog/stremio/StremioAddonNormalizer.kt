package app.nuvio.catalog.stremio

import app.nuvio.core.common.SafeUrlValidator
import app.nuvio.core.common.UrlValidationResult

/**
 * Normalizes Stremio manifest URLs (including stremio:// deep links) while
 * rejecting unsafe schemes and malformed hosts.
 */
object StremioAddonNormalizer {
    fun normalizeManifestUrl(raw: String?, allowPrivateNetwork: Boolean = false): UrlValidationResult {
        if (raw.isNullOrBlank()) {
            return UrlValidationResult(false, reason = "Manifest URL is empty")
        }
        val upgraded = raw.trim().replaceFirst(Regex("^stremio://", RegexOption.IGNORE_CASE), "https://")
        val validation = SafeUrlValidator.validateRemoteUrl(
            upgraded,
            allowHttp = true,
            allowPrivateNetwork = allowPrivateNetwork,
        )
        if (!validation.isValid) return validation

        val normalized = validation.normalizedUrl!!
        val qIdx = normalized.indexOf('?')
        val pathPart = if (qIdx >= 0) normalized.substring(0, qIdx) else normalized
        val queryPart = if (qIdx >= 0) normalized.substring(qIdx) else ""

        val manifestPath = if (pathPart.endsWith("/manifest.json")) {
            pathPart
        } else {
            pathPart.trimEnd('/') + "/manifest.json"
        }
        return UrlValidationResult(true, normalizedUrl = manifestPath + queryPart)
    }

    fun baseUrlFromManifest(manifestUrl: String): String {
        val qIdx = manifestUrl.indexOf('?')
        val pathPart = if (qIdx >= 0) manifestUrl.substring(0, qIdx) else manifestUrl
        return pathPart.removeSuffix("/manifest.json").trimEnd('/')
    }
}
