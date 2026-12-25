package app.nuvio.data.network

import app.nuvio.core.common.SafeUrlValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class CachedResponse(
    val body: String,
    val fetchedAtMs: Long,
    val isStale: Boolean = false,
)

/**
 * Bounded, redirect-validated HTTP client with TTL cache and stale-cache fallback.
 * Never caches playable stream URLs.
 */
class SafeHttpClient(
    private val maxBytes: Int = 4 * 1024 * 1024,
    private val maxRedirects: Int = 5,
    private val connectTimeoutMs: Long = 10_000L,
    private val readTimeoutMs: Long = 15_000L,
    private val allowPrivateNetwork: () -> Boolean = { false },
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
        .build()

    private val cache = ConcurrentHashMap<String, CachedResponse>()

    suspend fun getString(
        url: String,
        ttlMs: Long = 0L,
        allowStaleOnFailure: Boolean = false,
        headers: Map<String, String> = emptyMap(),
    ): Result<CachedResponse> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (ttlMs > 0L) {
            cache[url]?.let { cached ->
                if (now - cached.fetchedAtMs <= ttlMs) {
                    return@withContext Result.success(cached.copy(isStale = false))
                }
            }
        }

        val networkResult = runCatching {
            fetchWithValidatedRedirects(url, headers)
        }

        networkResult.fold(
            onSuccess = { body ->
                val entry = CachedResponse(body = body, fetchedAtMs = now, isStale = false)
                if (ttlMs > 0L) {
                    trimCacheIfNeeded()
                    cache[url] = entry
                }
                Result.success(entry)
            },
            onFailure = { error ->
                if (allowStaleOnFailure) {
                    cache[url]?.let { stale ->
                        return@withContext Result.success(stale.copy(isStale = true))
                    }
                }
                Result.failure(error)
            },
        )
    }

    fun clearCache() {
        cache.clear()
    }

    private fun fetchWithValidatedRedirects(initialUrl: String, headers: Map<String, String>): String {
        var currentUrl = initialUrl
        var redirects = 0

        val initialCheck = SafeUrlValidator.validateRemoteUrl(
            currentUrl,
            allowHttp = true,
            allowPrivateNetwork = allowPrivateNetwork(),
        )
        if (!initialCheck.isValid) {
            throw IOException(initialCheck.reason ?: "Invalid URL")
        }
        currentUrl = initialCheck.normalizedUrl!!

        while (true) {
            val requestBuilder = Request.Builder().url(currentUrl).get()
            headers.forEach { (k, v) -> requestBuilder.header(k, v) }
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.isRedirect) {
                    if (redirects >= maxRedirects) {
                        throw IOException("Redirect limit exceeded ($maxRedirects)")
                    }
                    val location = response.header("Location")
                        ?: throw IOException("Redirect missing Location header")
                    val resolved = response.request.url.resolve(location)?.toString()
                        ?: throw IOException("Invalid redirect target")
                    val check = SafeUrlValidator.isRedirectAllowed(
                        originUrl = currentUrl,
                        targetUrl = resolved,
                        allowPrivateNetwork = allowPrivateNetwork(),
                    )
                    if (!check.isValid) {
                        throw IOException(check.reason ?: "Redirect blocked")
                    }
                    currentUrl = check.normalizedUrl!!
                    redirects++
                    continue
                }

                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }

                val body = response.body ?: throw IOException("Empty response body")
                val declaredLength = body.contentLength()
                if (declaredLength > maxBytes) {
                    throw IOException("Response exceeds max size limit ($maxBytes bytes)")
                }
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                body.byteStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > maxBytes) {
                            throw IOException("Response exceeded max size limit ($maxBytes bytes)")
                        }
                        out.write(buffer, 0, read)
                    }
                }
                return out.toString(Charsets.UTF_8.name())
            }
        }
    }

    private fun trimCacheIfNeeded(maxEntries: Int = 128) {
        if (cache.size <= maxEntries) return
        val oldestKeys = cache.entries
            .sortedBy { it.value.fetchedAtMs }
            .take(cache.size - maxEntries + 16)
            .map { it.key }
        oldestKeys.forEach { cache.remove(it) }
    }
}
