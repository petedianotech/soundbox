package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.Song
import com.example.ui.navigation.sharedSongArt
import com.example.ui.navigation.sharedSongTitle
import com.example.ui.theme.SoundboxButtonShapes
import com.example.ui.theme.SoundboxTheme
import com.example.util.AlbumArtHelper

private fun formatDurationCompact(durationMs: Long): String {
    if (durationMs <= 0L) return ""
    val totalSec = durationMs / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

@Composable
fun SongImagePlaceholder(
    title: String,
    modifier: Modifier = Modifier,
    size: Float = 48f,
    artist: String = "",
    genre: String = "",
    songId: String? = null
) {
    val context = LocalContext.current
    val cornerRadius = when {
        size >= 140f -> 20.dp
        size >= 72f -> 14.dp
        else -> 12.dp
    }
    val shape = RoundedCornerShape(cornerRadius)
    val fallbackArtResId = remember(title, artist, genre, songId) {
        AlbumArtHelper.getAlbumArtResId(title, artist, genre, songId, context)
    }

    Surface(
        modifier = modifier
            .size(size.dp)
            .clip(shape)
            .border(
                width = 0.75.dp,
                color = Color(0x38E0F2FE),
                shape = shape
            ),
        color = Color(0xFF0A1120),
        shape = shape
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = fallbackArtResId),
                contentDescription = "Album art for $title",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f))
                        )
                    )
            )
        }
    }
}

@Composable
fun ArtworkThumbnail(
    songId: String?,
    title: String,
    modifier: Modifier = Modifier,
    size: Float = 48f,
    isCircle: Boolean = false,
    artist: String = "",
    genre: String = "",
    path: String = ""
) {
    val context = LocalContext.current
    val artworkModel = remember(songId, title, artist, genre, path) {
        AlbumArtHelper.getArtworkModel(context, songId, title, artist, genre, path)
    }

    val cornerRadius = when {
        size >= 140f -> 20.dp
        size >= 72f -> 14.dp
        else -> 12.dp
    }
    val shape = if (isCircle) CircleShape else RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier
            .size(size.dp)
            .clip(shape)
            .border(
                width = 0.75.dp,
                color = Color(0x38E0F2FE),
                shape = shape
            ),
        shape = shape,
        color = Color(0xFF0A1120)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            SubcomposeAsyncImage(
                model = artworkModel,
                contentDescription = "Song artwork",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                loading = {
                    SongImagePlaceholder(
                        title = title,
                        artist = artist,
                        genre = genre,
                        songId = songId,
                        modifier = Modifier.fillMaxSize(),
                        size = size
                    )
                },
                error = {
                    SongImagePlaceholder(
                        title = title,
                        artist = artist,
                        genre = genre,
                        songId = songId,
                        modifier = Modifier.fillMaxSize(),
                        size = size
                    )
                }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f))
                        )
                    )
            )
        }
    }
}

