package com.example.ui.screens.artists

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
fun ArtistsScreen(
    viewModel: MusicViewModel,
    onSongSelected: (Song) -> Unit
) {
    val colors = SoundboxTheme.colors
    val artistMap by viewModel.artistList.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()

    var selectedArtist by remember { mutableStateOf<String?>(null) }
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    val artistSongs = selectedArtist?.let { artistMap[it] } ?: emptyList()

    Box(modifier = Modifier.fillMaxSize()) {
        if (artistMap.isEmpty()) {
            if (isScanning) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentCyan)
                }
            } else {
                EmptyPlaceholder(
                    title = "No artists found",
                    subtitle = "Artists will appear after scanning your local music files.",
                    icon = Icons.Default.Person,
                    actionText = "Scan Storage",
                    onActionClick = { viewModel.scanStorage() }
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(artistMap.keys.toList()) { artistName ->
                    val songsInArtist = artistMap[artistName] ?: emptyList()
                    val firstSong = songsInArtist.firstOrNull()
                    val cleanName = artistName.takeIf {
                        it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                    } ?: "Unknown Artist"

                    GlassCard(
                        onClick = { selectedArtist = artistName },
                        shape = SoundboxButtonShapes.GlassCard,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ArtworkThumbnail(
                                songId = firstSong?.id,
                                title = cleanName,
                                artist = cleanName,
                                genre = firstSong?.genre ?: "",
                                path = firstSong?.path ?: "",
                                modifier = Modifier.size(84.dp),
                                size = 84f,
                                isCircle = true
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = cleanName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                ),
                                color = colors.textPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (songsInArtist.size == 1) "1 song" else "${songsInArtist.size} songs",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (selectedArtist != null) {
            val cleanTitle = selectedArtist!!.takeIf {
                it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
            } ?: "Unknown Artist"
            ModalBottomSheet(
                onDismissRequest = { selectedArtist = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.dialogBackground,
                shape = SoundboxButtonShapes.GlassSheet
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val firstSong = artistSongs.firstOrNull()
                        ArtworkThumbnail(
                            songId = firstSong?.id,
                            title = cleanTitle,
                            artist = cleanTitle,
                            genre = firstSong?.genre ?: "",
                            path = firstSong?.path ?: "",
                            modifier = Modifier.clip(CircleShape),
                            size = 64f,
                            isCircle = true
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cleanTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${artistSongs.size} songs",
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
                                if (artistSongs.isNotEmpty()) {
                                    viewModel.playSong(artistSongs.first(), artistSongs)
                                    onSongSelected(artistSongs.first())
                                    selectedArtist = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GlassPillButton(
                            text = "Shuffle",
                            icon = Icons.Default.Shuffle,
                            filled = false,
                            onClick = {
                                if (artistSongs.isNotEmpty()) {
                                    val s = artistSongs.shuffled()
                                    viewModel.playSong(s.first(), s)
                                    onSongSelected(s.first())
                                    selectedArtist = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                        items(artistSongs) { song ->
                            TrackRow(
                                song = song,
                                isPlaying = currentSong?.id == song.id,
                                onClick = {
                                    viewModel.playSong(song, artistSongs)
                                    onSongSelected(song)
                                    selectedArtist = null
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
