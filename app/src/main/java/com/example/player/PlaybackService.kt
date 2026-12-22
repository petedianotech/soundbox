package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.ui.screens.lockscreen.LockscreenPlayerActivity
import com.example.util.AlbumArtHelper
import com.example.util.SettingsManager
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.ListeningExecutorService
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Custom Media3 BitmapLoader ensuring crisp, reliable album art in the system notification,
 * lockscreen media card, Bluetooth displays, and Android Auto — including both embedded cover
 * images and Soundbox's vector fallback artwork drawables.
 */
@OptIn(UnstableApi::class)
private class SoundboxBitmapLoader(
    private val context: Context
) : BitmapLoader {
    private val executor: ListeningExecutorService =
        MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        return executor.submit(Callable {
            AlbumArtHelper.decodeSampledBytes(data, maxDimension = 512)
                ?: AlbumArtHelper.getArtworkBitmap(context, null, maxDimension = 512)
                ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        })
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        return executor.submit(Callable {
            AlbumArtHelper.getArtworkBitmapFromUri(context, uri, maxDimension = 512)
                ?: AlbumArtHelper.getArtworkBitmap(
                    context,
                    PlaybackManager.getInstance(context).currentSong.value,
                    maxDimension = 512
                )
                ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        })
    }

    fun shutdown() {
        try {
            executor.shutdownNow()
        } catch (_: Exception) {
        }
    }
}

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var bitmapLoader: SoundboxBitmapLoader? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var isScreenOffReceiverRegistered = false

    companion object {
        const val CHANNEL_ID = "music_playback_channel"
        const val ACTION_TOGGLE_FAVORITE = "ACTION_TOGGLE_FAVORITE"
        const val ACTION_FORWARD_10 = "ACTION_FORWARD_10"
        const val ACTION_REWIND_10 = "ACTION_REWIND_10"
        const val ACTION_OPEN_LOCKSCREEN = "ACTION_OPEN_LOCKSCREEN"
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                val pbManager = PlaybackManager.getInstance(this@PlaybackService)
                val isPlaying = pbManager.isPlaying.value
                val song = pbManager.currentSong.value
                val lockscreenEnabled = SettingsManager.getInstance(this@PlaybackService).lockscreenPlayerEnabled.value
                if (isPlaying && song != null && lockscreenEnabled) {
                    try {
                        val lockIntent = Intent(this@PlaybackService, LockscreenPlayerActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(lockIntent)
                    } catch (e: Exception) {
                        Log.e("PlaybackService", "Failed to start lockscreen activity", e)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        val pbManager = PlaybackManager.getInstance(this)
        val initialPlayer = pbManager.player
        val loader = SoundboxBitmapLoader(applicationContext)
        bitmapLoader = loader

        pbManager.onActivePlayerChanged = { activeP ->
            mediaSession?.setPlayer(activeP)
        }

        // Register screen off receiver for lockscreen player
        try {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            androidx.core.content.ContextCompat.registerReceiver(
                this,
                screenOffReceiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isScreenOffReceiverRegistered = true
        } catch (e: Exception) {
            Log.w("PlaybackService", "Failed to register screenOffReceiver", e)
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val customCommandToggleFavorite = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
        val customCommandRewind10 = SessionCommand(ACTION_REWIND_10, Bundle.EMPTY)
        val customCommandForward10 = SessionCommand(ACTION_FORWARD_10, Bundle.EMPTY)
        val customCommandOpenLockscreen = SessionCommand(ACTION_OPEN_LOCKSCREEN, Bundle.EMPTY)

        val initialIsLiked = pbManager.currentSong.value?.isFavorite == true

        mediaSession = MediaSession.Builder(this, initialPlayer)
            .setSessionActivity(pendingIntent)
            .setBitmapLoader(loader)
            .setCustomLayout(buildCustomButtons(initialIsLiked))
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(customCommandToggleFavorite)
                        .add(customCommandRewind10)
                        .add(customCommandForward10)
                        .add(customCommandOpenLockscreen)
                        .build()
                    return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(sessionCommands)
                        .build()
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle
                ): ListenableFuture<SessionResult> {
                    val currentPlayer = pbManager.player
                    when (customCommand.customAction) {
                        ACTION_TOGGLE_FAVORITE -> {
                            pbManager.currentSong.value?.let { pbManager.toggleFavorite(it) }
                        }
                        ACTION_FORWARD_10 -> {
                            val cur = currentPlayer.currentPosition
                            val dur = currentPlayer.duration.coerceAtLeast(0L)
                            val target = if (dur > 0) (cur + 10000).coerceAtMost(dur) else cur + 10000
                            currentPlayer.seekTo(target)
                        }
                        ACTION_REWIND_10 -> {
                            val target = (currentPlayer.currentPosition - 10000).coerceAtLeast(0L)
                            currentPlayer.seekTo(target)
                        }
                        ACTION_OPEN_LOCKSCREEN -> {
                            val lockIntent = Intent(this@PlaybackService, LockscreenPlayerActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                            startActivity(lockIntent)
                        }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            })
            .build()

        // Keep Like button & notification metadata fresh when song changes
        serviceScope.launch {
            pbManager.currentSong.collectLatest { song ->
                updateNotificationLayout(song?.isFavorite == true)
                song?.let { current ->
                    val artBitmap = kotlinx.coroutines.withContext(Dispatchers.IO) {
                        AlbumArtHelper.getArtworkBitmap(this@PlaybackService, current, maxDimension = 512)
                    }
                    if (artBitmap != null && pbManager.currentSong.value?.id == current.id) {
                        val safeArtist = current.artist.takeIf {
                            it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                        } ?: "Unknown Artist"
                        val safeAlbum = current.album.takeIf {
                            it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                        } ?: "Soundbox"
                        val metadata = MediaMetadata.Builder()
                            .setTitle(current.title)
                            .setDisplayTitle(current.title)
                            .setArtist(safeArtist)
                            .setAlbumTitle(safeAlbum)
                            .setArtworkUri(AlbumArtHelper.getArtworkUri(this@PlaybackService, current))
                            .build()
                        pbManager.player.playlistMetadata = metadata
                    }
                }
            }
        }

        // Live lockscreen & notification lyrics synchronization
        serviceScope.launch {
            var currentSongLyrics: List<LyricLine> = emptyList()
            var lastLyricText: String? = null

            launch {
                pbManager.currentSong.collectLatest { song ->
                    if (song != null) {
                        val raw = LyricsManager.loadLyrics(this@PlaybackService, song)
                        currentSongLyrics = if (!raw.isNullOrBlank()) {
                            LyricsManager.parseLyrics(raw, pbManager.duration.value)
                        } else {
                            emptyList()
                        }
                        lastLyricText = null
                    } else {
                        currentSongLyrics = emptyList()
                        lastLyricText = null
                    }
                }
            }

            launch {
                pbManager.currentPosition.collectLatest { pos ->
                    if (pbManager.currentSong.value == null) return@collectLatest
                    val lockscreenLyricsEnabled = SettingsManager.getInstance(this@PlaybackService).lockscreenLyricsEnabled.value
                    if (!lockscreenLyricsEnabled) return@collectLatest

                    if (currentSongLyrics.isNotEmpty()) {
                        val activeLine = currentSongLyrics.lastOrNull { it.timeMs <= pos }?.text
                        if (!activeLine.isNullOrBlank() && activeLine != lastLyricText) {
                            lastLyricText = activeLine
                            val activePlayer = pbManager.player
                            val updatedMetadata = activePlayer.mediaMetadata.buildUpon()
                                .setSubtitle(activeLine)
                                .setDescription(activeLine)
                                .build()
                            activePlayer.playlistMetadata = updatedMetadata
                        }
                    }
                }
            }
        }

        // Enhanced Media3 Notification Provider with reliable high-res artwork, sky-cyan accent & public visibility
        val baseProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.notification_channel_name)
            .build()
        baseProvider.setSmallIcon(R.drawable.ic_music_note)

        val styledProvider = object : MediaNotification.Provider {
            override fun createNotification(
                mediaSession: MediaSession,
                customLayout: com.google.common.collect.ImmutableList<CommandButton>,
                actionFactory: MediaNotification.ActionFactory,
                onNotificationChangedCallback: MediaNotification.Provider.Callback
            ): MediaNotification {
                val baseNotification = baseProvider.createNotification(
                    mediaSession,
                    customLayout,
                    actionFactory,
                    onNotificationChangedCallback
                )
                val song = pbManager.currentSong.value
                val notif = baseNotification.notification
                notif.color = 0xFF0284C7.toInt()
                notif.visibility = Notification.VISIBILITY_PUBLIC
                notif.flags = notif.flags or Notification.FLAG_NO_CLEAR

                // Guarantee rich large icon artwork on older OEM shades as well as modern Android 13–15 media cards
                if (song != null && notif.getLargeIcon() == null) {
                    val bmp = AlbumArtHelper.getArtworkBitmap(this@PlaybackService, song, maxDimension = 512)
                    if (bmp != null) {
                        @Suppress("DEPRECATION")
                        notif.largeIcon = bmp
                    }
                }
                return MediaNotification(baseNotification.notificationId, notif)
            }

            override fun handleCustomCommand(
                session: MediaSession,
                action: String,
                extras: Bundle
            ): Boolean = baseProvider.handleCustomCommand(session, action, extras)
        }

        setMediaNotificationProvider(styledProvider)
    }

    private fun buildLikeButton(isLiked: Boolean): CommandButton {
        val customCommandToggleFavorite = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
        return CommandButton.Builder()
            .setDisplayName(if (isLiked) "Liked" else "Like")
            .setSessionCommand(customCommandToggleFavorite)
            .setIconResId(if (isLiked) R.drawable.ic_thumb_up_filled else R.drawable.ic_thumb_up)
            .build()
    }

    private fun buildCustomButtons(isLiked: Boolean): List<CommandButton> {
        val rewindButton = CommandButton.Builder()
            .setDisplayName("Rewind 10s")
            .setSessionCommand(SessionCommand(ACTION_REWIND_10, Bundle.EMPTY))
            .setIconResId(R.drawable.ic_replay_10)
            .build()

        val forwardButton = CommandButton.Builder()
            .setDisplayName("Forward 10s")
            .setSessionCommand(SessionCommand(ACTION_FORWARD_10, Bundle.EMPTY))
            .setIconResId(R.drawable.ic_forward_10)
            .build()

        val lockscreenButton = CommandButton.Builder()
            .setDisplayName("Lyrics")
            .setSessionCommand(SessionCommand(ACTION_OPEN_LOCKSCREEN, Bundle.EMPTY))
            .setIconResId(R.drawable.ic_music_note)
            .build()

        return listOf(buildLikeButton(isLiked), rewindButton, forwardButton, lockscreenButton)
    }

    private fun updateNotificationLayout(isLiked: Boolean) {
        mediaSession?.setCustomLayout(buildCustomButtons(isLiked))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = getString(R.string.notification_channel_name)
            val descriptionText = getString(R.string.notification_channel_description)
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                setShowBadge(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player != null && (player.playWhenReady || player.mediaItemCount > 0)) {
            return
        }
        stopSelf()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND || level >= TRIM_MEMORY_RUNNING_LOW) {
            AlbumArtHelper.clearMemoryCache()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        bitmapLoader?.shutdown()
        bitmapLoader = null
        if (isScreenOffReceiverRegistered) {
            try {
                unregisterReceiver(screenOffReceiver)
                isScreenOffReceiverRegistered = false
            } catch (e: Exception) {
                Log.w("PlaybackService", "Failed to unregister screenOffReceiver", e)
            }
        }
        mediaSession?.run {
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
