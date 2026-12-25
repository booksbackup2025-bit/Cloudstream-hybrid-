package app.nuvio.diagnostics

import app.nuvio.core.common.LogRedactor
import app.nuvio.core.model.ProviderErrorCategory
import java.util.ArrayDeque

data class DiagnosticsRecord(
    val timestampMs: Long,
    val scope: String,
    val category: String,
    val durationMs: Long?,
    val detail: String,
)

/**
 * Bounded, redacted diagnostics collector. Never records full URLs with query
 * secrets, cookies, authorization headers, or response bodies.
 */
class DiagnosticsCollector(
    private val maxRecords: Int = 200,
) {
    private val records = ArrayDeque<DiagnosticsRecord>(maxRecords)

    @Synchronized
    fun record(
        scope: String,
        category: String,
        durationMs: Long? = null,
        urlForRedaction: String? = null,
        errorCategory: ProviderErrorCategory? = null,
    ) {
        if (records.size >= maxRecords) {
            records.removeFirst()
        }
        val safeDetail = buildString {
            if (errorCategory != null) append("error=${errorCategory.name}")
            if (!urlForRedaction.isNullOrBlank()) {
                if (isNotEmpty()) append(" ")
                append(LogRedactor.redactUrl(urlForRedaction))
            }
        }
        records.addLast(
            DiagnosticsRecord(
                timestampMs = System.currentTimeMillis(),
                scope = scope,
                category = category,
                durationMs = durationMs,
                detail = safeDetail,
            ),
        )
    }

    @Synchronized
    fun snapshot(): List<DiagnosticsRecord> = records.toList().reversed()

    @Synchronized
    fun clear() {
        records.clear()
    }
}
