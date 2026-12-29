package com.example.data.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.KgManagerApp
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Lightweight native MediaSession + Notification.MediaStyle foreground service.
 * Displays the system media control card in Android Quick Settings, Notification Shade,
 * Lock Screen, and Dynamic Island / status bar pill with zero heavy external dependencies.
 */
class MusicPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var observeStarted = false
    private var isInForeground = false

    private var cachedArtTrackKey: String? = null
    private var cachedArtBytesIdentity: Int = 0
    private var cachedArtBitmap: Bitmap? = null
    private var fallbackArtwork: Bitmap? = null

    private var lastMetadataKey: String? = null
    private var lastNotifSignature: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        setupMediaSession()
        startObservingPlayer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as? KgManagerApp)?.container
        val musicPlayer = container?.musicPlayer
        val prefsRepo = container?.preferencesRepository

        when (intent?.action) {
            ACTION_PLAY_PAUSE -> musicPlayer?.togglePlayPause()
            ACTION_PREV -> musicPlayer?.playPrevious()
            ACTION_NEXT -> musicPlayer?.playNext()
            ACTION_FAVORITE -> {
                val trackId = musicPlayer?.state?.value?.currentTrack?.id
                if (!trackId.isNullOrBlank() && prefsRepo != null) {
                    serviceScope.launch { prefsRepo.toggleFavoriteTrack(trackId) }
                }
            }
            ACTION_STOP -> {
                musicPlayer?.stopAndDismiss()
                shutdownService()
                return START_NOT_STICKY
            }
            else -> {
                // ACTION_SYNC: ensure immediate notification post for Android 8+ startForegroundService contract
                val curState = musicPlayer?.state?.value
                if (curState != null && curState.isVisible && curState.currentTrack != null) {
                    pushUpdate(curState, isFavorite = false, forcePost = true)
                } else {
                    // Safety net: satisfy startForeground briefly before stopping if track already cleared
                    val placeholder = buildPlaceholderNotification()
                    enterForeground(placeholder)
                    shutdownService()
                    return START_NOT_STICKY
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = (application as? KgManagerApp)?.container?.musicPlayer
        if (player?.state?.value?.isPlaying == true) {
            player.pause()
        }
        // Sync PAUSED state to MediaSession before stopping foreground so no muted ghost player ticks
        mediaSession?.let { session ->
            val pos = player?.state?.value?.positionMs ?: 0L
            runCatching {
                session.setPlaybackState(
                    PlaybackState.Builder()
                        .setState(PlaybackState.STATE_PAUSED, pos, 0f)
                        .build()
                )
            }
        }
        shutdownService()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.let {
            runCatching { it.isActive = false }
            runCatching { it.release() }
        }
        mediaSession = null
        recycleCachedArt()
        fallbackArtwork?.let { if (!it.isRecycled) it.recycle() }
        fallbackArtwork = null
        super.onDestroy()
    }

    private fun setupMediaSession() {
        val container = (application as? KgManagerApp)?.container
        val musicPlayer = container?.musicPlayer
        val prefsRepo = container?.preferencesRepository

        val session = MediaSession(this, SESSION_TAG).apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (musicPlayer?.state?.value?.isPlaying == false) {
                        musicPlayer.togglePlayPause()
                    }
                }

                override fun onPause() {
                    if (musicPlayer?.state?.value?.isPlaying == true) {
                        musicPlayer.togglePlayPause()
                    }
                }

                override fun onSkipToNext() {
                    musicPlayer?.playNext()
                }

                override fun onSkipToPrevious() {
                    musicPlayer?.playPrevious()
                }

                override fun onSeekTo(pos: Long) {
                    musicPlayer?.seekTo(pos)
                }

                override fun onStop() {
                    musicPlayer?.stopAndDismiss()
                    shutdownService()
                }

                override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                    if (action == ACTION_FAVORITE) {
                        val trackId = musicPlayer?.state?.value?.currentTrack?.id
                        if (!trackId.isNullOrBlank() && prefsRepo != null) {
                            serviceScope.launch { prefsRepo.toggleFavoriteTrack(trackId) }
                        }
                    }
                }
            })
            val openIntent = Intent(this@MusicPlaybackService, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_MUSIC_PLAYER, true)
            }
            val openPending = PendingIntent.getActivity(
                this@MusicPlaybackService,
                REQ_OPEN_APP,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            setSessionActivity(openPending)
            isActive = true
        }
        mediaSession = session
    }

    private fun startObservingPlayer() {
        if (observeStarted) return
        val container = (application as? KgManagerApp)?.container ?: return
        observeStarted = true

        serviceScope.launch {
            // Only re-push notification when meaningful media properties change (NOT every 350ms tick!)
            // Android System UI smoothly animates the squiggly seekbar from position + speed + timestamp.
            combine(
                container.musicPlayer.state.distinctUntilChanged { old, new ->
                    old.isVisible == new.isVisible &&
                        old.currentTrack?.id == new.currentTrack?.id &&
                        old.displayTitle == new.displayTitle &&
                        old.displayArtist == new.displayArtist &&
                        old.isPlaying == new.isPlaying &&
                        old.durationMs == new.durationMs &&
                        old.ambientColorArgb == new.ambientColorArgb &&
                        old.albumArtBytes === new.albumArtBytes &&
                        kotlin.math.abs(old.positionMs - new.positionMs) < 1800L
                },
                container.preferencesRepository.preferencesFlow
            ) { state, prefs ->
                val isFav = state.currentTrack?.id?.let { it in prefs.favoriteTrackIds } == true
                state to isFav
            }.collect { (state, isFavorite) ->
                if (!state.isVisible || state.currentTrack == null) {
                    shutdownService()
                } else {
                    pushUpdate(state, isFavorite, forcePost = false)
                }
            }
        }
    }

    private fun pushUpdate(state: MusicPlayerState, isFavorite: Boolean, forcePost: Boolean) {
        val session = mediaSession ?: return
        val track = state.currentTrack ?: return

        val artwork = resolveArtworkBitmap(track.id, state.albumArtBytes, state.ambientColorArgb)

        // Update MediaMetadata only when track info/art/duration changes
        val metaKey = "${track.id}|${state.displayTitle}|${state.displayArtist}|${state.durationMs}|${state.albumArtBytes?.size ?: 0}|${state.ambientColorArgb}"
        if (forcePost || metaKey != lastMetadataKey) {
            lastMetadataKey = metaKey
            val metadata = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, state.displayTitle.ifBlank { track.name })
                .putString(MediaMetadata.METADATA_KEY_ARTIST, state.displayArtist.ifBlank { "KG Manager" })
                .putString(MediaMetadata.METADATA_KEY_ALBUM, "KG Manager")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, state.durationMs.coerceAtLeast(0L))
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
                .putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artwork)
                .build()
            session.setMetadata(metadata)
        }

        // Always keep PlaybackState accurate so System UI squiggly seekbar stays in sync
        val playbackStateValue = if (state.isPlaying) {
            PlaybackState.STATE_PLAYING
        } else {
            PlaybackState.STATE_PAUSED
        }
        val playbackSpeed = if (state.isPlaying) 1.0f else 0.0f
        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_STOP

        val favIconRes = if (isFavorite) R.drawable.ic_notif_heart_filled else R.drawable.ic_notif_heart_outline
        val favLabel = if (isFavorite) "Hapus Favorit" else "Favorit"

        val favCustomAction = PlaybackState.CustomAction.Builder(
            ACTION_FAVORITE,
            favLabel,
            favIconRes
        ).build()

        val pbState = PlaybackState.Builder()
            .setActions(actions)
            .addCustomAction(favCustomAction)
            .setState(playbackStateValue, state.positionMs.coerceAtLeast(0L), playbackSpeed)
            .build()
        session.setPlaybackState(pbState)
        if (!session.isActive) session.isActive = true

        // Rebuild & post MediaStyle notification when visible fields change
        val notifSig = "${track.id}|${state.displayTitle}|${state.displayArtist}|${state.isPlaying}|$isFavorite|${state.albumArtBytes?.size ?: 0}|${state.ambientColorArgb}"
        if (forcePost || notifSig != lastNotifSignature) {
            lastNotifSignature = notifSig
            val notification = buildMediaNotification(state, isFavorite, artwork, session.sessionToken)
            if (state.isPlaying || !isInForeground) {
                enterForeground(notification)
            } else {
                // While paused keep the media card visible & swipe-dismissible cleanly
                val manager = getSystemService(NotificationManager::class.java)
                runCatching { manager?.notify(NOTIFICATION_ID, notification) }
                if (isInForeground) {
                    runCatching { stopForeground(STOP_FOREGROUND_DETACH) }
                    isInForeground = false
                }
            }
        }
    }

    private fun buildMediaNotification(
        state: MusicPlayerState,
        isFavorite: Boolean,
        artwork: Bitmap,
        token: MediaSession.Token
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_MUSIC_PLAYER, true)
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val deleteIntent = servicePendingIntent(ACTION_STOP, REQ_STOP)
        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_prev),
            "Sebelumnya",
            servicePendingIntent(ACTION_PREV, REQ_PREV)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (state.isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
            ),
            if (state.isPlaying) "Jeda" else "Putar",
            servicePendingIntent(ACTION_PLAY_PAUSE, REQ_PLAY_PAUSE)
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_next),
            "Berikutnya",
            servicePendingIntent(ACTION_NEXT, REQ_NEXT)
        ).build()

        val favAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (isFavorite) R.drawable.ic_notif_heart_filled else R.drawable.ic_notif_heart_outline
            ),
            if (isFavorite) "Hapus Favorit" else "Favorit",
            servicePendingIntent(ACTION_FAVORITE, REQ_FAV)
        ).build()

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(token)
            .setShowActionsInCompactView(0, 1, 2)

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music_note_notif)
            .setLargeIcon(artwork)
            .setContentTitle(state.displayTitle.ifBlank { state.currentTrack?.name.orEmpty() })
            .setContentText(state.displayArtist.ifBlank { "KG Manager" })
            .setSubText("KG Manager")
            .setColor(state.ambientColorArgb)
            .setColorized(true)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setContentIntent(openPending)
            .setDeleteIntent(deleteIntent)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(favAction)
            .setStyle(mediaStyle)
            .build()
    }

    private fun buildPlaceholderNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music_note_notif)
            .setContentTitle("KG Manager")
            .setContentText("Memuat musik...")
            .setOngoing(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .build()
    }

    private fun enterForeground(notification: Notification) {
        val posted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isInForeground = true
        }
        if (posted.isFailure) {
            // Fallback on Android 14+ if background foreground start is restricted
            runCatching {
                getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun shutdownService() {
        isInForeground = false
        lastMetadataKey = null
        lastNotifSignature = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
        runCatching { mediaSession?.isActive = false }
        stopSelf()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MusicPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun resolveArtworkBitmap(
        trackId: String,
        artBytes: ByteArray?,
        ambientArgb: Int
    ): Bitmap {
        val bytesKey = System.identityHashCode(artBytes)
        val existing = cachedArtBitmap
        if (cachedArtTrackKey == trackId && cachedArtBytesIdentity == bytesKey && existing != null && !existing.isRecycled) {
            return existing
        }

        if (artBytes != null && artBytes.isNotEmpty()) {
            val decoded = runCatching {
                BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size)
            }.getOrNull()
            if (decoded != null) {
                recycleCachedArt()
                cachedArtTrackKey = trackId
                cachedArtBytesIdentity = bytesKey
                cachedArtBitmap = decoded
                return decoded
            }
        }

        // Crisp KG-themed gradient artwork fallback so the Control Center card always looks rich
        val fallback = createFallbackArtwork(ambientArgb)
        recycleCachedArt()
        cachedArtTrackKey = trackId
        cachedArtBytesIdentity = bytesKey
        cachedArtBitmap = fallback
        return fallback
    }

    private fun createFallbackArtwork(ambientArgb: Int): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(0xFF0A2A6A.toInt(), ambientArgb, 0xFF071738.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // Subtle glowing circle halo
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x3360C5FF
        }
        canvas.drawCircle(size * 0.5f, size * 0.48f, size * 0.30f, haloPaint)

        // Clean centered music note glyph
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt()
            style = Paint.Style.FILL
        }
        val path = Path().apply {
            // Stem + flag + note head scaled nicely inside 256x256
            addCircle(size * 0.44f, size * 0.62f, size * 0.085f, Path.Direction.CW)
            addRect(size * 0.495f, size * 0.28f, size * 0.535f, size * 0.62f, Path.Direction.CW)
            addRect(size * 0.495f, size * 0.28f, size * 0.66f, size * 0.35f, Path.Direction.CW)
        }
        canvas.drawPath(path, notePaint)
        return bmp
    }

    private fun recycleCachedArt() {
        val old = cachedArtBitmap
        cachedArtBitmap = null
        if (old != null && old !== fallbackArtwork && !old.isRecycled) {
            old.recycle()
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Pemutar Musik",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Menampilkan kontrol musik KG Manager di bilah notifikasi dan pusat kontrol."
                    setShowBadge(false)
                    enableVibration(false)
                    setSound(null, null)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "kg_music_playback"
        const val NOTIFICATION_ID = 1502
        const val EXTRA_OPEN_MUSIC_PLAYER = "com.example.extra.OPEN_MUSIC_PLAYER"

        private const val SESSION_TAG = "KgManagerMusicSession"
        private const val ACTION_SYNC = "com.example.music.ACTION_SYNC"
        private const val ACTION_PLAY_PAUSE = "com.example.music.ACTION_PLAY_PAUSE"
        private const val ACTION_PREV = "com.example.music.ACTION_PREV"
        private const val ACTION_NEXT = "com.example.music.ACTION_NEXT"
        private const val ACTION_FAVORITE = "com.example.music.ACTION_FAVORITE"
        private const val ACTION_STOP = "com.example.music.ACTION_STOP"

        private const val REQ_OPEN_APP = 201
        private const val REQ_PREV = 202
        private const val REQ_PLAY_PAUSE = 203
        private const val REQ_NEXT = 204
        private const val REQ_FAV = 205
        private const val REQ_STOP = 206

        fun sync(context: Context) {
            val intent = Intent(context, MusicPlaybackService::class.java).apply {
                action = ACTION_SYNC
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, MusicPlaybackService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}
