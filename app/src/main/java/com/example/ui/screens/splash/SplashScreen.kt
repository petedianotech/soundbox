package com.example.ui.screens.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.GlassBackground
import com.example.ui.theme.SoundboxTheme
import com.example.ui.viewmodel.MusicViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    viewModel: MusicViewModel,
    onNavigateToHome: () -> Unit
) {
    val colors = SoundboxTheme.colors
    val isInitialLoadComplete by viewModel.isInitialLoadComplete.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val allSongs by viewModel.allSongs.collectAsState()

    var startAnims by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        startAnims = true
    }

    LaunchedEffect(isInitialLoadComplete, isScanning, allSongs.size) {
        delay(1500)
        var elapsed = 1500
        while ((!isInitialLoadComplete || isScanning) && allSongs.isEmpty() && elapsed < 3200) {
            delay(150)
            elapsed += 150
        }
        onNavigateToHome()
    }

    val scale by animateFloatAsState(
        targetValue = if (startAnims) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "LogoScale"
    )

    val textAlpha by animateFloatAsState(
        targetValue = if (startAnims) 1f else 0f,
        animationSpec = tween(800, delayMillis = 150, easing = EaseOutCubic),
        label = "TextAlpha"
    )

    GlassBackground {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(136.dp)
                    .scale(scale)
                    .clip(RoundedCornerShape(34.dp))
                    .border(1.2.dp, colors.glassBorder, RoundedCornerShape(34.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_soundbox_logo),
                    contentDescription = "Soundbox logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            Text(
                text = "SOUNDBOX",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 5.sp,
                    fontSize = 26.sp
                ),
                color = colors.textPrimary,
                modifier = Modifier.alpha(textAlpha)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = CircleShape,
                color = colors.glassFill,
                border = androidx.compose.foundation.BorderStroke(0.8.dp, colors.glassBorder),
                modifier = Modifier.alpha(textAlpha)
            ) {
                Text(
                    text = "PURE AUDIO PLAYER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.accentCyan,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            CircularProgressIndicator(
                color = colors.accentCyan,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .size(26.dp)
                    .alpha(textAlpha)
            )
        }
    }
}
