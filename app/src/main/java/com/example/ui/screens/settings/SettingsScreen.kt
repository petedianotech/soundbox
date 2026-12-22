package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPillButton
import com.example.ui.components.GlassPillChip
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.VisualizerStyle
import com.example.ui.components.VisualizerStylePickerRow
import com.example.ui.screens.home.HomeTab
import com.example.ui.theme.AppFont
import com.example.ui.theme.SoundboxButtonShapes
import com.example.ui.theme.SoundboxTheme
import com.example.ui.viewmodel.MusicViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MusicViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToEqualizer: () -> Unit = {},
    onNavigateToInsights: () -> Unit = {},
    onNavigateToCleaner: () -> Unit = {}
) {
    val songs by viewModel.allSongs.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val sleepTimerLeft by viewModel.sleepTimerMillis.collectAsState()
    val currentTheme by viewModel.settingsManager.themeFlow.collectAsState()
    val currentFont by viewModel.settingsManager.fontFlow.collectAsState()
    val visibleTabs by viewModel.settingsManager.visibleTabsFlow.collectAsState()
    val gaplessEnabled by viewModel.settingsManager.gaplessPlayback.collectAsState()
    val crossfadeSec by viewModel.crossfadeDurationSec.collectAsState()
    val replayGain by viewModel.settingsManager.replayGainMode.collectAsState()
    val hiResEngine by viewModel.settingsManager.hiResAudioEngine.collectAsState()
    val keepScreenOn by viewModel.settingsManager.keepScreenOn.collectAsState()
    val hapticFeedback by viewModel.settingsManager.hapticFeedback.collectAsState()
    val visualizerEnabled by viewModel.settingsManager.visualizerEnabled.collectAsState()
    val visualizerStyleId by viewModel.settingsManager.visualizerStyle.collectAsState()
    val autoPauseHeadphone by viewModel.settingsManager.autoPauseOnHeadphoneUnplug.collectAsState()
    val autoResumeHeadphone by viewModel.settingsManager.autoResumeOnHeadphonePlug.collectAsState()
    val dynamicTheme by viewModel.settingsManager.dynamicThemeFromAlbumArt.collectAsState()
    val lockscreenPlayerEnabled by viewModel.settingsManager.lockscreenPlayerEnabled.collectAsState()
    val lockscreenLyricsEnabled by viewModel.settingsManager.lockscreenLyricsEnabled.collectAsState()
    val eqEnabled by viewModel.equalizerEnabled.collectAsState()

    var showTimerDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showTabsDialog by remember { mutableStateOf(false) }

    val colors = SoundboxTheme.colors
    val activeVizStyle = remember(visualizerStyleId) { VisualizerStyle.fromId(visualizerStyleId) }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                    },
                    navigationIcon = {
                        GlassIconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.padding(start = 6.dp).testTag("settings_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Premium Quick-Status Summary Card
                GlassCard(
                    shape = SoundboxButtonShapes.GlassCardLarge,
                    elevated = true,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Soundbox Preferences",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "${songs.size} songs ready • ${if (currentTheme == "LIGHT") "Light Glass" else "Dark Glass"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(colors.accentCyan.copy(alpha = 0.28f), colors.accentIndigo.copy(alpha = 0.20f))
                                        )
                                    )
                                    .border(0.9.dp, colors.accentCyan.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Tune,
                                    contentDescription = null,
                                    tint = colors.accentCyan,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassPillChip(
                                label = if (eqEnabled) "EQ On" else "EQ Off",
                                selected = eqEnabled,
                                onClick = onNavigateToEqualizer,
                                leadingIcon = Icons.Default.Equalizer,
                                modifier = Modifier.weight(1f)
                            )
                            GlassPillChip(
                                label = if (crossfadeSec > 0) "Fade ${crossfadeSec}s" else "Fade Off",
                                selected = crossfadeSec > 0,
                                onClick = { viewModel.setCrossfadeDurationSec(if (crossfadeSec == 0) 6 else 0) },
                                leadingIcon = Icons.Default.GraphicEq,
                                modifier = Modifier.weight(1f)
                            )
                            GlassPillChip(
                                label = if (visualizerEnabled) activeVizStyle.title else "Viz Off",
                                selected = visualizerEnabled,
                                onClick = { viewModel.settingsManager.setVisualizerEnabled(!visualizerEnabled) },
                                leadingIcon = activeVizStyle.icon,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                SettingsSection(title = "Audio & Equalizer", sectionIcon = Icons.Default.Tune) {
                    SettingsCardRow(
                        title = "Equalizer & Sound",
                        subtitle = if (eqEnabled) "10-band equalizer is turned on" else "Currently turned off",
                        icon = Icons.Default.Equalizer,
                        badge = if (eqEnabled) "ON" else "OFF",
                        badgeColor = if (eqEnabled) colors.accentCyan else colors.textMuted,
                        onClick = onNavigateToEqualizer
                    )
                    SettingsDivider()
                    SettingsToggleRow(
                        title = "High-Quality Audio",
                        subtitle = "Clean, detailed playback for your music files",
                        icon = Icons.Default.HighQuality,
                        checked = hiResEngine,
                        onCheckedChange = { viewModel.settingsManager.setHiResAudioEngine(it) }
                    )
                    SettingsDivider()
                    SettingsCardRow(
                        title = "Volume Leveling",
                        subtitle = when (replayGain) {
                            "TRACK" -> "Balances volume between songs"
                            "ALBUM" -> "Balances volume between albums"
                            else -> "Off"
                        },
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        badge = replayGain,
                        badgeColor = if (replayGain != "OFF") colors.accentIndigo else colors.textMuted,
                        onClick = {
                            val nextMode = when (replayGain) {
                                "OFF" -> "TRACK"
                                "TRACK" -> "ALBUM"
                                else -> "OFF"
                            }
                            viewModel.settingsManager.setReplayGainMode(nextMode)
                        }
                    )
                }

                SettingsSection(title = "Playback & Crossfade", sectionIcon = Icons.Default.PlayCircle) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentCyan.copy(alpha = if (crossfadeSec > 0) 0.22f else 0.10f))
                                        .border(0.8.dp, colors.glassBorder.copy(alpha = 0.5f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = colors.accentCyan,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Crossfade",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = if (crossfadeSec == 0) {
                                            "Blend songs smoothly up to 12 seconds"
                                        } else {
                                            "Smooth $crossfadeSec-second blend between songs"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            GlassPillChip(
                                label = if (crossfadeSec == 0) "Off" else "${crossfadeSec}s",
                                selected = crossfadeSec > 0,
                                onClick = { viewModel.setCrossfadeDurationSec(if (crossfadeSec == 0) 6 else 0) }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Slider(
                            value = crossfadeSec.toFloat(),
                            onValueChange = { viewModel.setCrossfadeDurationSec(it.roundToInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accentCyan,
                                activeTrackColor = colors.accentCyan,
                                inactiveTrackColor = colors.borderSubtle,
                                activeTickColor = Color.Transparent,
                                inactiveTickColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("crossfade_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0, 3, 6, 9, 12).forEach { sec ->
                                GlassPillChip(
                                    label = if (sec == 0) "Off" else "${sec}s",
                                    selected = crossfadeSec == sec,
                                    onClick = { viewModel.setCrossfadeDurationSec(sec) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("crossfade_preset_${sec}s")
                                )
                            }
                        }
                    }

                    SettingsDivider()
                    SettingsToggleRow(
                        title = "Gapless Playback",
                        subtitle = "Play albums smoothly without silence between songs",
                        icon = Icons.Default.SyncAlt,
                        checked = gaplessEnabled,
                        onCheckedChange = { viewModel.settingsManager.setGaplessPlayback(it) }
                    )
                    SettingsDivider()
                    SettingsCardRow(
                        title = "Sleep Timer",
                        subtitle = if (sleepTimerLeft > 0) "${(sleepTimerLeft / 1000) / 60} min remaining" else "Turned off",
                        icon = Icons.Default.Timer,
                        badge = if (sleepTimerLeft > 0) "ACTIVE" else null,
                        badgeColor = colors.accentViolet,
                        onClick = { showTimerDialog = true }
                    )
                }

                SettingsSection(title = "Visualizers & Look", sectionIcon = Icons.Default.Palette) {
                    // Theme Mode Pills
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = "Glass Theme",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassPillButton(
                                text = "Dark Glass",
                                onClick = { viewModel.settingsManager.setTheme("DARK") },
                                icon = Icons.Default.DarkMode,
                                filled = currentTheme != "LIGHT",
                                modifier = Modifier.weight(1f).testTag("theme_dark_button")
                            )
                            GlassPillButton(
                                text = "Light Glass",
                                onClick = { viewModel.settingsManager.setTheme("LIGHT") },
                                icon = Icons.Default.LightMode,
                                filled = currentTheme == "LIGHT",
                                modifier = Modifier.weight(1f).testTag("theme_light_button")
                            )
                        }
                    }

                    SettingsDivider()

                    // 5-Visualizer Style Picker
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Audio Visualizer",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = if (visualizerEnabled) activeVizStyle.subtitle else "Turned off in Now Playing",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        VisualizerStylePickerRow(
                            selectedStyle = activeVizStyle,
                            accentColor = colors.accentCyan,
                            showOffOption = true,
                            isEnabled = visualizerEnabled,
                            onOffClick = { viewModel.settingsManager.setVisualizerEnabled(false) },
                            onStyleSelected = { style ->
                                viewModel.settingsManager.setVisualizerEnabled(true)
                                viewModel.settingsManager.setVisualizerMode("MANUAL")
                                viewModel.settingsManager.setVisualizerStyle(style.id)
                            }
                        )
                    }

                    SettingsDivider()
                    SettingsCardRow(
                        title = "Text Style",
                        subtitle = AppFont.fromId(currentFont).displayName,
                        icon = Icons.Default.FontDownload,
                        badge = "FONT",
                        badgeColor = colors.accentCyan,
                        onClick = { showFontDialog = true }
                    )
                    SettingsDivider()
                    SettingsToggleRow(
                        title = "Colors from Album Art",
                        subtitle = "Match the Now Playing glow to the song cover",
                        icon = Icons.Default.AutoAwesome,
                        checked = dynamicTheme,
                        onCheckedChange = { viewModel.settingsManager.setDynamicThemeFromAlbumArt(it) }
                    )
                    SettingsDivider()
                    SettingsToggleRow(
                        title = "Touch Feedback",
                        subtitle = "Gentle vibration on dials and controls",
                        icon = Icons.Default.Vibration,
                        checked = hapticFeedback,
                        onCheckedChange = { viewModel.settingsManager.setHapticFeedback(it) }
                    )
                    SettingsDivider()
                    SettingsToggleRow(
                        title = "Keep Screen On",
                        subtitle = "Stop screen from dimming in Now Playing",
                        icon = Icons.Default.WbSunny,
                        checked = keepScreenOn,
                        onCheckedChange = { viewModel.settingsManager.setKeepScreenOn(it) }
                    )
                }

                SettingsSection(title = "Headphones", sectionIcon = Icons.Default.Headphones) {
                    SettingsToggleRow(
                        title = "Pause When Unplugged",
                        subtitle = "Pause music when headphones or Bluetooth disconnect",
                        icon = Icons.Default.HeadsetOff,
                        checked = autoPauseHeadphone,
                        onCheckedChange = { viewModel.settingsManager.setAutoPauseOnHeadphoneUnplug(it) }
                    )
                    SettingsDivider()
                    SettingsToggleRow(
                        title = "Resume When Connected",
                        subtitle = "Continue playing when headphones reconnect",
                        icon = Icons.Default.Headset,
                        checked = autoResumeHeadphone,
                        onCheckedChange = { viewModel.settingsManager.setAutoResumeOnHeadphonePlug(it) }
                    )
                }

                SettingsSection(title = "Lock Screen & Lyrics", sectionIcon = Icons.Default.LockClock) {
                    SettingsToggleRow(
                        title = "Lock Screen Player",
                        subtitle = "Show glass controls when your screen locks",
                        icon = Icons.Default.ScreenLockPortrait,
                        checked = lockscreenPlayerEnabled,
                        onCheckedChange = { viewModel.settingsManager.setLockscreenPlayerEnabled(it) }
                    )
                    SettingsDivider()
                    SettingsToggleRow(
                        title = "Live Lyrics on Lock Screen",
                        subtitle = "Show synced lyrics on lock screen and notification",
                        icon = Icons.Default.Lyrics,
                        checked = lockscreenLyricsEnabled,
                        onCheckedChange = { viewModel.settingsManager.setLockscreenLyricsEnabled(it) }
                    )
                }

                SettingsSection(title = "Library & Tools", sectionIcon = Icons.Default.FolderOpen) {
                    SettingsCardRow(
                        title = "Listening Insights",
                        subtitle = "Your playtime, top artists, and habits",
                        icon = Icons.Default.BarChart,
                        badge = "STATS",
                        badgeColor = colors.accentCyan,
                        onClick = onNavigateToInsights
                    )
                    SettingsDivider()
                    SettingsCardRow(
                        title = "Clean Up Duplicates",
                        subtitle = "Find repeated or low-quality songs",
                        icon = Icons.Default.CleaningServices,
                        badge = "CLEAN",
                        badgeColor = colors.accentViolet,
                        onClick = onNavigateToCleaner
                    )
                    SettingsDivider()
                    SettingsCardRow(
                        title = "Rescan Music Files",
                        subtitle = if (isScanning) "Scanning your phone…" else "${songs.size} songs in your library",
                        icon = Icons.Default.Refresh,
                        badge = if (isScanning) "SCANNING" else null,
                        badgeColor = colors.accentCyan,
                        onClick = { if (!isScanning) viewModel.scanStorage() }
                    )
                    SettingsDivider()
                    SettingsCardRow(
                        title = "Navigation Tabs",
                        subtitle = "${visibleTabs.size} tabs shown on home screen",
                        icon = Icons.Default.DashboardCustomize,
                        onClick = { showTabsDialog = true }
                    )
                }

                SettingsSection(title = "About Soundbox", sectionIcon = Icons.Default.Info) {
                    SettingsCardRow(
                        title = "Developer & Credits",
                        subtitle = "Peter Damiano (Petediano)",
                        icon = Icons.Default.Person,
                        onClick = onNavigateToAbout
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

    if (showFontDialog) {
        AlertDialog(
            onDismissRequest = { showFontDialog = false },
            shape = SoundboxButtonShapes.GlassCardLarge,
            containerColor = colors.dialogBackground,
            title = { Text("Choose Text Style", fontWeight = FontWeight.Bold, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFont.entries.forEach { font ->
                        val isSelected = font.id.equals(currentFont, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) colors.accentCyan.copy(alpha = 0.16f) else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.dp, colors.accentCyan.copy(alpha = 0.65f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.settingsManager.setFont(font.id)
                                    showFontDialog = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        viewModel.settingsManager.setFont(font.id)
                                        showFontDialog = false
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = colors.accentCyan)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(font.displayName, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                    Text(font.subtitle, fontSize = 11.sp, color = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                GlassPillButton(
                    text = "Done",
                    onClick = { showFontDialog = false },
                    filled = true
                )
            }
        )
    }

    if (showTabsDialog) {
        AlertDialog(
            onDismissRequest = { showTabsDialog = false },
            shape = SoundboxButtonShapes.GlassCardLarge,
            containerColor = colors.dialogBackground,
            title = { Text("Home Navigation Tabs", fontWeight = FontWeight.Bold, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Pick which tabs appear on the bottom bar. Keep at least 2 turned on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    HomeTab.values().forEach { tab ->
                        val isShown = tab.name in visibleTabs
                        val canToggleOff = visibleTabs.size > 2 || !isShown
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = canToggleOff) {
                                    viewModel.settingsManager.toggleTabVisibility(tab.name, !isShown)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = if (isShown) colors.accentCyan else colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = tab.title,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = isShown,
                                enabled = canToggleOff,
                                onCheckedChange = { checked ->
                                    viewModel.settingsManager.toggleTabVisibility(tab.name, checked)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = if (colors.isDark) Color(0xFF041423) else Color.White,
                                    checkedTrackColor = colors.accentCyan
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                GlassPillButton(
                    text = "Done",
                    onClick = { showTabsDialog = false },
                    filled = true
                )
            }
        )
    }

    if (showTimerDialog) {
        SleepTimerDialog(viewModel = viewModel, onDismiss = { showTimerDialog = false })
    }
}
