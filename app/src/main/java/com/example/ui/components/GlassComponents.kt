package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SoundboxButtonShapes
import com.example.ui.theme.SoundboxTheme

/**
 * Full-screen atmospheric glassmorphism backdrop with soft deep-space radial orbs.
 * Zero harsh gradients or neon clutter — crafted for long comfortable listening sessions.
 */
@Composable
fun GlassBackground(
    modifier: Modifier = Modifier,
    primaryOrbColor: Color? = null,
    secondaryOrbColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val skin = SoundboxTheme.colors
    val orb1 by animateColorAsState(
        targetValue = primaryOrbColor ?: skin.ambientOrbPrimary,
        animationSpec = tween(600),
        label = "glassOrbPrimary"
    )
    val orb2 by animateColorAsState(
        targetValue = secondaryOrbColor ?: skin.ambientOrbSecondary,
        animationSpec = tween(600),
        label = "glassOrbSecondary"
    )
    val orb3 = skin.ambientOrbTertiary
    val baseBg = skin.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (skin.isDark) {
                        listOf(
                            Color(0xFF0A1124),
                            baseBg,
                            Color(0xFF0C1022)
                        )
                    } else {
                        listOf(
                            Color(0xFFF3F7FE),
                            baseBg,
                            Color(0xFFE7EFFB)
                        )
                    }
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb1, Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.12f),
                    radius = w * 0.85f
                ),
                center = Offset(w * 0.14f, h * 0.12f),
                radius = w * 0.85f
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb2, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.44f),
                    radius = w * 0.78f
                ),
                center = Offset(w * 0.88f, h * 0.44f),
                radius = w * 0.78f
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb3, Color.Transparent),
                    center = Offset(w * 0.25f, h * 0.88f),
                    radius = w * 0.82f
                ),
                center = Offset(w * 0.25f, h * 0.88f),
                radius = w * 0.82f
            )
        }
        content()
    }
}

/**
 * Frosted glass container with translucent vertical sheen and crisp luminous specular border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = SoundboxButtonShapes.GlassCard,
    elevated: Boolean = false,
    accentTint: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val skin = SoundboxTheme.colors
    val fillTop = when {
        accentTint != null -> accentTint.copy(alpha = if (skin.isDark) 0.20f else 0.16f)
        elevated -> if (skin.isDark) Color(0x36FFFFFF) else Color(0xD9FFFFFF)
        else -> if (skin.isDark) Color(0x20FFFFFF) else Color(0xA6FFFFFF)
    }
    val fillBottom = when {
        accentTint != null -> accentTint.copy(alpha = if (skin.isDark) 0.08f else 0.06f)
        elevated -> if (skin.isDark) Color(0x16FFFFFF) else Color(0x9EFFFFFF)
        else -> if (skin.isDark) Color(0x0DFFFFFF) else Color(0x78FFFFFF)
    }
    val strokeTop = borderColor ?: skin.glassBorder
    val strokeBottom = borderColor?.copy(alpha = 0.25f)
        ?: if (skin.isDark) Color(0x18818CF8) else Color(0x55CBD5E1)

    val cardModifier = modifier
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(fillTop, fillBottom),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            ),
            shape = shape
        )
        .border(
            border = BorderStroke(
                width = 0.9.dp,
                brush = Brush.linearGradient(
                    colors = listOf(strokeTop, strokeBottom)
                )
            ),
            shape = shape
        )
        .let { base ->
            if (onClick != null) base.clickable(onClick = onClick) else base
        }

    Box(
        modifier = cardModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Primary pill-shaped frosted accent button (consistent CircleShape pill geometry app-wide).
 */
@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    accentColor: Color? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
) {
    val skin = SoundboxTheme.colors
    val primary = accentColor ?: skin.accentCyan
    val contentColor = if (filled) {
        if (skin.isDark) Color(0xFF041423) else Color.White
    } else {
        skin.textPrimary
    }

    val backgroundBrush = if (filled) {
        Brush.horizontalGradient(
            colors = listOf(
                primary.copy(alpha = if (enabled) 0.95f else 0.4f),
                skin.accentIndigo.copy(alpha = if (enabled) 0.90f else 0.35f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = if (skin.isDark) {
                listOf(Color(0x28FFFFFF), Color(0x12FFFFFF))
            } else {
                listOf(Color(0xCCFFFFFF), Color(0x94FFFFFF))
            }
        )
    }

    val borderBrush = if (filled) {
        Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x22FFFFFF)))
    } else {
        Brush.linearGradient(listOf(skin.glassBorder, skin.borderSubtle))
    }

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 44.dp)
            .clip(SoundboxButtonShapes.Pill)
            .background(backgroundBrush, SoundboxButtonShapes.Pill)
            .border(0.9.dp, borderBrush, SoundboxButtonShapes.Pill)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (filled) contentColor else primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.5f),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.1.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Circular frosted-glass pill icon button with guaranteed 48dp minimum touch target.
 */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 40.dp,
    active: Boolean = false,
    accentColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val skin = SoundboxTheme.colors
    val accent = accentColor ?: skin.accentCyan
    val bgBrush = if (active) {
        Brush.linearGradient(
            listOf(accent.copy(alpha = 0.30f), skin.accentIndigo.copy(alpha = 0.22f))
        )
    } else {
        Brush.linearGradient(
            if (skin.isDark) listOf(Color(0x24FFFFFF), Color(0x0EFFFFFF))
            else listOf(Color(0xD9FFFFFF), Color(0x9EFFFFFF))
        )
    }
    val strokeColor = if (active) accent.copy(alpha = 0.65f) else skin.glassBorder

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .clip(CircleShape)
                .background(bgBrush, CircleShape)
                .border(0.85.dp, strokeColor, CircleShape),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/**
 * Compact pill chip for filters, sort labels, presets, and audio badges.
 */
@Composable
fun GlassPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentColor: Color? = null
) {
    val skin = SoundboxTheme.colors
    val accent = accentColor ?: skin.accentCyan
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(accent.copy(alpha = 0.28f), skin.accentIndigo.copy(alpha = 0.22f))
        )
    } else {
        Brush.linearGradient(
            if (skin.isDark) listOf(Color(0x1FFFFFFF), Color(0x0DFFFFFF))
            else listOf(Color(0xBAFFFFFF), Color(0x8AFFFFFF))
        )
    }
    val borderColor = if (selected) accent.copy(alpha = 0.7f) else skin.glassBorder.copy(alpha = 0.65f)
    val textColor = if (selected) (if (skin.isDark) Color(0xFFE0F2FE) else accent) else skin.textSecondary

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .clip(SoundboxButtonShapes.Pill)
            .background(bgBrush, SoundboxButtonShapes.Pill)
            .border(0.85.dp, borderColor, SoundboxButtonShapes.Pill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected) accent else skin.textMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                color = textColor,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}
