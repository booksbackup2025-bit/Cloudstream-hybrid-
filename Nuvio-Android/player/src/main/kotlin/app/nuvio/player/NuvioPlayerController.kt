package app.nuvio.player

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.nuvio.core.model.PlayableSource
import app.nuvio.core.model.SubtitleTrack

/**
 * Standalone Media3 ExoPlayer controller adapted from Nuvio's Media3 engine.
 * Contains zero YouTube, Morphe, or HostUiBridge dependencies.
 */
@OptIn(UnstableApi::class)
class NuvioPlayerController(
    private val context: Context,
    private val onError: (String, Boolean) -> Unit = { _, _ -> },
    private val onProgress: (Long, Long, Boolean) -> Unit = { _, _, _ -> },
) {
    private var player: ExoPlayer? = null

    fun createOrGet(source: PlayableSource, requestedProfile: BufferProfile? = null): ExoPlayer {
        release()
        val profile = requestedProfile ?: chooseDefaultProfile(context)

        val originHost = runCatching { Uri.parse(source.url).host?.lowercase() }.getOrNull()
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(source.headers["User-Agent"] ?: "Nuvio-Player/1.0")
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(false)

        // Scope sensitive headers strictly to the stream origin host.
        val scopedHeaders = source.headers.toMutableMap().apply {
            if (!source.referer.isNullOrBlank() && !containsKey("Referer")) {
                put("Referer", source.referer!!)
            }
        }
        val resolverFactory = ResolvingDataSource.Factory(httpFactory) { dataSpec ->
            val targetHost = dataSpec.uri.host?.lowercase()
            if (originHost != null && targetHost == originHost && scopedHeaders.isNotEmpty()) {
                dataSpec.buildUpon().setHttpRequestHeaders(scopedHeaders).build()
            } else {
                dataSpec
            }
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                profile.minBufferMs,
                profile.maxBufferMs,
                profile.bufferForPlaybackMs,
                profile.bufferAfterRebufferMs,
            )
            .setTargetBufferBytes(profile.targetBufferBytes)
            .setBackBuffer(0, false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolverFactory))
            .build()
            .also { exo ->
                exo.addListener(
                    object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) {
                            val isExpiredOrDenied = error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
                            onError(
                                if (isExpiredOrDenied) "Source expired or denied — please re-resolve sources."
                                else "Playback error (${error.errorCodeName}). Try another source or external player.",
                                isExpiredOrDenied,
                            )
                        }
                    },
                )
                player = exo
            }
    }

    fun prepare(
        source: PlayableSource,
        subtitles: List<SubtitleTrack>,
        resumePositionMs: Long,
        surfaceView: SurfaceView,
    ) {
        val exo = createOrGet(source)
        exo.setVideoSurfaceView(surfaceView)
        val subConfigs = subtitles.map { track ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(track.url))
                .setLanguage(track.language)
                .setLabel(track.label ?: track.language)
                .build()
        }
        val mediaItem = MediaItem.Builder()
            .setUri(source.url)
            .setSubtitleConfigurations(subConfigs)
            .build()
        exo.setMediaItem(mediaItem, resumePositionMs.coerceAtLeast(0L))
        exo.prepare()
        exo.playWhenReady = true
    }

    fun setSpeed(speed: Float) {
        player?.playbackParameters = PlaybackParameters(speed.coerceIn(0.5f, 2.0f))
    }

    fun snapshotProgress(watchedThreshold: Float = 0.92f) {
        val exo = player ?: return
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val dur = exo.duration.coerceAtLeast(0L)
        val isWatched = dur > 0L && (pos.toFloat() / dur.toFloat()) >= watchedThreshold
        onProgress(pos, dur, isWatched)
    }

    fun openExternalPlayer(source: PlayableSource): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(source.url), "video/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            source.headers["Referer"]?.let { putExtra("referer", it) }
            source.headers["User-Agent"]?.let { putExtra("user-agent", it) }
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun release() {
        snapshotProgress()
        player?.release()
        player = null
    }

    private fun chooseDefaultProfile(context: Context): BufferProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return if (am?.isLowRamDevice == true) BufferProfile.LOW_MEMORY else BufferProfile.BALANCED
    }
}
