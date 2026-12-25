package app.nuvio.player

enum class BufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferAfterRebufferMs: Int,
    val targetBufferBytes: Int,
) {
    LOW_MEMORY(
        minBufferMs = 12_000,
        maxBufferMs = 24_000,
        bufferForPlaybackMs = 1_500,
        bufferAfterRebufferMs = 3_000,
        targetBufferBytes = 16 * 1024 * 1024,
    ),
    BALANCED(
        minBufferMs = 20_000,
        maxBufferMs = 45_000,
        bufferForPlaybackMs = 2_000,
        bufferAfterRebufferMs = 4_000,
        targetBufferBytes = 32 * 1024 * 1024,
    ),
    STABLE(
        minBufferMs = 35_000,
        maxBufferMs = 75_000,
        bufferForPlaybackMs = 3_000,
        bufferAfterRebufferMs = 5_000,
        targetBufferBytes = 64 * 1024 * 1024,
    ),
}
