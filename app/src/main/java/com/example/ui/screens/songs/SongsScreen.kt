package com.example.ui.screens.songs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Song
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPillButton
import com.example.ui.components.GlassPillChip
import com.example.ui.components.SongOptionsBottomSheet
import com.example.ui.components.TrackRow
import com.example.ui.theme.SoundboxButtonShapes
import com.example.ui.theme.SoundboxTheme
import com.example.ui.viewmodel.MusicViewModel

@Composable
fun SongsScreen(
    viewModel: MusicViewModel,
    onSongSelected: (Song) -> Unit = {}
) {
    val colors = SoundboxTheme.colors
    val allSongs by viewModel.allSongs.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()

    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    val totalMinutes = remember(allSongs) {
        (allSongs.sumOf { it.duration } / 60_000L).coerceAtLeast(0L)
    }
    val totalDurationLabel = remember(totalMinutes) {
        if (totalMinutes >= 60L) {
            val h = totalMinutes / 60L
            val m = totalMinutes % 60L
            if (m == 0L) "${h}h" else "${h}h ${m}m"
        } else {
            "${totalMinutes} min"
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        if (allSongs.isEmpty()) {
            if (isScanning) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = colors.accentCyan, strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Scanning your music library…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                EmptyPlaceholder(
                    title = "No songs found yet",
                    subtitle = "Scan your phone storage to bring all your music into Soundbox.",
                    icon = Icons.Default.MusicNote,
                    actionText = "Scan Storage",
                    onActionClick = { viewModel.scanStorage() }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 112.dp)
            ) {
                // Premium Glassmorphic Hero Control Card
                item(key = "songs_hero_header") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        shape = SoundboxButtonShapes.GlassCardLarge,
                        elevated = true,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Your Songs",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.2).sp
                                        ),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${allSongs.size} songs • $totalDurationLabel",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp
                                        ),
                                        color = colors.textSecondary
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box {
                                        GlassIconButton(
                                            onClick = { showSortMenu = true },
                                            active = showSortMenu,
                                            modifier = Modifier.testTag("songs_sort_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Sort,
                                                contentDescription = "Sort songs",
                                                tint = colors.accentCyan,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }

                                        DropdownMenu(
                                            expanded = showSortMenu,
                                            onDismissRequest = { showSortMenu = false },
                                            shape = RoundedCornerShape(20.dp),
                                            containerColor = colors.dialogBackground,
                                            modifier = Modifier
                                                .border(0.9.dp, colors.glassBorder, RoundedCornerShape(20.dp))
                                                .widthIn(min = 220.dp, max = 280.dp)
                                        ) {
                                            MusicViewModel.SortOrder.values().forEach { order ->
                                                val isSelected = sortOrder == order
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = order.displayName,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                            ),
                                                            color = if (isSelected) colors.accentCyan else colors.textPrimary
                                                        )
                                                    },
                                                    trailingIcon = if (isSelected) {
                                                        {
                                                            Icon(
                                                                Icons.Default.Check,
                                                                contentDescription = null,
                                                                tint = colors.accentCyan,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    } else null,
                                                    onClick = {
                                                        viewModel.setSortOrder(order)
                                                        showSortMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    GlassIconButton(
                                        onClick = { if (!isScanning) viewModel.scanStorage() },
                                        modifier = Modifier.testTag("songs_rescan_button")
                                    ) {
                                        if (isScanning) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                color = colors.accentCyan,
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.Refresh,
                                                contentDescription = "Refresh music library",
                                                tint = colors.textPrimary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            GlassPillChip(
                                label = sortOrder.displayName,
                                selected = true,
                                onClick = { showSortMenu = true },
                                leadingIcon = Icons.Default.SwapVert
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Primary pill Play all button
                                GlassPillButton(
                                    text = "Play all",
                                    onClick = {
                                        viewModel.playSong(allSongs.first(), allSongs)
                                    },
                                    icon = Icons.Default.PlayArrow,
                                    filled = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("songs_play_all_button")
                                )

                                // Secondary frosted pill Shuffle button
                                GlassPillButton(
                                    text = "Shuffle",
                                    onClick = {
                                        val shuffled = allSongs.shuffled()
                                        viewModel.playSong(shuffled.first(), shuffled)
                                    },
                                    icon = Icons.Default.Shuffle,
                                    filled = false,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("songs_shuffle_button")
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                items(
                    items = allSongs,
                    key = { it.id }
                ) { song ->
                    val isCurrent = currentSong?.id == song.id
                    TrackRow(
                        song = song,
                        isPlaying = isCurrent && isPlaying,
                        onClick = {
                            viewModel.playSong(song, allSongs)
                            onSongSelected(song)
                        },
                        onFavoriteToggle = { viewModel.toggleFavorite(song) },
                        onMenuClick = { selectedSongForMenu = song }
                    )
                }
            }
        }
    }

    if (selectedSongForMenu != null) {
        SongOptionsBottomSheet(
            song = selectedSongForMenu!!,
            viewModel = viewModel,
            onDismiss = { selectedSongForMenu = null }
        )
    }
}
