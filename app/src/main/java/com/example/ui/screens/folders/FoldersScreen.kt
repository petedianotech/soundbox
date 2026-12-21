package com.example.ui.screens.folders

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    viewModel: MusicViewModel,
    onSongSelected: (Song) -> Unit
) {
    val colors = SoundboxTheme.colors
    val folderMap by viewModel.folderList.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()

    var selectedFolderPath by remember { mutableStateOf<String?>(null) }
    var selectedSongForMenu by remember { mutableStateOf<Song?>(null) }
    val folderSongs = selectedFolderPath?.let { folderMap[it] } ?: emptyList()

    Box(modifier = Modifier.fillMaxSize()) {
        if (folderMap.isEmpty()) {
            if (isScanning) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentCyan)
                }
            } else {
                EmptyPlaceholder(
                    title = "No folders found",
                    subtitle = "Folders appear after scanning your music storage.",
                    icon = Icons.Default.Folder,
                    actionText = "Scan Storage",
                    onActionClick = { viewModel.scanStorage() }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 10.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(folderMap.keys.toList().sorted()) { path ->
                    val songsInFolder = folderMap[path] ?: emptyList()
                    val folderName = try {
                        File(path).name.ifEmpty { "Device Storage" }
                    } catch (_: Exception) {
                        path.substringAfterLast("/")
                    }
                    val firstSong = songsInFolder.firstOrNull()

                    GlassCard(
                        onClick = { selectedFolderPath = path },
                        shape = SoundboxButtonShapes.GlassCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkThumbnail(
                                songId = firstSong?.id,
                                title = folderName,
                                artist = firstSong?.artist ?: "",
                                genre = firstSong?.genre ?: "",
                                path = firstSong?.path ?: "",
                                size = 48f
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = path,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = colors.accentCyan.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${songsInFolder.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = colors.accentCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedFolderPath != null) {
            val folderNameLabel = try {
                File(selectedFolderPath!!).name.ifEmpty { "Device Storage" }
            } catch (_: Exception) {
                selectedFolderPath!!.substringAfterLast("/")
            }

            ModalBottomSheet(
                onDismissRequest = { selectedFolderPath = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.dialogBackground,
                shape = SoundboxButtonShapes.GlassSheet
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val firstSong = folderSongs.firstOrNull()
                        ArtworkThumbnail(
                            songId = firstSong?.id,
                            title = folderNameLabel,
                            artist = firstSong?.artist ?: "",
                            genre = firstSong?.genre ?: "",
                            path = firstSong?.path ?: "",
                            size = 54f
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folderNameLabel,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = selectedFolderPath!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        GlassPillButton(
                            text = "Play",
                            icon = Icons.Default.PlayArrow,
                            onClick = {
                                if (folderSongs.isNotEmpty()) {
                                    viewModel.playSong(folderSongs.first(), folderSongs)
                                    onSongSelected(folderSongs.first())
                                    selectedFolderPath = null
                                }
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                        items(folderSongs) { song ->
                            TrackRow(
                                song = song,
                                isPlaying = currentSong?.id == song.id,
                                onClick = {
                                    viewModel.playSong(song, folderSongs)
                                    onSongSelected(song)
                                    selectedFolderPath = null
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
