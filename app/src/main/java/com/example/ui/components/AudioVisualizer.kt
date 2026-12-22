package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.theme.SoundboxTheme
import com.example.util.SettingsManager
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * 5 Curated, Smooth, Glass-Harmonized Audio Visualizers.
 * Designed for low CPU/GPU usage, zero harsh/green colors, and mesmerizing real-time response.
 */
enum class VisualizerStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    SPECTRUM_BARS(
        id = "SPECTRUM_BARS",
        title = "Spectrum",
        subtitle = "Glowing frequency bars with smooth floating peaks",
        icon = Icons.Rounded.Equalizer
    ),
    FLUID_WAVE(
        id = "FLUID_WAVE",
        title = "Fluid Wave",
        subtitle = "Layered silk audio waves with soft gradient fill",
        icon = Icons.Default.Waves
    ),
    CIRCULAR_HALO(
        id = "CIRCULAR_HALO",
        title = "Halo Ring",
        subtitle = "360° radiating sound ring with orbiting dots",
        icon = Icons.Default.RadioButtonChecked
    ),
    MIRROR_PULSE(
        id = "MIRROR_PULSE",
        title = "Mirror Pulse",
        subtitle = "Balanced center-out soundwave reflections",
        icon = Icons.Rounded.GraphicEq
    ),
    ENERGY_RINGS(
        id = "ENERGY_RINGS",
        title = "Pulse Rings",
        subtitle = "Concentric bass rings with luminous nodes",
        icon = Icons.Rounded.BlurOn
    );

    companion object {
        fun fromId(id: String): VisualizerStyle {
            return entries.find { it.id.equals(id, ignoreCase = true) }
                ?: when (id.uppercase()) {
                    "STUDIO_SPECTRUM", "SPECTRUM", "SEGMENTED_LED", "VINTAGE_VU_BARS", "WATERFALL_BARCODE" -> SPECTRUM_BARS
                    "CHROMATIC_WAVES", "FLUID_RIPPLE", "OSCILLOSCOPE_CRT", "WAVEFORM", "ACOUSTIC_CURVE" -> FLUID_WAVE
                    "RADIAL_ORBIT", "CIRCULAR_SPECTRUM" -> CIRCULAR_HALO
                    "MIRRORED_STEREO", "ANALOG_VU_DUAL" -> MIRROR_PULSE
                    "HEXAGON_PULSE", "TUNNEL_VORTEX", "FLOATING_PARTICLES", "DYNAMIC_PEAK_DOTS" -> ENERGY_RINGS
                    else -> SPECTRUM_BARS
                }
        }
    }
}

/**
 * Reusable pill-shaped picker allowing users to choose among the 5 visualizers.
 */
@Composable
fun VisualizerStylePickerRow(
    selectedStyle: VisualizerStyle,
    onStyleSelected: (VisualizerStyle) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = SoundboxTheme.colors.accentCyan,
    showOffOption: Boolean = false,
    isEnabled: Boolean = true,
    onOffClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showOffOption && onOffClick != null) {
            GlassPillChip(
                label = "Off",
                selected = !isEnabled,
                onClick = onOffClick,
                accentColor = accentColor
            )
        }
        VisualizerStyle.entries.forEach { style ->
            GlassPillChip(
                label = style.title,
                selected = isEnabled && selectedStyle == style,
                onClick = { onStyleSelected(style) },
                leadingIcon = style.icon,
                accentColor = accentColor
            )
        }
    }
}

