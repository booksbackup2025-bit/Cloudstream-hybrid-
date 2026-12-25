package app.nuvio.cloudstream.runtime

import app.nuvio.core.model.HashVerificationState
import java.io.File
import java.security.MessageDigest

/**
 * SHA-256 package verifier and bounded staging validator for `.cs3` binaries.
 * Rejects zero-byte, oversized, or hash-mismatched files before atomic installation.
 */
object PackageVerifier {
    const val MAX_PLUGIN_BYTES: Long = 25L * 1024L * 1024L

    fun verifyHash(file: File, expectedHashRaw: String?): HashVerificationState {
        if (!file.exists() || file.length() <= 0L || file.length() > MAX_PLUGIN_BYTES) {
            return HashVerificationState.MISMATCH
        }
        val expected = normalizeSha256(expectedHashRaw) ?: return HashVerificationState.MISSING_HASH
        val actual = sha256Hex(file)
        return if (actual.equals(expected, ignoreCase = true)) {
            HashVerificationState.VERIFIED
        } else {
            HashVerificationState.MISMATCH
        }
    }

    fun normalizeSha256(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().removePrefix("sha256-").removePrefix("sha256:").lowercase()
        return cleaned.takeIf { it.matches(Regex("^[0-9a-f]{64}$")) }
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
