package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.data.model.FileEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.random.Random

@Immutable
data class MusicPlayerState(
    val isVisible: Boolean = false,
    val queue: List<FileEntry> = emptyList(),
    val currentIndex: Int = -1,
    val currentTrack: FileEntry? = null,
    val displayTitle: String = "",
    val displayArtist: String = "",
    val albumArtBytes: ByteArray? = null,
    val ambientColorArgb: Int = DEFAULT_AMBIENT_ARGB,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffle: Boolean = false,
    val isRepeatOne: Boolean = false,
    val errorMessage: String? = null
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MusicPlayerState) return false
        return isVisible == other.isVisible &&
            queue == other.queue &&
            currentIndex == other.currentIndex &&
            currentTrack == other.currentTrack &&
            displayTitle == other.displayTitle &&
            displayArtist == other.displayArtist &&
            (albumArtBytes contentEquals other.albumArtBytes) &&
            ambientColorArgb == other.ambientColorArgb &&
            isPlaying == other.isPlaying &&
            positionMs == other.positionMs &&
            durationMs == other.durationMs &&
            isShuffle == other.isShuffle &&
            isRepeatOne == other.isRepeatOne &&
            errorMessage == other.errorMessage
    }

    override fun hashCode(): Int {
        var result = isVisible.hashCode()
        result = 31 * result + queue.hashCode()
        result = 31 * result + currentIndex
        result = 31 * result + (currentTrack?.hashCode() ?: 0)
        result = 31 * result + displayTitle.hashCode()
        result = 31 * result + displayArtist.hashCode()
        result = 31 * result + (albumArtBytes?.contentHashCode() ?: 0)
        result = 31 * result + ambientColorArgb
        result = 31 * result + isPlaying.hashCode()
        result = 31 * result + positionMs.hashCode()
        result = 31 * result + durationMs.hashCode()
        result = 31 * result + isShuffle.hashCode()
        result = 31 * result + isRepeatOne.hashCode()
        result = 31 * result + (errorMessage?.hashCode() ?: 0)
        return result
    }

    companion object {
        const val DEFAULT_AMBIENT_ARGB: Int = 0xFF7A3E26.toInt()
    }
}

private data class TrackMetadata(
    val title: String,
    val artist: String,
    val artBytes: ByteArray?,
    val ambientArgb: Int,
    val durationMs: Long
)

/**
 * Lightweight built-in music playback engine using Android MediaPlayer + MediaMetadataRetriever.
 * Zero extra dependencies and minimal RAM/CPU overhead for low-end devices.
 */
class KgMusicPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(MusicPlayerState())
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var metadataJob: Job? = null

    fun playTrack(entry: FileEntry, queue: List<FileEntry> = listOf(entry)) {
        val audioQueue = queue.filter { it.isAudio }.ifEmpty { listOf(entry) }
        val index = audioQueue.indexOfFirst { it.id == entry.id || it.path == entry.path }
            .takeIf { it >= 0 } ?: 0
        startAtIndex(audioQueue, index)
    }

    private fun startAtIndex(queue: List<FileEntry>, index: Int) {
        if (queue.isEmpty()) return
        val safeIndex = index.coerceIn(0, queue.lastIndex)
        val track = queue[safeIndex]

        val fallbackTitle = track.name.substringBeforeLast('.').ifBlank { track.name }
        val fallbackArtist = runCatching {
            if (track.path.startsWith("content://")) {
                "Musik Lokal"
            } else {
                File(track.path).parentFile?.name?.takeIf { it.isNotBlank() && it != "0" } ?: "Musik Lokal"
            }
        }.getOrDefault("Musik Lokal")

        releasePlayerOnly()
        metadataJob?.cancel()

        _state.value = _state.value.copy(
            isVisible = true,
            queue = queue,
            currentIndex = safeIndex,
            currentTrack = track,
            displayTitle = fallbackTitle,
            displayArtist = fallbackArtist,
            albumArtBytes = null,
            ambientColorArgb = MusicPlayerState.DEFAULT_AMBIENT_ARGB,
            isPlaying = false,
            positionMs = 0L,
            durationMs = 0L,
            errorMessage = null
        )
        MusicPlaybackService.sync(appContext)

        val uri = toPlayableUri(track.path)
        val player = MediaPlayer()
        mediaPlayer = player

        runCatching {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            player.setDataSource(appContext, uri)
            player.setOnPreparedListener { mp ->
                if (mediaPlayer !== mp) return@setOnPreparedListener
                mp.start()
                _state.value = _state.value.copy(
                    isPlaying = true,
                    durationMs = mp.duration.toLong().coerceAtLeast(_state.value.durationMs),
                    positionMs = 0L,
                    errorMessage = null
                )
                startProgressPolling()
            }
            player.setOnCompletionListener { mp ->
                if (mediaPlayer !== mp) return@setOnCompletionListener
                handleTrackCompleted()
            }
            player.setOnErrorListener { mp, _, _ ->
                if (mediaPlayer !== mp) return@setOnErrorListener true
                stopProgressPolling()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    errorMessage = "Tidak dapat memutar file musik ini"
                )
                true
            }
            player.prepareAsync()
        }.onFailure {
            stopProgressPolling()
            _state.value = _state.value.copy(
                isPlaying = false,
                errorMessage = "File musik tidak didukung atau tidak ditemukan"
            )
            releasePlayerOnly()
        }

        // Load ID3 metadata & embedded album art off the main thread
        metadataJob = scope.launch {
            val meta = withContext(Dispatchers.IO) {
                extractMetadata(uri, fallbackTitle, fallbackArtist)
            }
            if (_state.value.currentTrack?.id == track.id) {
                _state.value = _state.value.copy(
                    displayTitle = meta.title,
                    displayArtist = meta.artist,
                    albumArtBytes = meta.artBytes,
                    ambientColorArgb = meta.ambientArgb,
                    durationMs = if (_state.value.durationMs > 0L) _state.value.durationMs else meta.durationMs
                )
            }
        }
    }

    fun togglePlayPause() {
        val mp = mediaPlayer
        val cur = _state.value
        if (mp == null) {
            cur.currentTrack?.let { startAtIndex(cur.queue, cur.currentIndex) }
            return
        }
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                stopProgressPolling()
                _state.value = cur.copy(isPlaying = false, positionMs = mp.currentPosition.toLong().coerceAtLeast(0L))
            } else {
                mp.start()
                _state.value = cur.copy(isPlaying = true, errorMessage = null)
                MusicPlaybackService.sync(appContext)
                startProgressPolling()
            }
        }
    }

    fun pause() {
        val mp = mediaPlayer
        val cur = _state.value
        stopProgressPolling()
        val pos = runCatching {
            if (mp != null && mp.isPlaying) {
                mp.pause()
                mp.currentPosition.toLong().coerceAtLeast(0L)
            } else {
                mp?.currentPosition?.toLong()?.coerceAtLeast(0L) ?: cur.positionMs
            }
        }.getOrDefault(cur.positionMs)
        _state.value = cur.copy(isPlaying = false, positionMs = pos)
    }

    fun playNext() {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        val nextIndex = if (cur.isShuffle && cur.queue.size > 1) {
            var pick = cur.currentIndex
            var attempts = 0
            while (pick == cur.currentIndex && attempts < 6) {
                pick = Random.nextInt(cur.queue.size)
                attempts++
            }
            pick
        } else {
            (cur.currentIndex + 1) % cur.queue.size
        }
        startAtIndex(cur.queue, nextIndex)
    }

    fun playPrevious() {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        if (cur.positionMs > 3000L) {
            seekTo(0L)
            return
        }
        val prevIndex = if (cur.currentIndex - 1 < 0) cur.queue.lastIndex else cur.currentIndex - 1
        startAtIndex(cur.queue, prevIndex)
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val duration = _state.value.durationMs
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        runCatching {
            mp.seekTo(clamped.toInt())
            _state.value = _state.value.copy(positionMs = clamped)
        }
    }

    fun toggleShuffle() {
        _state.value = _state.value.copy(isShuffle = !_state.value.isShuffle)
    }

    fun toggleRepeatOne() {
        _state.value = _state.value.copy(isRepeatOne = !_state.value.isRepeatOne)
    }

    fun stopAndDismiss() {
        metadataJob?.cancel()
        stopProgressPolling()
        releasePlayerOnly()
        _state.value = MusicPlayerState()
        MusicPlaybackService.stop(appContext)
    }

    fun release() {
        metadataJob?.cancel()
        stopProgressPolling()
        releasePlayerOnly()
        MusicPlaybackService.stop(appContext)
        scope.cancel()
    }

    private fun handleTrackCompleted() {
        val cur = _state.value
        if (cur.isRepeatOne && cur.currentTrack != null) {
            seekTo(0L)
            runCatching {
                mediaPlayer?.start()
                _state.value = _state.value.copy(isPlaying = true)
                startProgressPolling()
            }
        } else if (cur.queue.size > 1) {
            playNext()
        } else {
            stopProgressPolling()
            _state.value = cur.copy(isPlaying = false, positionMs = cur.durationMs)
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null) {
                    val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                    if (!playing) break
                    val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(_state.value.positionMs)
                    val dur = runCatching { mp.duration.toLong() }.getOrDefault(_state.value.durationMs)
                    _state.value = _state.value.copy(
                        positionMs = pos.coerceAtLeast(0L),
                        durationMs = if (dur > 0L) dur else _state.value.durationMs
                    )
                } else {
                    break
                }
                delay(350L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releasePlayerOnly() {
        val old = mediaPlayer
        mediaPlayer = null
        if (old != null) {
            runCatching { old.setOnPreparedListener(null) }
            runCatching { old.setOnCompletionListener(null) }
            runCatching { old.setOnErrorListener(null) }
            runCatching { if (old.isPlaying) old.stop() }
            runCatching { old.release() }
        }
    }

    private fun toPlayableUri(path: String): Uri {
        return if (path.startsWith("content://") || path.startsWith("file://")) {
            Uri.parse(path)
        } else {
            Uri.fromFile(File(path))
        }
    }

    private fun extractMetadata(
        uri: Uri,
        fallbackTitle: String,
        fallbackArtist: String
    ): TrackMetadata {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: fallbackTitle
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: fallbackArtist
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            val rawArt = runCatching { retriever.embeddedPicture }.getOrNull()
            val (compactArt, ambientArgb) = compactArtAndAmbient(rawArt)
            TrackMetadata(
                title = title,
                artist = artist,
                artBytes = compactArt,
                ambientArgb = ambientArgb,
                durationMs = durationMs
            )
        } catch (_: Throwable) {
            TrackMetadata(
                title = fallbackTitle,
                artist = fallbackArtist,
                artBytes = null,
                ambientArgb = MusicPlayerState.DEFAULT_AMBIENT_ARGB,
                durationMs = 0L
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun compactArtAndAmbient(rawBytes: ByteArray?): Pair<ByteArray?, Int> {
        if (rawBytes == null || rawBytes.isEmpty()) {
            return null to MusicPlayerState.DEFAULT_AMBIENT_ARGB
        }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > 320) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                ?: return@runCatching null to MusicPlayerState.DEFAULT_AMBIENT_ARGB
            val ambient = computeAmbientColor(decoded)
            val stream = ByteArrayOutputStream()
            decoded.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            val bytes = stream.toByteArray()
            decoded.recycle()
            bytes to ambient
        }.getOrDefault(null to MusicPlayerState.DEFAULT_AMBIENT_ARGB)
    }

    private fun computeAmbientColor(bitmap: Bitmap): Int {
        val scaled = Bitmap.createScaledBitmap(bitmap, 6, 6, true)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0
        for (x in 0 until scaled.width) {
            for (y in 0 until scaled.height) {
                val px = scaled.getPixel(x, y)
                rSum += AndroidColor.red(px)
                gSum += AndroidColor.green(px)
                bSum += AndroidColor.blue(px)
                count++
            }
        }
        if (scaled !== bitmap) scaled.recycle()
        if (count == 0) return MusicPlayerState.DEFAULT_AMBIENT_ARGB
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt(), hsv)
        // Ensure a rich moody glow on the left edge of the dark glass pill (never washed out white)
        hsv[1] = hsv[1].coerceIn(0.45f, 0.85f)
        hsv[2] = hsv[2].coerceIn(0.32f, 0.62f)
        return AndroidColor.HSVToColor(hsv)
    }
}
