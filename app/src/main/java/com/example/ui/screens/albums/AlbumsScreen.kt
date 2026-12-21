package com.example.ui.screens.albums

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Song
import com.example.ui.components.ArtworkThumbnail
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillButton
import com.example.ui.components.SongOptionsBottomSheet
import com.example.ui.components.TrackRow
import com.example.ui.theme.SoundboxButtonShapes
import com.example.ui.theme.SoundboxTheme
import com.example.ui.viewmodel.MusicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumsScreen(
    viewModel: MusicViewModel,
    onSongSelected: (Song) -> Unit
) {
    val albumMap by viewModel.albumList.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val colors = SoundboxTheme.colors

    var selectedAlbum by remember { mutableStateOf<String?>(null) }
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    val albumSongs = selectedAlbum?.let { albumMap[it] } ?: emptyList()

    Box(modifier = Modifier.fillMaxSize()) {
        if (albumMap.isEmpty()) {
            if (isScanning) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentCyan)
                }
            } else {
                EmptyPlaceholder(
                    title = "No albums found",
                    subtitle = "Albums will show up after scanning your music.",
                    icon = Icons.Default.Album,
                    actionText = "Scan Now",
                    onActionClick = { viewModel.scanStorage() }
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(albumMap.keys.toList()) { albumName ->
                    val songsInAlbum = albumMap[albumName] ?: emptyList()
                    val firstSong = songsInAlbum.firstOrNull()
                    val artistName = firstSong?.artist?.takeIf {
                        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                    } ?: "Unknown Artist"
                    val trackCount = songsInAlbum.size

                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = SoundboxButtonShapes.GlassCard,
                        onClick = { selectedAlbum = albumName },
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(16.dp))
                            ) {
                                ArtworkThumbnail(
                                    songId = firstSong?.id,
                                    title = albumName,
                                    artist = artistName,
                                    genre = firstSong?.genre ?: "",
                                    path = firstSong?.path ?: "",
                                    isCircle = false,
                                    modifier = Modifier.fillMaxSize(),
                                    size = 160f
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.36f))
                                            )
                                        )
                                )
                                Surface(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                                    shape = CircleShape,
                                    color = Color(0x88060913),
                                    border = androidx.compose.foundation.BorderStroke(0.6.dp, Color(0x40E0F2FE))
                                ) {
                                    Text(
                                        text = if (trackCount == 1) "1 song" else "$trackCount songs",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(colors.accentCyan, colors.accentIndigo))
                                        )
                                        .border(0.8.dp, Color(0x66FFFFFF), CircleShape)
                                        .clickable {
                                            if (songsInAlbum.isNotEmpty()) {
                                                viewModel.playSong(songsInAlbum.first(), songsInAlbum)
                                                onSongSelected(songsInAlbum.first())
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_sb_play),
                                        contentDescription = "Play album",
                                        tint = if (colors.isDark) Color(0xFF041423) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = albumName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp
                                ),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = artistName,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (selectedAlbum != null) {
            val firstSong = albumSongs.firstOrNull()
            ModalBottomSheet(
                onDismissRequest = { selectedAlbum = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.dialogBackground,
                shape = SoundboxButtonShapes.GlassSheet
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkThumbnail(
                            songId = firstSong?.id,
                            title = selectedAlbum!!,
                            artist = firstSong?.artist ?: "",
                            genre = firstSong?.genre ?: "",
                            path = firstSong?.path ?: "",
                            size = 72f
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedAlbum!!,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sheetArtist = firstSong?.artist?.takeIf {
                                it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                            } ?: "Unknown Artist"
                            Text(
                                text = "$sheetArtist • ${albumSongs.size} songs",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPillButton(
                            text = "Play all",
                            icon = Icons.Default.PlayArrow,
                            onClick = {
                                if (albumSongs.isNotEmpty()) {
                                    viewModel.playSong(albumSongs.first(), albumSongs)
                                    selectedAlbum = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GlassPillButton(
                            text = "Shuffle",
                            icon = Icons.Default.Shuffle,
                            filled = false,
                            onClick = {
                                if (albumSongs.isNotEmpty()) {
                                    val shuffled = albumSongs.shuffled()
                                    viewModel.playSong(shuffled.first(), shuffled)
                                    selectedAlbum = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                        items(albumSongs) { song ->
                            TrackRow(
                                song = song,
                                isPlaying = currentSong?.id == song.id,
                                onClick = {
                                    viewModel.playSong(song, albumSongs)
                                    onSongSelected(song)
                                    selectedAlbum = null
                                },
                                onFavoriteToggle = { viewModel.toggleFavorite(song) },
                                onMenuClick = { selectedSongForMenu = song }
                            )
                        }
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
}
