package com.example.ui.screens.nowplaying

import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.player.LyricLine
import com.example.player.LyricsManager
import com.example.ui.components.ArtworkThumbnail
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.RealtimeAudioVisualizer
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SongOptionsBottomSheet
import com.example.ui.components.VisualizerStyle
import com.example.ui.components.VisualizerStylePickerRow
import com.example.ui.navigation.sharedSongArt
import com.example.ui.navigation.sharedSongTitle
import com.example.ui.screens.lockscreen.LockscreenPlayerActivity
import com.example.ui.theme.Poweramp_Cyan
import com.example.ui.viewmodel.MusicViewModel
import com.example.util.AlbumArtHelper
import com.example.util.rememberSongPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    viewModel: MusicViewModel,
    onBackClick: () -> Unit,
    onNavigateToLyricsCreator: () -> Unit,
    onNavigateToEqualizer: () -> Unit = {}
) {
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val position by viewModel.currentPosition.collectAsState()
    val duration by viewModel.duration.collectAsState()
    val shuffleMode by viewModel.shuffleMode.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val sleepTimerLeft by viewModel.sleepTimerMillis.collectAsState()
    val eqEnabled by viewModel.equalizerEnabled.collectAsState()
    val audioSessionId by viewModel.audioSessionId.collectAsState()

    val context = LocalContext.current
    val currentView = LocalView.current
    val settingsManager = viewModel.settingsManager
    val keepScreenAwake by settingsManager.keepScreenOn.collectAsState()
    val dynamicThemeGlowEnabled by settingsManager.dynamicThemeFromAlbumArt.collectAsState()
    val visualizerEnabled by settingsManager.visualizerEnabled.collectAsState()
    val visualizerStyleId by settingsManager.visualizerStyle.collectAsState()
    val crossfadeSec by viewModel.crossfadeDurationSec.collectAsState()
    val isCrossfadeActive by viewModel.isCrossfadeActive.collectAsState()

    var showTimerDialog by remember { mutableStateOf(false) }
    var showSongOptionsSheet by remember { mutableStateOf(false) }
    var showInPlayerLyrics by remember { mutableStateOf(false) }
    var showVisualizerPicker by remember { mutableStateOf(false) }
    var totalDrag by remember { mutableFloatStateOf(0f) }

    DisposableEffect(keepScreenAwake) {
        if (keepScreenAwake) currentView.keepScreenOn = true
        onDispose { currentView.keepScreenOn = false }
    }

    if (currentSong == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyPlaceholder(
                title = "Nothing is playing",
                subtitle = "Pick a song from your library to start listening.",
                icon = Icons.Default.MusicNote,
                actionText = "Back to library",
                onActionClick = onBackClick
            )
        }
        return
    }

    val song = currentSong!!
    val rawPalette = rememberSongPalette(song, context)
    val effectiveAccent = if (dynamicThemeGlowEnabled) rawPalette.primary else Poweramp_Cyan
    val effectiveSecondary = if (dynamicThemeGlowEnabled) rawPalette.secondary else Color(0xFF818CF8)
    val effectiveDarkBg = if (dynamicThemeGlowEnabled) rawPalette.darkBackground else Color(0xFF060913)
    val effectiveTextMuted = if (dynamicThemeGlowEnabled) rawPalette.textSecondary else Color(0xFF94A3B8)

    val activeVizStyle = remember(visualizerStyleId) { VisualizerStyle.fromId(visualizerStyleId) }
    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.93f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "artworkScale"
    )
    val likeScale by animateFloatAsState(
        targetValue = if (song.isFavorite) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "likeBounce"
    )

    val progress = if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragSliderFraction by remember { mutableFloatStateOf(0f) }
    val currentDisplayFraction = if (isDraggingSlider) dragSliderFraction else progress
    val currentDisplayPosition = if (isDraggingSlider && duration > 0L) (dragSliderFraction * duration).toLong() else position

    // Synchronized lyrics
    var lyricsList by remember(song.id) { mutableStateOf<List<LyricLine>>(emptyList()) }
    LaunchedEffect(song.id) {
        val raw = LyricsManager.loadLyrics(context, song)
        lyricsList = if (!raw.isNullOrBlank()) {
            LyricsManager.parseLyrics(raw, duration)
        } else {
            emptyList()
        }
    }

    val activeLyricIndex = remember(lyricsList, position) {
        if (lyricsList.isEmpty()) -1
        else lyricsList.indexOfLast { it.timeMs <= position }
    }
    val currentLyricSnippet = if (activeLyricIndex in lyricsList.indices) lyricsList[activeLyricIndex].text else null

    val lyricsListState = rememberLazyListState()
    LaunchedEffect(activeLyricIndex, showInPlayerLyrics) {
        if (showInPlayerLyrics && activeLyricIndex >= 0 && activeLyricIndex < lyricsList.size) {
            lyricsListState.animateScrollToItem((activeLyricIndex - 2).coerceAtLeast(0))
        }
    }

    val artworkModel = remember(song.id) {
        AlbumArtHelper.getArtworkModel(context, song.id, song.title, song.artist, song.genre, song.path)
    }

    val safeArtist = song.artist.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) } ?: "Unknown Artist"
    val safeAlbum = song.album.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) } ?: "Soundbox Audio"
    val playIconTint = if (effectiveAccent.luminance() > 0.45f) Color(0xFF041423) else Color.White

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(effectiveDarkBg)
            .pointerInput(song.id) {
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        when {
                            totalDrag < -90f -> viewModel.skipNext()
                            totalDrag > 90f -> viewModel.skipPrevious()
                        }
                    }
                )
            }
    ) {
        // 1. CINEMATIC AMBIENT ARTWORK BACKDROP
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(artworkModel)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (dynamicThemeGlowEnabled) 0.50f else 0.24f }
                .blur(radius = 70.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            effectiveDarkBg.copy(alpha = 0.58f),
                            effectiveDarkBg.copy(alpha = 0.78f),
                            Color(0xFF050812).copy(alpha = 0.96f)
                        )
                    )
                )
        )

        // Glowing top radial aura harmonized with album art
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            effectiveAccent.copy(alpha = 0.34f),
                            effectiveSecondary.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        radius = 1050f
                    )
                )
        )

        // 2. FLAGSHIP GLASS FOREGROUND
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // TOP HEADER PILL BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PlayerGlassCircleButton(
                    onClick = onBackClick,
                    icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Close player",
                    iconSize = 24
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x28FFFFFF),
                            border = BorderStroke(0.75.dp, Color(0x40E0F2FE))
                        ) {
                            Text(
                                text = if (isPlaying) "PLAYING NOW" else "PAUSED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    fontSize = 9.5.sp
                                ),
                                color = effectiveAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        if (crossfadeSec > 0) {
                            Surface(
                                shape = CircleShape,
                                color = if (isCrossfadeActive) effectiveAccent.copy(alpha = 0.30f) else Color(0x22FFFFFF),
                                border = BorderStroke(
                                    0.75.dp,
                                    if (isCrossfadeActive) effectiveAccent.copy(alpha = 0.8f) else Color(0x30E0F2FE)
                                )
                            ) {
                                Text(
                                    text = if (isCrossfadeActive) "BLENDING ${crossfadeSec}S" else "FADE ${crossfadeSec}S",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp
                                    ),
                                    color = if (isCrossfadeActive) Color.White else effectiveTextMuted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = safeAlbum,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = effectiveTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                PlayerGlassCircleButton(
                    onClick = {
                        val lockIntent = Intent(context, LockscreenPlayerActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        context.startActivity(lockIntent)
                    },
                    icon = Icons.Default.LockClock,
                    contentDescription = "Lock screen player",
                    iconSize = 19
                )
            }

            // CENTER STAGE: GLASS ARTWORK + VISUALIZER OR FULL LIVE LYRICS
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = showInPlayerLyrics,
                    transitionSpec = {
                        (fadeIn(tween(280)) + scaleIn(initialScale = 0.96f)) togetherWith
                            (fadeOut(tween(220)) + scaleOut(targetScale = 0.96f))
                    },
                    label = "FlagshipStage"
                ) { isLyricsShowing ->
                    if (isLyricsShowing) {
                        // FULL GLASS KARAOKE LYRICS STAGE
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 8.dp)
                                .clip(RoundedCornerShape(30.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x2BFFFFFF), Color(0x14FFFFFF))
                                    )
                                )
                                .border(0.95.dp, Color(0x40E0F2FE), RoundedCornerShape(30.dp))
                        ) {
                            if (lyricsList.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(effectiveAccent.copy(alpha = 0.20f))
                                            .border(1.dp, effectiveAccent.copy(alpha = 0.5f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Lyrics,
                                            contentDescription = null,
                                            tint = effectiveAccent,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "No lyrics added yet",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Add or sync lyrics so they follow the beat here.",
                                        color = effectiveTextMuted,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Button(
                                        onClick = onNavigateToLyricsCreator,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = effectiveAccent),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = playIconTint, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Open Lyrics Studio", color = playIconTint, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Live lyrics",
                                            color = effectiveAccent,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Surface(
                                            onClick = onNavigateToLyricsCreator,
                                            shape = CircleShape,
                                            color = Color(0x24FFFFFF),
                                            border = BorderStroke(0.7.dp, Color(0x38E0F2FE))
                                        ) {
                                            Text(
                                                text = "Edit",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                    LazyColumn(
                                        state = lyricsListState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp),
                                        contentPadding = PaddingValues(bottom = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        itemsIndexed(lyricsList) { idx, line ->
                                            val isActive = idx == activeLyricIndex
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = if (isActive) effectiveAccent.copy(alpha = 0.22f) else Color.Transparent,
                                                border = if (isActive) BorderStroke(0.9.dp, effectiveAccent.copy(alpha = 0.55f)) else null,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { viewModel.seekTo(line.timeMs) }
                                            ) {
                                                Text(
                                                    text = line.text,
                                                    color = if (isActive) Color.White else Color.White.copy(alpha = 0.50f),
                                                    fontSize = if (isActive) 21.sp else 16.sp,
                                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                                                    textAlign = TextAlign.Center,
                                                    lineHeight = if (isActive) 28.sp else 22.sp,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // NEW FLAGSHIP GLASS ALBUM ART SHOWCASE + INTEGRATED VISUALIZER
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            // Floating Glass Pedestal holding luminous Album Art
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(vertical = 4.dp)
                            ) {
                                // Subtle ambient glow orb behind artwork
                                Box(
                                    modifier = Modifier
                                        .size(292.dp)
                                        .scale(artworkScale)
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    effectiveAccent.copy(alpha = if (isPlaying) 0.42f else 0.18f),
                                                    effectiveSecondary.copy(alpha = if (isPlaying) 0.20f else 0.08f),
                                                    Color.Transparent
                                                )
                                            ),
                                            CircleShape
                                        )
                                )

                                // Frosted Glass Artwork Frame
                                Box(
                                    modifier = Modifier
                                        .size(264.dp)
                                        .scale(artworkScale)
                                        .shadow(
                                            elevation = if (isPlaying) 26.dp else 12.dp,
                                            shape = RoundedCornerShape(32.dp),
                                            ambientColor = effectiveAccent,
                                            spotColor = effectiveAccent
                                        )
                                        .clip(RoundedCornerShape(32.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0x36FFFFFF), Color(0x14FFFFFF))
                                            )
                                        )
                                        .border(1.2.dp, Color(0x52E0F2FE), RoundedCornerShape(32.dp))
                                        .padding(7.dp)
                                        .clip(RoundedCornerShape(26.dp))
                                        .sharedSongArt(song.id)
                                        .clickable { showInPlayerLyrics = true }
                                ) {
                                    ArtworkThumbnail(
                                        songId = song.id,
                                        title = song.title,
                                        artist = safeArtist,
                                        genre = song.genre,
                                        path = song.path,
                                        size = 250f,
                                        isCircle = false,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            // Integrated Live Visualizer (5 selectable styles)
                            AnimatedVisibility(
                                visible = visualizerEnabled,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                RealtimeAudioVisualizer(
                                    audioSessionId = audioSessionId,
                                    isPlaying = isPlaying,
                                    barCount = 30,
                                    visualizerHeight = 62.dp,
                                    accentColor = effectiveAccent,
                                    secondaryColor = effectiveSecondary,
                                    showStyleControls = false,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Soft frosted live lyric preview pill
                            Surface(
                                onClick = { showInPlayerLyrics = true },
                                shape = CircleShape,
                                color = Color(0x22FFFFFF),
                                border = BorderStroke(0.75.dp, Color(0x36E0F2FE)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("in_player_lyric_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Lyrics,
                                        contentDescription = null,
                                        tint = effectiveAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = currentLyricSnippet ?: "Tap for synced lyrics",
                                        color = if (currentLyricSnippet != null) Color.White else effectiveTextMuted,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = effectiveTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expandable 5-Visualizer Pill Picker
            AnimatedVisibility(
                visible = showVisualizerPicker,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clip(CircleShape)
                        .background(Color(0x24FFFFFF))
                        .border(0.75.dp, Color(0x36E0F2FE), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    VisualizerStylePickerRow(
                        selectedStyle = activeVizStyle,
                        accentColor = effectiveAccent,
                        showOffOption = true,
                        isEnabled = visualizerEnabled,
                        onOffClick = { settingsManager.setVisualizerEnabled(false) },
                        onStyleSelected = { style ->
                            settingsManager.setVisualizerEnabled(true)
                            settingsManager.setVisualizerMode("MANUAL")
                            settingsManager.setVisualizerStyle(style.id)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // SONG TITLE + ARTIST + PROMINENT "LIKE" BUTTON (ThumbUp, zero heart!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cleanSongTitle(song.title),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.sharedSongTitle(song.id)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = safeArtist,
                        color = effectiveTextMuted,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Clear, unmistakable LIKE pill button
                Surface(
                    onClick = { viewModel.toggleFavorite(song) },
                    shape = CircleShape,
                    color = if (song.isFavorite) effectiveAccent.copy(alpha = 0.28f) else Color(0x22FFFFFF),
                    border = BorderStroke(
                        1.dp,
                        if (song.isFavorite) effectiveAccent.copy(alpha = 0.85f) else Color(0x38E0F2FE)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .scale(likeScale)
                        .testTag("nowplaying_like_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (song.isFavorite) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = if (song.isFavorite) "Unlike song" else "Like song",
                            tint = if (song.isFavorite) Color.White else Color.White.copy(alpha = 0.86f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (song.isFavorite) "Liked" else "Like",
                            color = if (song.isFavorite) Color.White else Color.White.copy(alpha = 0.90f),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // PROGRESS SLIDER & TIMESTAMPS
            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = currentDisplayFraction,
                    onValueChange = { frac ->
                        isDraggingSlider = true
                        dragSliderFraction = frac
                    },
                    onValueChangeFinished = {
                        if (duration > 0L) {
                            viewModel.seekTo((dragSliderFraction * duration).toLong())
                        }
                        isDraggingSlider = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = effectiveAccent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nowplaying_slider")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDuration(currentDisplayPosition),
                        color = effectiveTextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (eqEnabled) {
                        Text(
                            text = "EQ ON",
                            color = effectiveAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Text(
                        text = formatDuration(duration),
                        color = effectiveTextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // FLAGSHIP FROSTED GLASS CONTROL DECK (Pill capsule with rounded ic_sb_* controls)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0x28FFFFFF), Color(0x16FFFFFF), Color(0x28FFFFFF))
                        )
                    )
                    .border(1.dp, Color(0x42E0F2FE), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Shuffle
                    IconButton(
                        onClick = { viewModel.setShuffleMode(!shuffleMode) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (shuffleMode) effectiveAccent.copy(alpha = 0.24f) else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (shuffleMode) effectiveAccent else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Previous
                    Surface(
                        onClick = { viewModel.skipPrevious() },
                        shape = CircleShape,
                        color = Color(0x26FFFFFF),
                        border = BorderStroke(0.8.dp, Color(0x36E0F2FE)),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("nowplaying_prev_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_sb_skip_prev),
                                contentDescription = "Previous song",
                                modifier = Modifier.size(26.dp),
                                tint = Color.White
                            )
                        }
                    }

                    // Dominant Glowing Play / Pause Pill
                    Surface(
                        onClick = { viewModel.playPause() },
                        shape = CircleShape,
                        color = effectiveAccent,
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .size(72.dp)
                            .border(1.2.dp, Color(0x80FFFFFF), CircleShape)
                            .testTag("nowplaying_play_pause_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(effectiveAccent, effectiveSecondary)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (isPlaying) R.drawable.ic_sb_pause else R.drawable.ic_sb_play
                                ),
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(34.dp),
                                tint = playIconTint
                            )
                        }
                    }

                    // Next
                    Surface(
                        onClick = { viewModel.skipNext() },
                        shape = CircleShape,
                        color = Color(0x26FFFFFF),
                        border = BorderStroke(0.8.dp, Color(0x36E0F2FE)),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("nowplaying_next_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_sb_skip_next),
                                contentDescription = "Next song",
                                modifier = Modifier.size(26.dp),
                                tint = Color.White
                            )
                        }
                    }

                    // Repeat
                    IconButton(
                        onClick = {
                            val next = when (repeatMode) {
                                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                else -> Player.REPEAT_MODE_OFF
                            }
                            viewModel.setRepeatMode(next)
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (repeatMode != Player.REPEAT_MODE_OFF) effectiveAccent.copy(alpha = 0.24f) else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                contentDescription = "Repeat",
                                tint = if (repeatMode != Player.REPEAT_MODE_OFF) effectiveAccent else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // COMPACT SECONDARY UTILITY PILLS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerUtilityPill(
                    icon = if (showInPlayerLyrics) Icons.Default.Album else Icons.Default.Lyrics,
                    label = if (showInPlayerLyrics) "Cover" else "Lyrics",
                    active = showInPlayerLyrics,
                    accentColor = effectiveAccent,
                    onClick = { showInPlayerLyrics = !showInPlayerLyrics },
                    modifier = Modifier.testTag("toggle_lyrics_display_button")
                )
                PlayerUtilityPill(
                    icon = activeVizStyle.icon,
                    label = "Visuals",
                    active = showVisualizerPicker || visualizerEnabled,
                    accentColor = effectiveAccent,
                    onClick = { showVisualizerPicker = !showVisualizerPicker },
                    modifier = Modifier.testTag("toggle_visualizer_picker_button")
                )
                PlayerUtilityPill(
                    icon = Icons.Default.Equalizer,
                    label = "EQ",
                    active = eqEnabled,
                    accentColor = effectiveAccent,
                    onClick = onNavigateToEqualizer
                )
                PlayerUtilityPill(
                    icon = Icons.Default.Timer,
                    label = if (sleepTimerLeft > 0) "${(sleepTimerLeft / 60_000L).coerceAtLeast(1)}m" else "Timer",
                    active = sleepTimerLeft > 0,
                    accentColor = effectiveAccent,
                    onClick = { showTimerDialog = true }
                )
                PlayerUtilityPill(
                    icon = Icons.Default.MoreHoriz,
                    label = "More",
                    active = false,
                    accentColor = effectiveAccent,
                    onClick = { showSongOptionsSheet = true }
                )
            }
        }
    }

    if (showTimerDialog) {
        SleepTimerDialog(viewModel = viewModel, onDismiss = { showTimerDialog = false })
    }

    if (showSongOptionsSheet) {
        SongOptionsBottomSheet(
            song = song,
            viewModel = viewModel,
            onDismiss = { showSongOptionsSheet = false },
            onNavigateToLyrics = onNavigateToLyricsCreator
        )
    }
}

@Composable
private fun PlayerGlassCircleButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    iconSize: Int = 20
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0x28FFFFFF),
        border = BorderStroke(0.8.dp, Color(0x3EE0F2FE)),
        modifier = Modifier.size(46.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(iconSize.dp)
            )
        }
    }
}

@Composable
private fun PlayerUtilityPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (active) accentColor.copy(alpha = 0.24f) else Color(0x1EFFFFFF))
                .border(
                    0.75.dp,
                    if (active) accentColor.copy(alpha = 0.65f) else Color(0x2AE0F2FE),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accentColor else Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (active) accentColor else Color.White.copy(alpha = 0.70f),
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

private fun cleanSongTitle(raw: String): String {
    var cleaned = raw
    if (cleaned.endsWith(".mp3", ignoreCase = true) ||
        cleaned.endsWith(".m4a", ignoreCase = true) ||
        cleaned.endsWith(".flac", ignoreCase = true)
    ) {
        cleaned = cleaned.substringBeforeLast(".")
    }
    cleaned = cleaned.replace("_", " ")
    cleaned = cleaned.replace(Regex("(?i)\\s*-\\s*official\\s*lyrics?"), "")
    cleaned = cleaned.replace(Regex("(?i)\\s*\\(official\\s*audio\\)"), "")
    cleaned = cleaned.replace(Regex("(?i)\\s*\\(official\\s*video\\)"), "")
    cleaned = cleaned.replace(Regex("(?i)\\s*\\[official\\s*video\\]"), "")
    cleaned = cleaned.replace(Regex("\\s+"), " ").trim()
    return cleaned.ifEmpty { raw }
}