@Composable
fun RealtimeAudioVisualizer(
    audioSessionId: Int,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 30,
    visualizerHeight: Dp = 84.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.secondary,
    showStyleControls: Boolean = true,
    onDismiss: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager.getInstance(context) }
    val savedStyleId by settingsManager.visualizerStyle.collectAsState()
    val visualizerMode by settingsManager.visualizerMode.collectAsState()

    var resolvedStyleId by remember(savedStyleId) {
        mutableStateOf(settingsManager.getEffectiveVisualizerStyle())
    }

    LaunchedEffect(visualizerMode, savedStyleId) {
        resolvedStyleId = settingsManager.getEffectiveVisualizerStyle()
        if (visualizerMode == "AUTO_TIME") {
            while (true) {
                delay(30_000L)
                resolvedStyleId = settingsManager.getEffectiveVisualizerStyle()
            }
        }
    }

    val activeStyle = remember(resolvedStyleId) { VisualizerStyle.fromId(resolvedStyleId) }

    var hasRecordPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasRecordPermission = isGranted
    }

    val magnitudes = remember(barCount) {
        mutableStateListOf<Float>().apply { repeat(barCount) { add(0.08f) } }
    }
    val peakHold = remember(barCount) {
        mutableStateListOf<Float>().apply { repeat(barCount) { add(0.10f) } }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "VisualizerFluidMotion")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vizPhase"
    )
    val slowPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vizSlowPhase"
    )

    DisposableEffect(audioSessionId, isPlaying, hasRecordPermission) {
        var visualizer: Visualizer? = null
        if (hasRecordPermission && isPlaying && audioSessionId > 0) {
            try {
                visualizer = Visualizer(audioSessionId).apply {
                    captureSize = 256
                    setDataCaptureListener(
                        object : Visualizer.OnDataCaptureListener {
                            override fun onWaveFormDataCapture(
                                v: Visualizer?,
                                waveform: ByteArray?,
                                samplingRate: Int
                            ) {
                                if (waveform == null || !isPlaying) return
                                if (activeStyle == VisualizerStyle.FLUID_WAVE) {
                                    val step = (waveform.size / barCount).coerceAtLeast(1)
                                    for (i in 0 until barCount) {
                                        val idx = (i * step).coerceIn(0, waveform.size - 1)
                                        val sample = abs(((waveform[idx].toInt() and 0xFF) - 128) / 128f)
                                        val boosted = (sample * 1.4f).coerceIn(0.06f, 1f)
                                        if (i < magnitudes.size) {
                                            magnitudes[i] = magnitudes[i] * 0.45f + boosted * 0.55f
                                        }
                                    }
                                }
                            }

                            override fun onFftDataCapture(
                                v: Visualizer?,
                                fft: ByteArray?,
                                samplingRate: Int
                            ) {
                                if (fft == null || !isPlaying) return
                                val n = fft.size / 2
                                val bandsPerBar = (n / barCount).coerceAtLeast(1)

                                for (i in 0 until barCount) {
                                    var sumMag = 0f
                                    val start = i * bandsPerBar
                                    val end = ((i + 1) * bandsPerBar).coerceAtMost(n)

                                    for (k in start until end) {
                                        val reIdx = 2 * k
                                        val imIdx = 2 * k + 1
                                        if (imIdx < fft.size) {
                                            sumMag += hypot(fft[reIdx].toFloat(), fft[imIdx].toFloat())
                                        }
                                    }
                                    val count = (end - start).coerceAtLeast(1)
                                    val normalized = ((sumMag / count) / 56f).coerceIn(0.06f, 1.0f)

                                    if (i < magnitudes.size) {
                                        val current = magnitudes[i]
                                        val updated = if (normalized > current) {
                                            current * 0.25f + normalized * 0.75f
                                        } else {
                                            current * 0.82f + normalized * 0.18f
                                        }
                                        magnitudes[i] = updated

                                        val currentPeak = peakHold[i]
                                        peakHold[i] = if (updated >= currentPeak) {
                                            updated
                                        } else {
                                            (currentPeak - 0.015f).coerceAtLeast(updated)
                                        }
                                    }
                                }
                            }
                        },
                        Visualizer.getMaxCaptureRate() / 2,
                        true,
                        true
                    )
                    enabled = true
                }
            } catch (e: Exception) {
                Log.w("AudioVisualizer", "Hardware visualizer unavailable: ${e.message}")
            }
        }

        onDispose {
            try {
                visualizer?.enabled = false
                visualizer?.release()
            } catch (_: Exception) {
            }
        }
    }

    fun selectStyle(style: VisualizerStyle) {
        settingsManager.setVisualizerMode("MANUAL")
        settingsManager.setVisualizerStyle(style.id)
        resolvedStyleId = style.id
    }

    fun cycleNextStyle() {
        val all = VisualizerStyle.entries
        selectStyle(all[(activeStyle.ordinal + 1) % all.size])
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(visualizerHeight)
                .clip(RoundedCornerShape(20.dp))
                .clickable { cycleNextStyle() },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                val width = size.width
                val height = size.height

                fun getMag(i: Int): Float {
                    return if (isPlaying && hasRecordPermission) {
                        magnitudes.getOrElse(i) { 0.08f }
                    } else if (isPlaying) {
                        val centerDist = abs((i / (barCount - 1f).coerceAtLeast(1f)) - 0.5f) * 2f
                        val envelope = (1f - centerDist * 0.42f).coerceIn(0.45f, 1f)
                        val h1 = sin(phase * 2f + i * 0.48f) * 0.5f + 0.5f
                        val h2 = sin(slowPhase * 3f - i * 0.27f) * 0.5f + 0.5f
                        ((0.14f + h1 * 0.48f + h2 * 0.34f) * envelope).coerceIn(0.08f, 0.98f)
                    } else {
                        val restWave = sin(slowPhase + i * 0.38f) * 0.025f
                        (0.09f + restWave).coerceIn(0.06f, 0.14f)
                    }
                }

                fun getPeak(i: Int, mag: Float): Float {
                    return if (isPlaying && hasRecordPermission) {
                        peakHold.getOrElse(i) { mag }
                    } else {
                        (mag + 0.07f).coerceAtMost(1f)
                    }
                }

                when (activeStyle) {
                    VisualizerStyle.SPECTRUM_BARS -> {
                        val totalGap = width * 0.26f
                        val barSpacing = totalGap / (barCount - 1).coerceAtLeast(1)
                        val barWidth = ((width - totalGap) / barCount).coerceAtLeast(3f)
                        val barBrush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFE0F2FE), accentColor, secondaryColor)
                        )
                        val glowBrush = Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent)
                        )

                        for (i in 0 until barCount) {
                            val mag = getMag(i)
                            val barHeight = (height * 0.84f * mag).coerceAtLeast(6f)
                            val x = i * (barWidth + barSpacing)
                            val y = height - barHeight

                            // Soft glow halo
                            drawRoundRect(
                                brush = glowBrush,
                                topLeft = Offset(x - 2f, (y - 5f).coerceAtLeast(0f)),
                                size = Size(barWidth + 4f, barHeight + 5f),
                                cornerRadius = CornerRadius(barWidth, barWidth)
                            )

                            // Main luminous bar
                            drawRoundRect(
                                brush = barBrush,
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )

                            // Floating peak bead
                            val peak = getPeak(i, mag)
                            val peakY = (height - height * 0.84f * peak - 4.dp.toPx()).coerceAtLeast(2.dp.toPx())
                            drawCircle(
                                color = Color(0xFFE0F2FE).copy(alpha = if (isPlaying) 0.92f else 0.35f),
                                radius = (barWidth / 2.2f).coerceAtMost(2.5.dp.toPx()),
                                center = Offset(x + barWidth / 2f, peakY)
                            )
                        }
                    }

                    VisualizerStyle.FLUID_WAVE -> {
                        val midY = height * 0.56f
                        val stepX = width / (barCount - 1).coerceAtLeast(1)

                        val layers = listOf(
                            Triple(accentColor, 1.0f, 0.38f),
                            Triple(secondaryColor.copy(alpha = 0.82f), 1.55f, 0.29f),
                            Triple(Color(0xFFE0F2FE).copy(alpha = 0.65f), 2.1f, 0.19f)
                        )

                        layers.forEachIndexed { idx, (color, speedMult, ampMult) ->
                            val linePath = Path()
                            val fillPath = Path()

                            for (i in 0 until barCount) {
                                val mag = getMag(i)
                                val x = i * stepX
                                val y = midY - sin(phase * speedMult + i * 0.42f + idx * 0.9f) * mag * height * ampMult

                                if (i == 0) {
                                    linePath.moveTo(x, y)
                                    fillPath.moveTo(x, height)
                                    fillPath.lineTo(x, y)
                                } else {
                                    val prevX = (i - 1) * stepX
                                    val prevMag = getMag(i - 1)
                                    val prevY = midY - sin(phase * speedMult + (i - 1) * 0.42f + idx * 0.9f) * prevMag * height * ampMult
                                    val cx = (prevX + x) / 2f
                                    linePath.cubicTo(cx, prevY, cx, y, x, y)
                                    fillPath.cubicTo(cx, prevY, cx, y, x, y)
                                }
                            }
                            fillPath.lineTo(width, height)
                            fillPath.close()

                            if (idx == 0) {
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            accentColor.copy(alpha = 0.24f),
                                            secondaryColor.copy(alpha = 0.08f),
                                            Color.Transparent
                                        )
                                    ),
                                    style = Fill
                                )
                            }
                            drawPath(
                                path = linePath,
                                color = color.copy(alpha = if (idx == 0) 0.28f else 0.16f),
                                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawPath(
                                path = linePath,
                                color = color,
                                style = Stroke(width = (2.4f - idx * 0.35f).dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }

                    VisualizerStyle.CIRCULAR_HALO -> {
                        val center = Offset(width / 2f, height / 2f)
                        val minDim = min(width, height)
                        val baseR = minDim * 0.24f
                        val maxRay = minDim * 0.23f

                        // Soft glowing core ring
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accentColor.copy(alpha = 0.22f), Color.Transparent),
                                center = center,
                                radius = baseR * 1.9f
                            ),
                            radius = baseR * 1.9f,
                            center = center
                        )
                        drawCircle(
                            color = secondaryColor.copy(alpha = 0.45f),
                            radius = baseR,
                            center = center,
                            style = Stroke(width = 1.4.dp.toPx())
                        )

                        val rayCount = 32
                        for (i in 0 until rayCount) {
                            val mapped = (i * barCount / rayCount).coerceIn(0, barCount - 1)
                            val mag = getMag(mapped)
                            val angle = (i.toFloat() / rayCount) * (PI * 2).toFloat() + slowPhase * 0.35f
                            val rayLen = (maxRay * mag).coerceAtLeast(3.dp.toPx())

                            val start = Offset(
                                center.x + cos(angle) * (baseR + 2.dp.toPx()),
                                center.y + sin(angle) * (baseR + 2.dp.toPx())
                            )
                            val end = Offset(
                                center.x + cos(angle) * (baseR + 2.dp.toPx() + rayLen),
                                center.y + sin(angle) * (baseR + 2.dp.toPx() + rayLen)
                            )

                            drawLine(
                                color = if (i % 2 == 0) accentColor else secondaryColor,
                                start = start,
                                end = end,
                                strokeWidth = 2.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            val peak = getPeak(mapped, mag)
                            val dotR = baseR + 5.dp.toPx() + maxRay * peak
                            drawCircle(
                                color = Color(0xFFE0F2FE).copy(alpha = if (isPlaying) 0.85f else 0.35f),
                                radius = 1.6.dp.toPx(),
                                center = Offset(
                                    center.x + cos(angle) * dotR,
                                    center.y + sin(angle) * dotR
                                )
                            )
                        }
                    }

                    VisualizerStyle.MIRROR_PULSE -> {
                        val midY = height / 2f
                        val totalGap = width * 0.24f
                        val barSpacing = totalGap / (barCount - 1).coerceAtLeast(1)
                        val barWidth = ((width - totalGap) / barCount).coerceAtLeast(3f)

                        // Center baseline shimmer
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(Color.Transparent, accentColor.copy(alpha = 0.45f), secondaryColor.copy(alpha = 0.45f), Color.Transparent)
                            ),
                            start = Offset(0f, midY),
                            end = Offset(width, midY),
                            strokeWidth = 1.dp.toPx()
                        )

                        val topBrush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFE0F2FE), accentColor),
                            startY = 0f,
                            endY = midY
                        )
                        val bottomBrush = Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.72f), secondaryColor.copy(alpha = 0.30f)),
                            startY = midY,
                            endY = height
                        )

                        for (i in 0 until barCount) {
                            val mag = getMag(i)
                            val halfH = (height * 0.44f * mag).coerceAtLeast(3f)
                            val x = i * (barWidth + barSpacing)

                            drawRoundRect(
                                brush = topBrush,
                                topLeft = Offset(x, midY - halfH),
                                size = Size(barWidth, halfH),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )
                            drawRoundRect(
                                brush = bottomBrush,
                                topLeft = Offset(x, midY + 1.5f),
                                size = Size(barWidth, halfH * 0.85f),
                                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                            )
                        }
                    }

                    VisualizerStyle.ENERGY_RINGS -> {
                        val center = Offset(width / 2f, height / 2f)
                        val minDim = min(width, height)
                        val bassEnergy = (getMag(0) + getMag(1) + getMag(2) + getMag(3)) / 4f
                        val midEnergy = (getMag(barCount / 3) + getMag(barCount / 2)) / 2f

                        // Atmospheric center aura
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.32f + bassEnergy * 0.2f),
                                    secondaryColor.copy(alpha = 0.14f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = minDim * 0.48f
                            ),
                            radius = minDim * 0.48f,
                            center = center
                        )

                        // Concentric pulsing rings
                        val ringCount = 5
                        for (r in 1..ringCount) {
                            val progress = ((r.toFloat() / ringCount) + (phase / (PI * 2).toFloat()) * 0.2f) % 1f
                            val radius = (minDim * 0.12f + progress * minDim * 0.36f * (1f + bassEnergy * 0.22f))
                            val alpha = (1f - progress).coerceIn(0.12f, 0.85f)
                            drawCircle(
                                color = if (r % 2 == 0) accentColor.copy(alpha = alpha) else secondaryColor.copy(alpha = alpha),
                                radius = radius,
                                center = center,
                                style = Stroke(width = (2.6f - progress * 1.4f).dp.toPx())
                            )
                        }

                        // Orbiting luminous audio nodes
                        val nodeCount = 8
                        for (n in 0 until nodeCount) {
                            val angle = slowPhase + n * (PI * 2 / nodeCount).toFloat()
                            val orbitR = minDim * (0.24f + midEnergy * 0.18f)
                            val nodePos = Offset(
                                center.x + cos(angle) * orbitR,
                                center.y + sin(angle) * orbitR
                            )
                            drawCircle(
                                color = Color(0xFFE0F2FE).copy(alpha = 0.9f),
                                radius = (2.dp.toPx() + getMag(n * 2 % barCount) * 2.5.dp.toPx()),
                                center = nodePos
                            )
                        }
                    }
                }
            }
        }

        if (showStyleControls) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x1CFFFFFF))
                        .border(0.7.dp, Color(0x30E0F2FE), CircleShape)
                        .clickable { cycleNextStyle() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = activeStyle.icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${activeStyle.ordinal + 1}/${VisualizerStyle.entries.size} • ${activeStyle.title}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }

                if (!hasRecordPermission) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f))
                            .border(0.7.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                            .clickable { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Enable live audio reactivity",
                            modifier = Modifier.size(13.dp),
                            tint = accentColor
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Live audio",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            ),
                            color = accentColor
                        )
                    }
                } else if (onDismiss != null) {
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Hide",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}
