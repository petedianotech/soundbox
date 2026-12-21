package com.example.player

import android.bluetooth.BluetoothA2dp
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.Song
import com.example.data.repository.MusicRepository
import com.example.util.HeadsetPlugReceiver
import com.example.util.SettingsManager
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Timer
import java.util.TimerTask
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Production-ready PlaybackManager with dual-player equal-power crossfade (0-12s),
 * resilient audio focus handling, smart error recovery, batched stats writes,
 * protected AudioEffects, and rock-solid background MediaSession integration.
 */
class PlaybackManager private constructor(private val context: Context) {

    private val repository = MusicRepository.getInstance(context)
    private val mainScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val settingsManager = SettingsManager.getInstance(context)

    private fun createLoadControl() = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            15_000, // 15s min buffer
            30_000, // 30s max buffer
            500,    // 500ms initial buffer for instant start
            1_000   // 1s buffer after rebuffer
        )
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    private fun buildExoPlayer(): ExoPlayer = ExoPlayer.Builder(context)
        .setLoadControl(createLoadControl())
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build(),
            false
        )
        .setHandleAudioBecomingNoisy(false)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .build()

    private val playerA: ExoPlayer = buildExoPlayer()
    private val playerB: ExoPlayer = buildExoPlayer()

    @Volatile
    private var activePlayerRef: ExoPlayer = playerA
    private val standbyPlayerRef: ExoPlayer
        get() = if (activePlayerRef === playerA) playerB else playerA

    val player: ExoPlayer get() = activePlayerRef
    val activePlayer: ExoPlayer get() = activePlayerRef
    val standbyPlayer: ExoPlayer get() = standbyPlayerRef
    val fadePlayer: ExoPlayer get() = standbyPlayerRef

    var onActivePlayerChanged: ((ExoPlayer) -> Unit)? = null

    private var headsetReceiver: HeadsetPlugReceiver? = null
    private var headsetReceiverRegistered: Boolean = false
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var hasSystemAudioFocus = false
    private var pausedByTransientFocusLoss = false
    private var audioFocusRequestHelper: Any? = null

    private var duckVolumeMultiplier = 1.0f
    private var sleepFadeMultiplier = 1.0f
    private var activeCrossfadeGain = 1.0f
    private var standbyCrossfadeGain = 0.0f

    private var crossfadeJob: Job? = null
    @Volatile
    private var isCrossfading = false
    private var lastCrossfadeSourceSongId: String? = null

    private var consecutiveErrorCount = 0
    private var unsavedListeningMs = 0L
    private var lastListeningFlushTimestamp = SystemClock.elapsedRealtime()

    private val _isCrossfadeActive = MutableStateFlow(false)
    val isCrossfadeActive: StateFlow<Boolean> = _isCrossfadeActive.asStateFlow()

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        mainScope.launch(Dispatchers.Main) {
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    pausedByTransientFocusLoss = false
                    pauseInternal(abandonFocus = true)
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    // Pause without abandoning focus so AUDIOFOCUS_GAIN reliably resumes playback.
                    if (_isPlaying.value || activePlayerRef.isPlaying || isCrossfading) {
                        pausedByTransientFocusLoss = true
                        cancelCrossfade(snapToIncoming = false)
                        try { activePlayerRef.pause() } catch (_: Exception) {}
                        flushListeningTime()
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    duckVolumeMultiplier = 0.3f
                    updatePlayerVolume()
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    duckVolumeMultiplier = 1.0f
                    updatePlayerVolume()
                    if (pausedByTransientFocusLoss) {
                        pausedByTransientFocusLoss = false
                        resumePlaybackInternal()
                    }
                }
            }
        }
    }

    fun requestSystemAudioFocus(): Boolean {
        if (hasSystemAudioFocus) return true
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusChangeListener, Handler(Looper.getMainLooper()))
                .setAcceptsDelayedFocusGain(true)
                .build()
            audioFocusRequestHelper = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasSystemAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        return hasSystemAudioFocus
    }

    fun abandonSystemAudioFocus() {
        if (!hasSystemAudioFocus) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (audioFocusRequestHelper as? android.media.AudioFocusRequest)?.let {
                audioManager.abandonAudioFocusRequest(it)
            }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusChangeListener)
        }
        hasSystemAudioFocus = false
    }

    private var currentSongPlayedMs = 0L
    private var hasCountedPlayForCurrentSong = false
    private var lastTickTimestamp = SystemClock.elapsedRealtime()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _shuffleMode = MutableStateFlow(false)
    val shuffleMode: StateFlow<Boolean> = _shuffleMode.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _playbackPitch = MutableStateFlow(1.0f)
    val playbackPitch: StateFlow<Float> = _playbackPitch.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _sleepTimerMillis = MutableStateFlow(0L)
    val sleepTimerMillis: StateFlow<Long> = _sleepTimerMillis.asStateFlow()

    private val _equalizerEnabled = MutableStateFlow(settingsManager.isEqualizerEnabled())
    val equalizerEnabled: StateFlow<Boolean> = _equalizerEnabled.asStateFlow()

    private val _eqBandLevels = MutableStateFlow(settingsManager.getEqualizerBandLevels())
    val eqBandLevels: StateFlow<List<Float>> = _eqBandLevels.asStateFlow()

    private val _preampGain = MutableStateFlow(settingsManager.getPreampGain())
    val preampGain: StateFlow<Float> = _preampGain.asStateFlow()

    private val _bassBoostStrength = MutableStateFlow(settingsManager.getBassBoostStrength())
    val bassBoostStrength: StateFlow<Int> = _bassBoostStrength.asStateFlow()

    private val _trebleGain = MutableStateFlow(settingsManager.getTrebleGain())
    val trebleGain: StateFlow<Float> = _trebleGain.asStateFlow()

    private val _virtualizerStrength = MutableStateFlow(settingsManager.getVirtualizerStrength())
    val virtualizerStrength: StateFlow<Int> = _virtualizerStrength.asStateFlow()

    private val _audioBalance = MutableStateFlow(settingsManager.getAudioBalance())
    val audioBalance: StateFlow<Float> = _audioBalance.asStateFlow()

    private val _reverbPreset = MutableStateFlow(settingsManager.getReverbPreset())
    val reverbPreset: StateFlow<Int> = _reverbPreset.asStateFlow()

    private val _currentPresetName = MutableStateFlow(settingsManager.getEqualizerPresetName())
    val currentPresetName: StateFlow<String> = _currentPresetName.asStateFlow()

    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _equalizerHardwareBands = MutableStateFlow(0)
    val equalizerHardwareBands: StateFlow<Int> = _equalizerHardwareBands.asStateFlow()

    private val _equalizerStatus = MutableStateFlow("DSP Engine Active")
    val equalizerStatus: StateFlow<String> = _equalizerStatus.asStateFlow()

    private var sleepTimer: Timer? = null
    private var sleepTimerFadeOutEnabled: Boolean = true
    private val handler = Handler(Looper.getMainLooper())

    private var controllerFuture: ListenableFuture<MediaController>? = null
    var mediaController: MediaController? = null
        private set

    private var lastAttachedSessionId: Int = -1
    private val userBandFrequencies = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    private fun flushListeningTime() {
        if (unsavedListeningMs > 0L) {
            val delta = unsavedListeningMs
            unsavedListeningMs = 0L
            settingsManager.addListeningTimeMs(delta)
        }
        lastListeningFlushTimestamp = SystemClock.elapsedRealtime()
    }

    private val positionTrackerRunnable = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val curPlayer = activePlayerRef
            if (_isPlaying.value || curPlayer.isPlaying) {
                val delta = (now - lastTickTimestamp).coerceAtLeast(0L)
                if (delta in 50L..2500L && curPlayer.isPlaying) {
                    currentSongPlayedMs += delta
                    unsavedListeningMs += delta
                    if (now - lastListeningFlushTimestamp >= 15_000L) {
                        flushListeningTime()
                    }
                    val current = _currentSong.value
                    if (current != null && !hasCountedPlayForCurrentSong) {
                        val threshold = if (current.duration in 1..60_000L) (current.duration / 2) else 30_000L
                        if (currentSongPlayedMs >= threshold) {
                            hasCountedPlayForCurrentSong = true
                            mainScope.launch(Dispatchers.IO) { repository.incrementPlayCount(current.id) }
                        }
                    }
                }
                lastTickTimestamp = now
                val curPos = curPlayer.currentPosition.coerceAtLeast(0L)
                val dur = curPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                    ?: _duration.value
                _currentPosition.value = curPos
                if (dur > 0L && _duration.value != dur) {
                    _duration.value = dur
                }

                // Trigger real equal-power dual-player crossfade (up to 12s)
                val crossfadeSec = settingsManager.crossfadeDurationSec.value.coerceIn(0, 12)
                val currentSong = _currentSong.value
                if (
                    crossfadeSec > 0 &&
                    !isCrossfading &&
                    curPlayer.isPlaying &&
                    _repeatMode.value != Player.REPEAT_MODE_ONE &&
                    currentSong != null &&
                    currentSong.id != lastCrossfadeSourceSongId &&
                    dur > 4_000L
                ) {
                    val requestedMs = crossfadeSec * 1000L
                    // Keep at least 1.5s of clean solo intro/outro for short tracks
                    val effectiveCrossfadeMs = requestedMs.coerceAtMost((dur / 2L).coerceAtLeast(1_000L))
                    val remainingMs = dur - curPos
                    if (remainingMs in 250L..effectiveCrossfadeMs) {
                        val nextSong = resolveNextSong()
                        if (nextSong != null && nextSong.id != currentSong.id) {
                            startCrossfadeTo(nextSong, effectiveCrossfadeMs)
                        }
                    }
                }
            } else {
                lastTickTimestamp = now
            }
            handler.postDelayed(this, 250)
        }
    }

    init {
        try { NativeAudioEngine.init(44100, 2) } catch (e: Exception) { Log.w("PlaybackManager", "NativeAudioEngine init: ${e.message}") }
        setupPlayerListeners(playerA)
        setupPlayerListeners(playerB)
        registerHeadsetReceiverIfNeeded()
        handler.post(positionTrackerRunnable)
        restorePlaybackState()
        initializeMediaController()
    }

    private fun initializeMediaController() {
        try {
            val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
            controllerFuture?.addListener({
                try { mediaController = controllerFuture?.get() } catch (e: Exception) { Log.e("PlaybackManager", "MediaController fail", e) }
            }, MoreExecutors.directExecutor())
        } catch (e: Exception) {
            Log.w("PlaybackManager", "initializeMediaController error: ${e.message}")
        }
    }

    private fun registerHeadsetReceiverIfNeeded() {
        if (headsetReceiverRegistered) return
        try {
            val receiver = HeadsetPlugReceiver()
            val headsetFilter = IntentFilter().apply {
                addAction(Intent.ACTION_HEADSET_PLUG)
                addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            }
            androidx.core.content.ContextCompat.registerReceiver(
                context.applicationContext,
                receiver,
                headsetFilter,
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED
            )
            headsetReceiver = receiver
            headsetReceiverRegistered = true
        } catch (e: Exception) {
            Log.w("PlaybackManager", "HeadsetPlugReceiver: ${e.message}")
        }
    }

    private fun setupPlayerListeners(target: ExoPlayer) {
        target.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlayingChanged: Boolean) {
                if (target !== activePlayerRef) return
                _isPlaying.value = isPlayingChanged
                val dur = target.duration
                if (dur > 0L && dur != C.TIME_UNSET) {
                    _duration.value = dur
                }
                if (isPlayingChanged) {
                    consecutiveErrorCount = 0
                } else {
                    flushListeningTime()
                }
                com.example.widget.SoundboxAppWidget.updateAllWidgets(context)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (target !== activePlayerRef) return
                when (playbackState) {
                    Player.STATE_READY -> {
                        val sid = target.audioSessionId
                        if (sid > 0) {
                            _audioSessionId.value = sid
                            initAudioEffects(sid)
                        }
                        if (target.playWhenReady) {
                            consecutiveErrorCount = 0
                        }
                    }
                    Player.STATE_ENDED -> {
                        if (isCrossfading) return
                        val currentQueue = _queue.value
                        val current = _currentSong.value
                        when {
                            _repeatMode.value == Player.REPEAT_MODE_ONE && current != null -> {
                                target.seekTo(0L)
                                target.playWhenReady = true
                                target.play()
                            }
                            else -> {
                                val next = resolveNextSong()
                                when {
                                    next != null -> playSongDirect(next, currentQueue)
                                    _repeatMode.value == Player.REPEAT_MODE_ALL && currentQueue.isNotEmpty() -> {
                                        playSongDirect(currentQueue.first(), currentQueue)
                                    }
                                    _shuffleMode.value && currentQueue.size > 1 -> {
                                        val randomNext = currentQueue.filter { it.id != current?.id }.randomOrNull()
                                            ?: currentQueue.first()
                                        playSongDirect(randomNext, currentQueue)
                                    }
                                    else -> {
                                        _isPlaying.value = false
                                        flushListeningTime()
                                        saveCurrentState(current?.id ?: "", 0L)
                                    }
                                }
                            }
                        }
                    }
                    Player.STATE_IDLE, Player.STATE_BUFFERING -> {}
                }
                com.example.widget.SoundboxAppWidget.updateAllWidgets(context)
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("PlaybackManager", "ExoPlayer playback error: ${error.errorCodeName} (${error.errorCode})", error)
                if (target !== activePlayerRef) {
                    // Standby player failed during crossfade — cancel crossfade cleanly without stopping active song
                    cancelCrossfade(snapToIncoming = false)
                    return
                }
                consecutiveErrorCount++
                val currentQueue = _queue.value
                val maxRetries = currentQueue.size.coerceAtMost(5)
                if (currentQueue.size > 1 && consecutiveErrorCount <= maxRetries) {
                    val next = resolveNextSong(forceAdvance = true)
                    if (next != null) {
                        Log.w("PlaybackManager", "Skipping unplayable track; advancing to ${next.title} (attempt $consecutiveErrorCount/$maxRetries)")
                        playSongDirect(next, currentQueue, preserveErrorCount = true)
                        return
                    }
                }
                _isPlaying.value = false
                flushListeningTime()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (target !== activePlayerRef) return
                val mediaId = mediaItem?.mediaId ?: return
                flushListeningTime()
                currentSongPlayedMs = 0L
                hasCountedPlayForCurrentSong = false
                lastTickTimestamp = SystemClock.elapsedRealtime()
                _queue.value.find { it.id == mediaId }?.let {
                    _currentSong.value = it
                    _duration.value = it.duration
                }
                mainScope.launch {
                    repository.getSongById(mediaId)?.let { song ->
                        _currentSong.value = song
                        if (song.duration > 0L) _duration.value = song.duration
                        saveCurrentState(song.id, target.currentPosition.coerceAtLeast(0L))
                        com.example.widget.SoundboxAppWidget.updateAllWidgets(context)
                    }
                }
            }
        })

        target.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
                if (target !== activePlayerRef) return
                if (audioSessionId > 0) {
                    _audioSessionId.value = audioSessionId
                    initAudioEffects(audioSessionId)
                }
            }
        })
    }

    private fun startCrossfadeTo(nextSong: Song, durationMs: Long) {
        val outgoing = activePlayerRef
        val incoming = standbyPlayerRef
        val currentQueue = _queue.value
        val sourceId = _currentSong.value?.id

        crossfadeJob?.cancel()
        isCrossfading = true
        _isCrossfadeActive.value = true
        lastCrossfadeSourceSongId = sourceId

        val mediaItems = currentQueue.map { buildMediaItem(it) }
        val nextIndex = currentQueue.indexOfFirst { it.id == nextSong.id }.coerceAtLeast(0)

        try {
            incoming.playbackParameters = PlaybackParameters(_playbackSpeed.value, _playbackPitch.value)
            incoming.repeatMode = _repeatMode.value
            incoming.shuffleModeEnabled = _shuffleMode.value
            incoming.setMediaItems(mediaItems, nextIndex, 0L)
            activeCrossfadeGain = 1.0f
            standbyCrossfadeGain = 0.0f
            incoming.volume = 0f
            incoming.playWhenReady = true
            incoming.prepare()
            incoming.play()
        } catch (e: Exception) {
            Log.e("PlaybackManager", "Crossfade prepare failed: ${e.message}", e)
            cancelCrossfade(snapToIncoming = false)
            return
        }

        crossfadeJob = mainScope.launch(Dispatchers.Main) {
            try {
                // Wait briefly for incoming player to buffer before fading down outgoing
                var waitedMs = 0L
                while (
                    isActive &&
                    incoming.playbackState != Player.STATE_READY &&
                    incoming.playbackState != Player.STATE_ENDED &&
                    waitedMs < 1500L
                ) {
                    delay(40L)
                    waitedMs += 40L
                }

                if (!isActive || incoming.playbackState == Player.STATE_IDLE) {
                    cancelCrossfade(snapToIncoming = false)
                    return@launch
                }

                val safeDurationMs = durationMs.coerceIn(500L, 12_000L)
                val stepMs = 50L
                val startTime = SystemClock.elapsedRealtime()
                val master = getTargetMasterVolume()

                while (isActive) {
                    val elapsed = SystemClock.elapsedRealtime() - startTime
                    val progress = (elapsed.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
                    // Equal-power curve keeps perceived loudness steady during overlap
                    val outGain = cos(progress * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
                    val inGain = sin(progress * (PI / 2.0)).toFloat().coerceIn(0f, 1f)

                    activeCrossfadeGain = outGain
                    standbyCrossfadeGain = inGain
                    try {
                        outgoing.volume = (master * duckVolumeMultiplier * sleepFadeMultiplier * outGain).coerceIn(0f, 1f)
                        incoming.volume = (master * duckVolumeMultiplier * sleepFadeMultiplier * inGain).coerceIn(0f, 1f)
                    } catch (_: Exception) {}

                    if (progress >= 1f || !outgoing.isPlaying && progress >= 0.4f) {
                        break
                    }
                    delay(stepMs)
                }

                if (isActive) {
                    completeCrossfadeSwap(outgoing, incoming, nextSong)
                }
            } catch (e: Exception) {
                Log.w("PlaybackManager", "Crossfade cancelled/error: ${e.message}")
                isCrossfading = false
                _isCrossfadeActive.value = false
                activeCrossfadeGain = 1f
                standbyCrossfadeGain = 0f
                updatePlayerVolume()
            }
        }
    }

    private fun completeCrossfadeSwap(outgoing: ExoPlayer, incoming: ExoPlayer, nextSong: Song) {
        flushListeningTime()
        activePlayerRef = incoming
        activeCrossfadeGain = 1.0f
        standbyCrossfadeGain = 0.0f
        isCrossfading = false
        _isCrossfadeActive.value = false
        lastCrossfadeSourceSongId = null

        currentSongPlayedMs = 0L
        hasCountedPlayForCurrentSong = false
        lastTickTimestamp = SystemClock.elapsedRealtime()

        try {
            outgoing.pause()
            outgoing.volume = 0f
        } catch (_: Exception) {}

        updatePlayerVolume()
        _currentSong.value = nextSong
        val dur = incoming.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: nextSong.duration
        _duration.value = dur
        _currentPosition.value = incoming.currentPosition.coerceAtLeast(0L)
        _isPlaying.value = incoming.isPlaying || incoming.playWhenReady

        val sid = incoming.audioSessionId
        if (sid > 0) {
            _audioSessionId.value = sid
            initAudioEffects(sid)
        }

        // Notify PlaybackService so MediaSession stays attached to the active player
        onActivePlayerChanged?.invoke(incoming)
        saveCurrentState(nextSong.id, incoming.currentPosition.coerceAtLeast(0L))
        com.example.widget.SoundboxAppWidget.updateAllWidgets(context)
    }

    private fun cancelCrossfade(snapToIncoming: Boolean) {
        crossfadeJob?.cancel()
        crossfadeJob = null
        val outgoing = activePlayerRef
        val incoming = standbyPlayerRef
        if (isCrossfading) {
            if (!snapToIncoming) {
                try {
                    incoming.pause()
                    incoming.volume = 0f
                } catch (_: Exception) {}
            }
        }
        isCrossfading = false
        _isCrossfadeActive.value = false
        activeCrossfadeGain = 1.0f
        standbyCrossfadeGain = 0.0f
        updatePlayerVolume()
    }

    private fun releaseAudioEffects() {
        try { equalizer?.release() } catch (_: Exception) {}
        equalizer = null
        try { bassBoost?.release() } catch (_: Exception) {}
        bassBoost = null
        try { virtualizer?.release() } catch (_: Exception) {}
        virtualizer = null
    }

    private fun initAudioEffects(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (equalizer != null && lastAttachedSessionId == audioSessionId) {
            applyHardwareEqualizerBands()
            return
        }
        releaseAudioEffects()
        lastAttachedSessionId = audioSessionId

        try {
            context.sendBroadcast(
                Intent(android.media.audiofx.AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                    putExtra(android.media.audiofx.AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                    putExtra(android.media.audiofx.AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                    putExtra(android.media.audiofx.AudioEffect.EXTRA_CONTENT_TYPE, android.media.audiofx.AudioEffect.CONTENT_TYPE_MUSIC)
                }
            )
        } catch (_: Exception) {}

        try {
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = _equalizerEnabled.value
            }
            _equalizerHardwareBands.value = equalizer?.numberOfBands?.toInt() ?: 0
            _equalizerStatus.value = "Hardware EQ (${_equalizerHardwareBands.value} bands)"
        } catch (e: Exception) {
            Log.w("PlaybackManager", "Hardware Equalizer init skipped: ${e.message}")
            _equalizerStatus.value = "Software DSP Active"
        }

        try {
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = _bassBoostStrength.value > 0
                if (strengthSupported) {
                    setStrength(_bassBoostStrength.value.toShort().coerceIn(0, 1000))
                }
            }
        } catch (_: Exception) {}

        try {
            virtualizer = Virtualizer(0, audioSessionId).apply {
                enabled = _virtualizerStrength.value > 0
                if (strengthSupported) {
                    setStrength(_virtualizerStrength.value.toShort().coerceIn(0, 1000))
                }
            }
        } catch (_: Exception) {}

        applyHardwareEqualizerBands()
    }

    fun getTargetMasterVolume(): Float =
        Math.pow(10.0, (_preampGain.value / 20.0).toDouble()).toFloat().coerceIn(0.05f, 1.0f)

    private fun updatePlayerVolume() {
        try {
            val master = getTargetMasterVolume() * duckVolumeMultiplier * sleepFadeMultiplier
            activePlayerRef.volume = (master * activeCrossfadeGain).coerceIn(0f, 1f)
            if (isCrossfading) {
                standbyPlayerRef.volume = (master * standbyCrossfadeGain).coerceIn(0f, 1f)
            }
        } catch (_: Exception) {}
    }

    private fun applyHardwareEqualizerBands() {
        updatePlayerVolume()
        val eq = equalizer ?: return
        try {
            val numBands = eq.numberOfBands.toInt()
            val currentGains = _eqBandLevels.value
            val preamp = _preampGain.value
            val treble = _trebleGain.value
            val bassBoostFactor = _bassBoostStrength.value / 1000f
            val minLevel = eq.bandLevelRange?.get(0)?.toInt() ?: -1500
            val maxLevel = eq.bandLevelRange?.get(1)?.toInt() ?: 1500

            for (hwBand in 0 until numBands) {
                val hwFreqHz = try {
                    (eq.getCenterFreq(hwBand.toShort()) / 1000).coerceAtLeast(20)
                } catch (_: Exception) {
                    val ratio = hwBand.toFloat() / (numBands - 1).coerceAtLeast(1)
                    (31 * Math.pow(16000.0 / 31.0, ratio.toDouble())).toInt()
                }
                var closestIdx = 0
                var minDiff = Float.MAX_VALUE
                for (i in userBandFrequencies.indices) {
                    val diff = Math.abs(Math.log(hwFreqHz.toDouble()) - Math.log(userBandFrequencies[i].toDouble())).toFloat()
                    if (diff < minDiff) {
                        minDiff = diff
                        closestIdx = i
                    }
                }
                var targetGainDb = currentGains.getOrElse(closestIdx) { 0f } + preamp
                if (hwFreqHz >= 3000) targetGainDb += treble * ((hwFreqHz - 3000f) / 13000f).coerceIn(0.2f, 1f)
                if (hwFreqHz <= 250) targetGainDb += (bassBoostFactor * 6f) * (1f - (hwFreqHz / 250f)).coerceIn(0.2f, 1f)
                eq.setBandLevel(hwBand.toShort(), (targetGainDb * 100f).toInt().coerceIn(minLevel, maxLevel).toShort())
            }
        } catch (_: Exception) {}
    }

    private fun buildMediaItem(songItem: Song): MediaItem {
        val fileUri = repository.getSongUri(songItem) ?: if (songItem.path.startsWith("content://") || songItem.path.startsWith("file://")) {
            android.net.Uri.parse(songItem.path)
        } else {
            android.net.Uri.fromFile(java.io.File(songItem.path))
        }
        val artUri = com.example.util.AlbumArtHelper.getArtworkUri(context, songItem)
        val metaBuilder = androidx.media3.common.MediaMetadata.Builder()
            .setTitle(songItem.title)
            .setArtist(songItem.artist)
            .setAlbumTitle(songItem.album)
            .setDisplayTitle(songItem.title)
            .setArtworkUri(artUri)
        return MediaItem.Builder()
            .setMediaId(songItem.id)
            .setUri(fileUri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    fun startPlaybackService() {
        try {
            val intent = Intent(context, PlaybackService::class.java)
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            Log.e("PlaybackManager", "startPlaybackService: ${e.message}")
        }
    }

    private fun resolveNextSong(forceAdvance: Boolean = false): Song? {
        val currentQueue = _queue.value
        if (currentQueue.isEmpty()) return null
        val current = _currentSong.value
        if (!forceAdvance && _repeatMode.value == Player.REPEAT_MODE_ONE && current != null) {
            return current
        }
        val currentIndex = currentQueue.indexOfFirst { it.id == current?.id }
        return when {
            _shuffleMode.value && currentQueue.size > 1 -> currentQueue.filter { it.id != current?.id }.randomOrNull()
            currentIndex >= 0 && currentIndex + 1 < currentQueue.size -> currentQueue[currentIndex + 1]
            _repeatMode.value == Player.REPEAT_MODE_ALL -> currentQueue.first()
            forceAdvance && currentQueue.size > 1 -> currentQueue.firstOrNull { it.id != current?.id }
            else -> null
        }
    }

    fun playSongDirect(song: Song, customQueue: List<Song> = emptyList(), preserveErrorCount: Boolean = false) {
        cancelCrossfade(snapToIncoming = false)
        lastCrossfadeSourceSongId = null
        if (!preserveErrorCount) consecutiveErrorCount = 0
        pausedByTransientFocusLoss = false
        duckVolumeMultiplier = 1.0f
        flushListeningTime()

        val currentList = if (customQueue.isNotEmpty()) customQueue else listOf(song)
        _queue.value = currentList
        _currentSong.value = song
        _duration.value = song.duration
        _currentPosition.value = 0L
        currentSongPlayedMs = 0L
        hasCountedPlayForCurrentSong = false
        lastTickTimestamp = SystemClock.elapsedRealtime()

        val mediaItems = currentList.map { buildMediaItem(it) }
        val index = currentList.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        activeCrossfadeGain = 1.0f
        requestSystemAudioFocus()
        updatePlayerVolume()

        val curPlayer = activePlayerRef
        try {
            // Avoid stop()/clearMediaItems() to prevent foreground notification drop on Android 12+/14+
            curPlayer.setMediaItems(mediaItems, index, 0L)
            curPlayer.playbackParameters = PlaybackParameters(_playbackSpeed.value, _playbackPitch.value)
            curPlayer.repeatMode = _repeatMode.value
            curPlayer.shuffleModeEnabled = _shuffleMode.value
            curPlayer.playWhenReady = true
            curPlayer.prepare()
            curPlayer.play()
        } catch (e: Exception) {
            Log.e("PlaybackManager", "playSongDirect failed: ${e.message}", e)
        }

        val sid = curPlayer.audioSessionId
        if (sid > 0) {
            _audioSessionId.value = sid
            try { initAudioEffects(sid) } catch (_: Exception) {}
        }
        saveCurrentState(song.id, 0L)
        startPlaybackService()
        com.example.widget.SoundboxAppWidget.updateAllWidgets(context)
    }

    private fun resumePlaybackInternal() {
        val curPlayer = activePlayerRef
        requestSystemAudioFocus()
        duckVolumeMultiplier = 1.0f
        updatePlayerVolume()
        if (curPlayer.playbackState == Player.STATE_IDLE) {
            val song = _currentSong.value
            if (curPlayer.mediaItemCount == 0 && song != null) {
                playSongDirect(song, _queue.value.ifEmpty { listOf(song) })
                return
            }
            curPlayer.prepare()
        }
        curPlayer.playWhenReady = true
        curPlayer.play()
        startPlaybackService()
    }

    fun play() {
        mainScope.launch(Dispatchers.Main) {
            pausedByTransientFocusLoss = false
            resumePlaybackInternal()
        }
    }

    private fun pauseInternal(abandonFocus: Boolean) {
        cancelCrossfade(snapToIncoming = false)
        try { activePlayerRef.pause() } catch (_: Exception) {}
        flushListeningTime()
        if (abandonFocus) abandonSystemAudioFocus()
    }

    fun pause() {
        mainScope.launch(Dispatchers.Main) {
            pausedByTransientFocusLoss = false
            pauseInternal(abandonFocus = true)
        }
    }

    fun playSong(song: Song, customQueue: List<Song> = emptyList()) = playSongDirect(song, customQueue)

    fun playNext(song: Song) {
        mainScope.launch(Dispatchers.Main) {
            val curPlayer = activePlayerRef
            val currentQueue = _queue.value.toMutableList()
            val currentIndex = curPlayer.currentMediaItemIndex
            val mediaItem = buildMediaItem(song)
            if (currentIndex in currentQueue.indices) {
                currentQueue.add(currentIndex + 1, song)
                curPlayer.addMediaItem(currentIndex + 1, mediaItem)
            } else {
                currentQueue.add(song)
                curPlayer.addMediaItem(mediaItem)
            }
            _queue.value = currentQueue
            saveCurrentState(_currentSong.value?.id ?: song.id, curPlayer.currentPosition.coerceAtLeast(0L))
        }
    }

    fun addToQueue(song: Song) {
        mainScope.launch(Dispatchers.Main) {
            val curPlayer = activePlayerRef
            val currentQueue = _queue.value.toMutableList()
            currentQueue.add(song)
            curPlayer.addMediaItem(buildMediaItem(song))
            _queue.value = currentQueue
            saveCurrentState(_currentSong.value?.id ?: song.id, curPlayer.currentPosition.coerceAtLeast(0L))
        }
    }

    fun removeFromQueue(index: Int) {
        mainScope.launch(Dispatchers.Main) {
            val curPlayer = activePlayerRef
            if (index in 0 until curPlayer.mediaItemCount) {
                curPlayer.removeMediaItem(index)
                val updatedQueue = _queue.value.toMutableList()
                if (index < updatedQueue.size) {
                    updatedQueue.removeAt(index)
                    _queue.value = updatedQueue
                    saveCurrentState(_currentSong.value?.id ?: "", curPlayer.currentPosition.coerceAtLeast(0L))
                }
            }
        }
    }

    fun clearQueue() {
        mainScope.launch(Dispatchers.Main) {
            cancelCrossfade(snapToIncoming = false)
            activePlayerRef.clearMediaItems()
            standbyPlayerRef.clearMediaItems()
            _queue.value = emptyList()
            _currentSong.value = null
            flushListeningTime()
            saveCurrentState("", 0L)
        }
    }

    fun playPause() {
        mainScope.launch(Dispatchers.Main) {
            if (activePlayerRef.isPlaying || _isPlaying.value) pause() else play()
        }
    }

    fun resumeOnHeadsetConnected() {
        mainScope.launch(Dispatchers.Main) {
            if (_isPlaying.value || activePlayerRef.isPlaying) return@launch
            if (activePlayerRef.mediaItemCount > 0) {
                play()
                return@launch
            }
            val targetSong = _currentSong.value ?: run {
                val lastSongId = context.getSharedPreferences("soundbox_playback", Context.MODE_PRIVATE)
                    .getString("last_song_id", null)
                if (lastSongId != null) repository.getSongById(lastSongId) else null
            } ?: repository.allSongs.firstOrNull()?.firstOrNull()
            if (targetSong != null) playSong(targetSong)
        }
    }

    fun pauseOnHeadsetDisconnected() {
        mainScope.launch(Dispatchers.Main) {
            if (activePlayerRef.isPlaying || _isPlaying.value || isCrossfading) {
                pausedByTransientFocusLoss = false
                pauseInternal(abandonFocus = true)
            }
        }
    }

    fun skipNext() {
        mainScope.launch(Dispatchers.Main) {
            val nextSong = resolveNextSong(forceAdvance = true)
            if (nextSong != null) {
                playSongDirect(nextSong, _queue.value)
            } else if (activePlayerRef.hasNextMediaItem()) {
                cancelCrossfade(snapToIncoming = false)
                activePlayerRef.seekToNext()
            }
        }
    }

    fun skipPrevious() {
        mainScope.launch(Dispatchers.Main) {
            val curPlayer = activePlayerRef
            val currentQueue = _queue.value
            val currentIndex = curPlayer.currentMediaItemIndex
            if (curPlayer.currentPosition > 3000L) {
                cancelCrossfade(snapToIncoming = false)
                lastCrossfadeSourceSongId = null
                curPlayer.seekTo(0L)
                return@launch
            }
            val prevSong = if (currentIndex - 1 >= 0 && currentIndex - 1 < currentQueue.size) {
                currentQueue[currentIndex - 1]
            } else if (_repeatMode.value == Player.REPEAT_MODE_ALL && currentQueue.isNotEmpty()) {
                currentQueue.last()
            } else {
                null
            }
            if (prevSong != null) {
                playSongDirect(prevSong, currentQueue)
            } else if (curPlayer.hasPreviousMediaItem()) {
                cancelCrossfade(snapToIncoming = false)
                curPlayer.seekToPrevious()
            } else {
                cancelCrossfade(snapToIncoming = false)
                curPlayer.seekTo(0L)
            }
        }
    }

    fun seekTo(position: Long) {
        mainScope.launch(Dispatchers.Main) {
            cancelCrossfade(snapToIncoming = false)
            lastCrossfadeSourceSongId = null
            activePlayerRef.seekTo(position)
            _currentPosition.value = position
        }
    }

    fun seekBackward(ms: Long = 10000L) {
        mainScope.launch(Dispatchers.Main) {
            cancelCrossfade(snapToIncoming = false)
            lastCrossfadeSourceSongId = null
            val p = (activePlayerRef.currentPosition - ms).coerceAtLeast(0L)
            activePlayerRef.seekTo(p)
            _currentPosition.value = p
        }
    }

    fun seekForward(ms: Long = 10000L) {
        mainScope.launch(Dispatchers.Main) {
            cancelCrossfade(snapToIncoming = false)
            lastCrossfadeSourceSongId = null
            val curPlayer = activePlayerRef
            val d = if (curPlayer.duration > 0) curPlayer.duration else Long.MAX_VALUE
            val p = (curPlayer.currentPosition + ms).coerceAtMost(d)
            curPlayer.seekTo(p)
            _currentPosition.value = p
        }
    }

    fun setShuffleMode(enabled: Boolean) {
        mainScope.launch(Dispatchers.Main) {
            _shuffleMode.value = enabled
            playerA.shuffleModeEnabled = enabled
            playerB.shuffleModeEnabled = enabled
        }
    }

    fun setRepeatMode(mode: Int) {
        mainScope.launch(Dispatchers.Main) {
            _repeatMode.value = mode
            playerA.repeatMode = mode
            playerB.repeatMode = mode
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        mainScope.launch(Dispatchers.Main) {
            _playbackSpeed.value = speed
            val params = PlaybackParameters(speed, _playbackPitch.value)
            playerA.playbackParameters = params
            playerB.playbackParameters = params
        }
    }

    fun setPlaybackPitch(pitch: Float) {
        mainScope.launch(Dispatchers.Main) {
            _playbackPitch.value = pitch
            val params = PlaybackParameters(_playbackSpeed.value, pitch)
            playerA.playbackParameters = params
            playerB.playbackParameters = params
        }
    }

    fun setPlaybackRate(speed: Float, pitch: Float) {
        mainScope.launch(Dispatchers.Main) {
            val params = PlaybackParameters(speed, pitch)
            playerA.playbackParameters = params
            playerB.playbackParameters = params
            _playbackSpeed.value = speed
            _playbackPitch.value = pitch
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _equalizerEnabled.value = enabled
        settingsManager.setEqualizerEnabled(enabled)
        try { equalizer?.enabled = enabled } catch (_: Exception) {}
        applyHardwareEqualizerBands()
    }

    fun setEqBandLevels(levels: List<Float>) {
        _eqBandLevels.value = levels
        settingsManager.setEqualizerBandLevels(levels)
        applyHardwareEqualizerBands()
    }

    fun setPreampGain(gain: Float) {
        _preampGain.value = gain
        settingsManager.setPreampGain(gain)
        applyHardwareEqualizerBands()
    }

    fun setBassBoostStrength(strength: Int) { setBassBoost(strength) }
    fun setTrebleGain(gain: Float) { _trebleGain.value = gain; settingsManager.setTrebleGain(gain); applyHardwareEqualizerBands() }
    fun setVirtualizerStrength(strength: Int) {
        _virtualizerStrength.value = strength
        settingsManager.setVirtualizerStrength(strength)
        try { virtualizer?.setStrength(strength.toShort().coerceIn(0, 1000)) } catch (_: Exception) {}
    }
    fun setAudioBalance(balance: Float) {
        _audioBalance.value = balance
        settingsManager.setAudioBalance(balance)
    }
    fun setReverbPreset(preset: Int) {
        _reverbPreset.value = preset
        settingsManager.setReverbPreset(preset)
    }
    fun setEqualizerPresetName(name: String) {
        _currentPresetName.value = name
        settingsManager.setEqualizerPresetName(name)
    }

    fun toggleEqualizer() {
        val nextState = !_equalizerEnabled.value
        _equalizerEnabled.value = nextState
        settingsManager.setEqualizerEnabled(nextState)
        try {
            equalizer?.enabled = nextState
            if (nextState) applyHardwareEqualizerBands()
        } catch (e: Exception) {
            Log.w("PlaybackManager", "Error toggling equalizer: ${e.message}")
        }
    }

    fun setEqBandLevel(bandIndex: Int, levelDb: Float) {
        val current = _eqBandLevels.value.toMutableList()
        if (bandIndex in current.indices) {
            current[bandIndex] = levelDb.coerceIn(-15f, 15f)
            _eqBandLevels.value = current
            _currentPresetName.value = "Custom"
            settingsManager.setEqualizerBandLevels(current)
            settingsManager.setEqualizerPresetName("Custom")
            applyHardwareEqualizerBands()
        }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _bassBoostStrength.value = clamped
        settingsManager.setBassBoostStrength(clamped)
        try {
            bassBoost?.let { boost ->
                boost.enabled = clamped > 0
                if (clamped > 0 && boost.strengthSupported) {
                    boost.setStrength(clamped.toShort())
                }
            }
        } catch (e: Exception) {
            Log.w("PlaybackManager", "Error setting bass boost strength: ${e.message}")
        }
        applyHardwareEqualizerBands()
    }

    fun applyPowerampPreset(
        presetName: String,
        bandGains: List<Float>,
        bassBoost: Int = 300,
        treble: Float = 0f,
        virtualizer: Int = 0,
        reverb: Int = 0
    ) {
        _currentPresetName.value = presetName
        _eqBandLevels.value = bandGains
        settingsManager.setEqualizerPresetName(presetName)
        settingsManager.setEqualizerBandLevels(bandGains)
        setBassBoost(bassBoost)
        setTrebleGain(treble)
        setVirtualizerStrength(virtualizer)
        setReverbPreset(reverb)
        applyHardwareEqualizerBands()
    }

    fun resetEqualizerToFlat() {
        applyPowerampPreset(
            presetName = "Flat",
            bandGains = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
            bassBoost = 0,
            treble = 0f,
            virtualizer = 0,
            reverb = 0
        )
    }

    fun setSleepTimer(millis: Long) {
        sleepTimer?.cancel()
        _sleepTimerMillis.value = millis
        if (millis <= 0L) return
        sleepTimer = Timer()
        val start = SystemClock.elapsedRealtime()
        sleepTimer?.scheduleAtFixedRate(object : TimerTask() {
            override fun run() {
                val left = (millis - (SystemClock.elapsedRealtime() - start)).coerceAtLeast(0L)
                _sleepTimerMillis.value = left
                if (left <= 0L) {
                    mainScope.launch(Dispatchers.Main) { pause() }
                    cancel()
                }
            }
        }, 0L, 1000L)
    }

    fun startSleepTimer(minutes: Int, fadeOutAtEnd: Boolean = true) {
        startSleepTimerSeconds(minutes * 60, fadeOutAtEnd)
    }

    fun startSleepTimerSeconds(seconds: Int, fadeOutAtEnd: Boolean = true) {
        sleepTimer?.cancel()
        sleepTimerFadeOutEnabled = fadeOutAtEnd
        if (seconds <= 0) {
            _sleepTimerMillis.value = 0L
            sleepFadeMultiplier = 1.0f
            updatePlayerVolume()
            return
        }
        val totalMs = seconds * 1000L
        _sleepTimerMillis.value = totalMs
        sleepTimer = Timer().apply {
            scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    handler.post {
                        val currentLeft = _sleepTimerMillis.value - 1000L
                        if (currentLeft <= 0) {
                            sleepFadeMultiplier = 1.0f
                            updatePlayerVolume()
                            pauseInternal(abandonFocus = true)
                            _sleepTimerMillis.value = 0L
                            cancel()
                        } else {
                            _sleepTimerMillis.value = currentLeft
                            if (sleepTimerFadeOutEnabled && currentLeft in 1L..15000L) {
                                sleepFadeMultiplier = (currentLeft / 15000f).coerceIn(0.05f, 1.0f)
                                updatePlayerVolume()
                            }
                        }
                    }
                }
            }, 1000L, 1000L)
        }
    }

    fun cancelSleepTimer() {
        sleepTimer?.cancel()
        sleepTimer = null
        _sleepTimerMillis.value = 0L
        sleepFadeMultiplier = 1.0f
        updatePlayerVolume()
    }

    fun stopSleepTimer() {
        cancelSleepTimer()
    }

    fun startSleepTimerEndOfTrack(fadeOutAtEnd: Boolean = true) {
        val remainingMs = (_duration.value - _currentPosition.value).coerceAtLeast(1000L)
        startSleepTimerSeconds((remainingMs / 1000L).toInt(), fadeOutAtEnd)
    }

    fun extendSleepTimer(minutes: Int = 5) {
        val currentMs = _sleepTimerMillis.value
        val newTotalSeconds = ((currentMs + minutes * 60_000L) / 1000L).toInt()
        startSleepTimerSeconds(newTotalSeconds, sleepTimerFadeOutEnabled)
    }

    fun toggleFavorite(song: Song) {
        val targetFav = !song.isFavorite
        if (_currentSong.value?.id == song.id) {
            _currentSong.value = _currentSong.value?.copy(isFavorite = targetFav)
        }
        _queue.value = _queue.value.map {
            if (it.id == song.id) it.copy(isFavorite = targetFav) else it
        }
        mainScope.launch(Dispatchers.IO) {
            repository.toggleFavorite(song.id, song.isFavorite)
        }
    }

    private fun saveCurrentState(songId: String, position: Long) {
        try {
            context.getSharedPreferences("soundbox_playback", Context.MODE_PRIVATE)
                .edit()
                .putString("last_song_id", songId)
                .putLong("last_position", position)
                .apply()
        } catch (_: Exception) {}
    }

    private fun restorePlaybackState() {
        mainScope.launch {
            try {
                val lastSongId = context.getSharedPreferences("soundbox_playback", Context.MODE_PRIVATE)
                    .getString("last_song_id", null) ?: return@launch
                repository.getSongById(lastSongId)?.let {
                    _currentSong.value = it
                    _duration.value = it.duration
                }
            } catch (_: Exception) {}
        }
    }

    fun refreshCurrentSongMetadata(updatedSong: Song) {
        if (_currentSong.value?.id == updatedSong.id) _currentSong.value = updatedSong
        val nextQueue = _queue.value.toMutableList()
        val index = nextQueue.indexOfFirst { it.id == updatedSong.id }
        if (index >= 0) {
            nextQueue[index] = updatedSong
            _queue.value = nextQueue
        }
    }

    fun onSongTrimmed(updatedSong: Song) {
        refreshCurrentSongMetadata(updatedSong)
        if (_currentSong.value?.id == updatedSong.id) {
            _duration.value = updatedSong.duration
            _currentPosition.value = 0L
            val isCurrentlyPlaying = _isPlaying.value
            val currentList = _queue.value
            val mediaItems = currentList.map { buildMediaItem(it) }
            val index = currentList.indexOfFirst { it.id == updatedSong.id }.coerceAtLeast(0)
            mainScope.launch(Dispatchers.Main) {
                cancelCrossfade(snapToIncoming = false)
                val curPlayer = activePlayerRef
                curPlayer.setMediaItems(mediaItems, index, 0L)
                curPlayer.prepare()
                if (isCurrentlyPlaying) curPlayer.play()
            }
        }
    }

    fun release() {
        cancelCrossfade(snapToIncoming = false)
        flushListeningTime()
        abandonSystemAudioFocus()
        handler.removeCallbacks(positionTrackerRunnable)
        sleepTimer?.cancel()
        if (headsetReceiverRegistered && headsetReceiver != null) {
            try {
                context.applicationContext.unregisterReceiver(headsetReceiver)
                headsetReceiverRegistered = false
            } catch (_: Exception) {}
        }
        mainScope.launch(Dispatchers.Main) {
            try { playerA.release() } catch (_: Exception) {}
            try { playerB.release() } catch (_: Exception) {}
        }
        releaseAudioEffects()
        try { NativeAudioEngine.release() } catch (_: Exception) {}
        try { mediaController?.release() } catch (_: Exception) {}
    }

    companion object {
        @Volatile private var INSTANCE: PlaybackManager? = null

        fun getInstance(context: Context): PlaybackManager {
            return INSTANCE ?: synchronized(this) {
                val instance = PlaybackManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
