package app.nuvio.cloudstream.runtime

import app.nuvio.core.model.HashVerificationState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PackageVerifierTest {
    @Test
    fun verifiesMatchingAndMismatchedHashes() {
        val temp = File.createTempFile("nuvio-test-", ".cs3")
        try {
            temp.writeText("sample-package-payload")
            val digest = PackageVerifier.sha256Hex(temp)
            assertEquals(HashVerificationState.VERIFIED, PackageVerifier.verifyHash(temp, "sha256-$digest"))
            assertEquals(HashVerificationState.MISMATCH, PackageVerifier.verifyHash(temp, "sha256-${"0".repeat(64)}"))
            assertEquals(HashVerificationState.MISSING_HASH, PackageVerifier.verifyHash(temp, null))
        } finally {
            temp.delete()
        }
    }
}