@Composable
private fun ActiveEqBars(
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "eqBars")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(580, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eqPulse"
    )
    Row(
        modifier = modifier.height(12.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            Modifier
                .width(2.5.dp)
                .height((4 + 7 * pulse).dp)
                .background(primaryColor, CircleShape)
        )
        Box(
            Modifier
                .width(2.5.dp)
                .height((4 + 8 * (1.25f - pulse).coerceIn(0f, 1f)).dp)
                .background(secondaryColor, CircleShape)
        )
        Box(
            Modifier
                .width(2.5.dp)
                .height((3 + 7 * pulse).dp)
                .background(primaryColor, CircleShape)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    song: Song,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    extraInfo: String? = null
) {
    val colors = SoundboxTheme.colors
    val rowShape = RoundedCornerShape(18.dp)
    val rowBg = when {
        isSelected -> Brush.horizontalGradient(
            listOf(colors.accentCyan.copy(alpha = 0.24f), colors.accentIndigo.copy(alpha = 0.14f))
        )
        isPlaying -> Brush.horizontalGradient(
            listOf(colors.accentCyan.copy(alpha = 0.18f), colors.accentIndigo.copy(alpha = 0.12f))
        )
        else -> Brush.horizontalGradient(
            if (colors.isDark) listOf(Color(0x14FFFFFF), Color(0x0AFFFFFF))
            else listOf(Color(0x88FFFFFF), Color(0x55FFFFFF))
        )
    }
    val borderColor = when {
        isSelected || isPlaying -> colors.accentCyan.copy(alpha = 0.55f)
        else -> colors.glassBorder.copy(alpha = if (colors.isDark) 0.28f else 0.55f)
    }

    val safeArtist = song.artist.takeIf {
        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
    } ?: "Unknown Artist"
    val safeAlbum = song.album.takeIf {
        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
    }
    val durationLabel = remember(song.duration) { formatDurationCompact(song.duration) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(rowShape)
            .background(rowBg, rowShape)
            .border(0.8.dp, borderColor, rowShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                ArtworkThumbnail(
                    songId = song.id,
                    title = song.title,
                    artist = safeArtist,
                    genre = song.genre,
                    path = song.path,
                    size = 50f,
                    modifier = Modifier.sharedSongArt(song.id)
                )
                if (isPlaying) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center
                    ) {
                        ActiveEqBars(
                            primaryColor = colors.accentCyan,
                            secondaryColor = colors.accentViolet
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = 15.sp,
                        letterSpacing = 0.1.sp
                    ),
                    color = if (isPlaying) colors.accentCyan else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedSongTitle(song.id)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val subtitleText = when {
                        !extraInfo.isNullOrEmpty() -> "$safeArtist • $extraInfo"
                        !safeAlbum.isNullOrBlank() -> "$safeArtist • $safeAlbum"
                        else -> safeArtist
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (durationLabel.isNotEmpty()) {
                        Text(
                            text = "• $durationLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = colors.textMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            // 48dp accessible circular pill hit targets
            IconButton(
                onClick = onFavoriteToggle,
                modifier = Modifier.size(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (song.isFavorite) colors.accentCyan.copy(alpha = 0.18f) else Color.Transparent
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (song.isFavorite) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = if (song.isFavorite) "Unlike song" else "Like song",
                        tint = if (song.isFavorite) colors.accentCyan else colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Song options",
                    tint = colors.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MiniPlayer(
    currentSong: Song?,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier,
    onSkipPrevious: (() -> Unit)? = null,
    onFavoriteToggle: (() -> Unit)? = null,
    isFavorite: Boolean = false,
    progress: Float = 0f,
    onSeekProgress: ((Float) -> Unit)? = null
) {
    AnimatedVisibility(
        visible = currentSong != null,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier
    ) {
        currentSong?.let { song ->
            val colors = SoundboxTheme.colors
            var offsetX by remember { mutableFloatStateOf(0f) }
            val swipeThreshold = 110f
            val capsuleShape = RoundedCornerShape(26.dp)

            val glassFill = Brush.verticalGradient(
                if (colors.isDark) {
                    listOf(Color(0xFF141E38), Color(0xFF0C1326))
                } else {
                    listOf(Color(0xFFFFFFFF), Color(0xFFF0F5FD))
                }
            )
            val borderBrush = Brush.linearGradient(
                listOf(
                    if (colors.isDark) Color(0x66E0F2FE) else Color(0xCCFFFFFF),
                    colors.accentCyan.copy(alpha = if (colors.isDark) 0.38f else 0.30f),
                    colors.accentIndigo.copy(alpha = 0.25f)
                )
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .offset { IntOffset(offsetX.toInt(), 0) }
                    .pointerInput(song.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (offsetX > swipeThreshold) {
                                    onSkipPrevious?.invoke()
                                } else if (offsetX < -swipeThreshold) {
                                    onSkipNext()
                                }
                                offsetX = 0f
                            },
                            onDragCancel = { offsetX = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                offsetX = (offsetX + dragAmount).coerceIn(-220f, 220f)
                            }
                        )
                    }
                    .clip(capsuleShape)
                    .background(glassFill, capsuleShape)
                    .border(1.dp, borderBrush, capsuleShape)
                    .clickable { onOpenNowPlaying() },
                shape = capsuleShape,
                color = if (colors.isDark) Color(0xFF0F1830) else Color(0xFFF8FAFF),
                shadowElevation = if (colors.isDark) 14.dp else 10.dp
            ) {
                Box(modifier = Modifier.background(glassFill)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .sharedSongArt(song.id)
                        ) {
                            ArtworkThumbnail(
                                songId = song.id,
                                title = song.title,
                                artist = song.artist,
                                genre = song.genre,
                                path = song.path,
                                size = 48f,
                                isCircle = true
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.1.sp
                                    ),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .sharedSongTitle(song.id)
                                )
                                if (isPlaying) {
                                    ActiveEqBars(
                                        primaryColor = colors.accentCyan,
                                        secondaryColor = colors.accentIndigo
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val displayArtist = song.artist.takeIf {
                                it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                            } ?: "Unknown Artist"
                            Text(
                                text = displayArtist,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (onSkipPrevious != null) {
                            GlassIconButton(
                                onClick = onSkipPrevious,
                                visualSize = 36.dp
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_sb_skip_prev),
                                    contentDescription = "Previous song",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Primary circular pill play/pause control
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onPlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(colors.accentCyan, colors.accentIndigo)
                                        ),
                                        CircleShape
                                    )
                                    .border(0.8.dp, Color(0x66FFFFFF), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (isPlaying) R.drawable.ic_sb_pause else R.drawable.ic_sb_play
                                    ),
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = if (colors.isDark) Color(0xFF041423) else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        GlassIconButton(
                            onClick = onSkipNext,
                            visualSize = 36.dp
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_sb_skip_next),
                                contentDescription = "Next song",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Slim luminous interactive progress bar along bottom inside pill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 6.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.borderSubtle)
                            .pointerInput(onSeekProgress) {
                                if (onSeekProgress != null) {
                                    detectTapGestures { offset ->
                                        onSeekProgress((offset.x / size.width.toFloat()).coerceIn(0f, 1f))
                                    }
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(colors.accentCyan, colors.accentViolet)
                                    )
                                )
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
fun EmptyPlaceholder(
    title: String,
    subtitle: String,
    icon: ImageVector,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val colors = SoundboxTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        GlassCard(
            shape = CircleShape,
            elevated = true,
            accentTint = colors.accentCyan,
            modifier = Modifier.size(88.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = colors.accentCyan
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionText != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(24.dp))
            GlassPillButton(
                text = actionText,
                onClick = onActionClick,
                filled = true
            )
        }
    }
}

@Composable
fun StarRatingBar(
    rating: Int,
    onRatingChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxStars: Int = 5,
    starSize: Int = 28,
    activeColor: Color = Color(0xFF38BDF8),
    inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
    readOnly: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        for (i in 1..maxStars) {
            val isFilled = i <= rating
            val icon = if (isFilled) Icons.Default.Star else Icons.Default.StarOutline
            val tint = if (isFilled) activeColor else inactiveColor
            IconButton(
                onClick = {
                    if (!readOnly) {
                        onRatingChanged(if (rating == i) 0 else i)
                    }
                },
                enabled = !readOnly,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "$i Star${if (i > 1) "s" else ""}",
                    tint = tint,
                    modifier = Modifier.size(starSize.dp)
                )
            }
        }
    }
}
