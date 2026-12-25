package app.nuvio.core.common

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Bounded concurrent mapper reusing the semaphore scheduling discipline
 * defined for mobile-safe catalogue loading and CloudStream provider fan-out.
 */
suspend fun <T, R> List<T>.boundedConcurrentMap(
    maxConcurrent: Int,
    transform: suspend (T) -> R,
): List<R> = coroutineScope {
    val semaphore = Semaphore(maxConcurrent.coerceAtLeast(1))
    map { item ->
        async {
            semaphore.withPermit {
                transform(item)
            }
        }
    }.awaitAll()
}
