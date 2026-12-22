package com.example.ui.screens.home

import android.app.Activity
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.GlassBackground
import com.example.ui.components.GlassIconButton
import com.example.ui.components.MiniPlayer
import com.example.ui.screens.albums.AlbumsScreen
import com.example.ui.screens.artists.ArtistsScreen
import com.example.ui.screens.folders.FoldersScreen
import com.example.ui.screens.genres.GenresScreen
import com.example.ui.screens.playlists.PlaylistsScreen
import com.example.ui.screens.songs.SongsScreen
import com.example.ui.theme.SoundboxButtonShapes
import com.example.ui.theme.SoundboxTheme
import com.example.ui.viewmodel.MusicViewModel

enum class HomeTab(val title: String, val icon: ImageVector) {
    SONGS("Songs", Icons.Default.MusicNote),
    ALBUMS("Albums", Icons.Default.Album),
    ARTISTS("Artists", Icons.Default.Person),
    GENRES("Genres", Icons.Default.Category),
    FOLDERS("Folders", Icons.Default.Folder),
    PLAYLISTS("Playlists", Icons.Default.PlaylistPlay)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MusicViewModel,
    onNavigateToSearch: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToNowPlaying: () -> Unit,
    onNavigateToEqualizer: () -> Unit = {},
    onNavigateToInsights: () -> Unit = {},
    onNavigateToCleaner: () -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var selectedTab by remember { mutableStateOf(HomeTab.SONGS) }
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentPosition by viewModel.currentPosition.collectAsState()
    val duration by viewModel.duration.collectAsState()
    val equalizerEnabled by viewModel.equalizerEnabled.collectAsState()

    val progress = remember(currentPosition, duration) {
        if (duration > 0) (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
    }

    val visibleTabsStrings by viewModel.settingsManager.visibleTabsFlow.collectAsState()
    val visibleTabs = remember(visibleTabsStrings) {
        HomeTab.values().filter { it.name in visibleTabsStrings }
    }

    LaunchedEffect(visibleTabsStrings) {
        if (selectedTab.name !in visibleTabsStrings) {
            selectedTab = HomeTab.values().firstOrNull { it.name in visibleTabsStrings } ?: HomeTab.SONGS
        }
    }

    val colors = SoundboxTheme.colors
    val context = LocalContext.current

    val pendingDeleteSender by viewModel.pendingDeleteSender.collectAsState()
    val pendingWriteSender by viewModel.pendingWriteSender.collectAsState()

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.confirmPendingDeletion {
                Toast.makeText(context, "Track(s) permanently deleted from storage", Toast.LENGTH_SHORT).show()
            }
        } else {
            viewModel.cancelPendingDeletion()
            Toast.makeText(context, "Deletion cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    val writeRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.confirmPendingWrite {
                Toast.makeText(context, "Track details updated permanently", Toast.LENGTH_SHORT).show()
            }
        } else {
            viewModel.cancelPendingWrite()
            Toast.makeText(context, "Update cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(pendingDeleteSender) {
        pendingDeleteSender?.let { sender ->
            deleteRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
            viewModel.clearPendingDeleteSender()
        }
    }

    LaunchedEffect(pendingWriteSender) {
        pendingWriteSender?.let { sender ->
            writeRequestLauncher.launch(IntentSenderRequest.Builder(sender).build())
            viewModel.clearPendingWriteSender()
        }
    }

    GlassBackground {
        if (isLandscape) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Frosted Glass Navigation Rail
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(82.dp)
                        .padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                if (colors.isDark) listOf(Color(0x28FFFFFF), Color(0x10FFFFFF))
                                else listOf(Color(0xCCFFFFFF), Color(0x99FFFFFF))
                            )
                        )
                        .border(0.9.dp, colors.glassBorder, RoundedCornerShape(26.dp))
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_soundbox_logo),
                        contentDescription = "Soundbox logo",
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = selectedTab == tab
                            GlassNavRailItem(
                                tab = tab,
                                selected = selected,
                                onClick = { selectedTab = tab }
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GlassIconButton(onClick = onNavigateToInsights, visualSize = 36.dp) {
                            Icon(Icons.Default.Insights, contentDescription = "Insights", tint = colors.accentCyan, modifier = Modifier.size(18.dp))
                        }
                        GlassIconButton(onClick = onNavigateToEqualizer, visualSize = 36.dp, active = equalizerEnabled) {
                            Icon(Icons.Default.Equalizer, contentDescription = "Equalizer", tint = if (equalizerEnabled) colors.accentCyan else colors.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        GlassIconButton(onClick = onNavigateToSearch, visualSize = 36.dp) {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                        }
                        GlassIconButton(onClick = onNavigateToSettings, visualSize = 36.dp) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize().weight(1f)) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        when (selectedTab) {
                            HomeTab.SONGS -> SongsScreen(viewModel = viewModel, onSongSelected = { onNavigateToNowPlaying() })
                            HomeTab.ALBUMS -> AlbumsScreen(viewModel = viewModel, onSongSelected = { onNavigateToNowPlaying() })
                            HomeTab.ARTISTS -> ArtistsScreen(viewModel = viewModel, onSongSelected = { onNavigateToNowPlaying() })
                            HomeTab.GENRES -> GenresScreen(viewModel = viewModel, onSongSelected = { onNavigateToNowPlaying() })
                            HomeTab.FOLDERS -> FoldersScreen(viewModel = viewModel, onSongSelected = { onNavigateToNowPlaying() })
                            HomeTab.PLAYLISTS -> PlaylistsScreen(viewModel = viewModel, onSongSelected = { onNavigateToNowPlaying() })
                        }
                    }

                    MiniPlayer(
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        onPlayPause = { viewModel.playPause() },
                        onSkipNext = { viewModel.skipNext() },
                        onSkipPrevious = { viewModel.skipPrevious() },
                        onFavoriteToggle = { currentSong?.let { viewModel.toggleFavorite(it) } },
                        isFavorite = currentSong?.isFavorite == true,
                        onOpenNowPlaying = onNavigateToNowPlaying,
                        progress = progress,
                        onSeekProgress = { frac ->
                            if (duration > 0) viewModel.seekTo((frac * duration).toLong())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_soundbox_logo),
                                    contentDescription = "Soundbox icon",
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Text(
                                    text = "Soundbox",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.2.sp
                                    ),
                                    color = colors.textPrimary
                                )
                            }
                        },
                        actions = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                GlassIconButton(
                                    onClick = onNavigateToInsights,
                                    visualSize = 38.dp,
                                    modifier = Modifier.testTag("home_insights_button")
                                ) {
                                    Icon(
                                        Icons.Default.Insights,
                                        contentDescription = "Insights",
                                        tint = colors.accentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                GlassIconButton(
                                    onClick = onNavigateToEqualizer,
                                    visualSize = 38.dp,
                                    active = equalizerEnabled,
                                    modifier = Modifier.testTag("home_eq_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Equalizer,
                                            contentDescription = "Equalizer",
                                            tint = if (equalizerEnabled) colors.accentCyan else colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        if (equalizerEnabled) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .offset(x = 3.dp, y = (-3).dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accentViolet)
                                            )
                                        }
                                    }
                                }
                                GlassIconButton(
                                    onClick = onNavigateToSearch,
                                    visualSize = 38.dp,
                                    modifier = Modifier.testTag("home_search_button")
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = "Search songs",
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                GlassIconButton(
                                    onClick = onNavigateToSettings,
                                    visualSize = 38.dp,
                                    modifier = Modifier.testTag("home_settings_button")
                                ) {
                                    Icon(
                                        Icons.Default.Settings,
                                        contentDescription = "Settings",
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent
                        )
                    )
                },
                bottomBar = {
                    // Solid opaque bottom dock prevents scrolled song rows from crushing or bleeding through
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = if (colors.isDark) {
                                        listOf(Color.Transparent, Color(0xE8070B18), Color(0xFF060A15))
                                    } else {
                                        listOf(Color.Transparent, Color(0xEBEBF3FD), Color(0xFFEAF2FC))
                                    }
                                )
                            )
                            .navigationBarsPadding()
                    ) {
                        MiniPlayer(
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            onPlayPause = { viewModel.playPause() },
                            onSkipNext = { viewModel.skipNext() },
                            onSkipPrevious = { viewModel.skipPrevious() },
                            onFavoriteToggle = { currentSong?.let { viewModel.toggleFavorite(it) } },
                            isFavorite = currentSong?.isFavorite == true,
                            onOpenNowPlaying = onNavigateToNowPlaying,
                            progress = progress,
                            onSeekProgress = { frac ->
                                if (duration > 0) viewModel.seekTo((frac * duration).toLong())
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(top = 2.dp, bottom = 8.dp)
                        ) {
                            val navShape = RoundedCornerShape(30.dp)
                            Surface(
                                shape = navShape,
                                color = if (colors.isDark) Color(0xFF0E162B) else Color(0xFFFFFFFF),
                                shadowElevation = 10.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .border(0.9.dp, colors.glassBorder, navShape)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                if (colors.isDark) listOf(Color(0xFF141E36), Color(0xFF0B1224))
                                                else listOf(Color(0xFFFFFFFF), Color(0xFFF0F5FD))
                                            ),
                                            navShape
                                        )
                                        .padding(horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    visibleTabs.forEach { tab ->
                                        val selected = selectedTab == tab
                                        GlassBottomNavItem(
                                            tab = tab,
                                            selected = selected,
                                            onClick = { selectedTab = tab },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                ) {
                    when (selectedTab) {
                        HomeTab.SONGS -> SongsScreen(
                            viewModel = viewModel,
                            onSongSelected = { onNavigateToNowPlaying() }
                        )
                        HomeTab.ALBUMS -> AlbumsScreen(
                            viewModel = viewModel,
                            onSongSelected = { onNavigateToNowPlaying() }
                        )
                        HomeTab.ARTISTS -> ArtistsScreen(
                            viewModel = viewModel,
                            onSongSelected = { onNavigateToNowPlaying() }
                        )
                        HomeTab.GENRES -> GenresScreen(
                            viewModel = viewModel,
                            onSongSelected = { onNavigateToNowPlaying() }
                        )
                        HomeTab.FOLDERS -> FoldersScreen(
                            viewModel = viewModel,
                            onSongSelected = { onNavigateToNowPlaying() }
                        )
                        HomeTab.PLAYLISTS -> PlaylistsScreen(
                            viewModel = viewModel,
                            onSongSelected = { onNavigateToNowPlaying() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassBottomNavItem(
    tab: HomeTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SoundboxTheme.colors
    val tint by animateColorAsState(
        targetValue = if (selected) {
            if (colors.isDark) Color(0xFF041423) else Color.White
        } else {
            colors.textMuted
        },
        label = "navTint"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 7.dp, horizontal = 2.dp)
            .clip(SoundboxButtonShapes.Pill)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.horizontalGradient(listOf(colors.accentCyan, colors.accentIndigo)),
                            SoundboxButtonShapes.Pill
                        )
                        .border(0.8.dp, Color(0x55FFFFFF), SoundboxButtonShapes.Pill)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .testTag("nav_tab_${tab.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.title,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tab.title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlassNavRailItem(
    tab: HomeTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = SoundboxTheme.colors
    val tint = if (selected) {
        if (colors.isDark) Color(0xFF041423) else Color.White
    } else colors.textMuted

    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 46.dp)
            .clip(SoundboxButtonShapes.Pill)
            .then(
                if (selected) {
                    Modifier.background(
                        Brush.horizontalGradient(listOf(colors.accentCyan, colors.accentIndigo)),
                        SoundboxButtonShapes.Pill
                    )
                } else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(tab.icon, contentDescription = tab.title, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = tab.title,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = tint,
                maxLines = 1
            )
        }
    }
}
