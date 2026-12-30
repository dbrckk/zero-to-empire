package com.zerotoempire.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object EmpireGradients {
    val Panel = Brush.verticalGradient(listOf(Color(0xFF162C48), Color(0xFF0A1627)))
    val PanelStrong = Brush.verticalGradient(listOf(Color(0xFF1D3857), Color(0xFF0B1829)))
    val PanelTranslucent = Brush.verticalGradient(listOf(Color(0xCC162C48), Color(0xC20A1627)))
    val PanelTranslucentStrong = Brush.verticalGradient(listOf(Color(0xE01D3857), Color(0xD40B1829)))
    val Gold = Brush.verticalGradient(listOf(Color(0xFFFFEDB5), Color(0xFFF5C255), Color(0xFFCB8A24)))
    val GoldDisabled = Brush.verticalGradient(listOf(Color(0xFF27384C), Color(0xFF162437)))
    val Dock = Brush.verticalGradient(listOf(Color(0xF2142942), Color(0xF20A1525)))
}

/** Shared rounded progress bar with no end marker, so an empty bar never reads as filled. */
@Composable
internal fun EmpireProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = EmpireColors.Cyan,
    trackColor: Color = EmpireColors.TrackEmpty,
    height: androidx.compose.ui.unit.Dp = 6.dp,
    accessibilityLabel: String? = null,
    animatedFill: State<Float>? = null,
) {
    // Assistive technology reads the real goal, never intermediary animation frames.
    val actual = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(actual, 0f..1f)
                if (accessibilityLabel != null) contentDescription = accessibilityLabel
            }
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = radius)
        drawRoundRect(
            color = Color.White.copy(alpha = .12f),
            cornerRadius = radius,
            style = Stroke(width = 1.dp.toPx().coerceAtLeast(1f)),
        )
        // Animation is read in draw, not composition. Do not inflate tiny balances.
        val visual = animatedFill?.value?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: actual
        val width = size.width * visual
        if (width > 0f) {
            drawRoundRect(
                color = color,
                size = Size(width, size.height),
                cornerRadius = CornerRadius(width.coerceAtMost(size.height) / 2f, size.height / 2f),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = .22f),
                size = Size(width, size.height * .42f),
                cornerRadius = CornerRadius(width.coerceAtMost(size.height) / 2f, size.height * .21f),
            )
            val tipRadius = size.height * .28f
            if (tipRadius >= 1f && width >= tipRadius * 3f) {
                drawCircle(
                    color = Color.White.copy(alpha = .88f),
                    radius = tipRadius,
                    center = Offset(width - tipRadius, size.height * .5f),
                )
            }
        }
    }
}

@Composable
internal fun EmpirePanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    accent: Color = EmpireColors.Gold,
    strong: Boolean = false,
    shimmer: Boolean = false,
    translucent: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val context = LocalContext.current
    val reduced = MotionQuality.reducedMotion(context)
    val shimmerProgress = if (shimmer && !reduced) {
        rememberInfiniteTransition(label = "panel-shimmer").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 2400, easing = LinearEasing)),
            label = "shimmer",
        )
    } else null
    val panelBorder = remember(accent, translucent) {
        Brush.verticalGradient(
            listOf(
                accent.copy(alpha = if (translucent) .34f else .46f),
                Color.White.copy(alpha = if (translucent) .04f else .05f),
            ),
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    translucent && strong -> EmpireGradients.PanelTranslucentStrong
                    translucent -> EmpireGradients.PanelTranslucent
                    strong -> EmpireGradients.PanelStrong
                    else -> EmpireGradients.Panel
                }
            )
            .border(1.dp, panelBorder, shape),
    ) {
        if (shimmerProgress != null) {
            Spacer(Modifier.matchParentSize().drawWithCache {
                val band = size.width * .28f
                val width = size.width
                val extent = size
                val brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color(0x33FFE4A4), Color.Transparent),
                    start = Offset(-band, 0f),
                    end = Offset(band, size.height * .65f),
                )
                onDrawBehind {
                    // Keeping the animation read in draw avoids recomposing the
                    // quote and controls on every highlight frame.
                    val x = -band + (width + band * 2f) * shimmerProgress.value
                    translate(left = x) {
                        drawRect(brush, topLeft = Offset(-x, 0f), size = extent)
                    }
                }
            })
        }
        content()
    }
}

@Composable
internal fun EmpireGoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textSize: Int = 13,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    leading: (@Composable () -> Unit)? = null,
    minHeight: Dp = 48.dp,
    textColor: Color? = null,
    maxTextLines: Int? = null,
) {
    val compact = LocalDensity.current.fontScale >= 1.2f || LocalConfiguration.current.screenWidthDp < 360
    val resolvedTextLines = maxTextLines ?: if (compact) 2 else 1
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = if (MotionQuality.reducedMotion(LocalContext.current)) null
        else animateFloatAsState(if (pressed && enabled) .96f else 1f, label = "goldButtonPress")
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale?.value ?: 1f; scaleY = scale?.value ?: 1f }
            .clip(RoundedCornerShape(15.dp))
            .background(if (enabled) EmpireGradients.Gold else EmpireGradients.GoldDisabled)
            .border(
                1.dp,
                if (enabled) Color(0xFFFFF4D2).copy(alpha = .75f) else Color.White.copy(alpha = .16f),
                RoundedCornerShape(15.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = minHeight)
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        if (leading != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                leading()
                Text(
                    text = text,
                    color = textColor ?: if (enabled) Color(0xFF1B1204) else EmpireColors.TextPrimary.copy(alpha = .82f),
                    fontWeight = FontWeight.Black,
                    fontSize = textSize.sp,
                    maxLines = resolvedTextLines,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = text,
                color = textColor ?: if (enabled) Color(0xFF1B1204) else EmpireColors.TextPrimary.copy(alpha = .82f),
                fontWeight = FontWeight.Black,
                fontSize = textSize.sp,
                maxLines = resolvedTextLines,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun EmpireBuyTag(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) EmpireGradients.Gold else EmpireGradients.GoldDisabled)
            .border(
                1.dp,
                if (enabled) Color.White.copy(alpha = .35f) else Color.White.copy(alpha = .06f),
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 5.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) Color(0xFF1B1204) else EmpireColors.TextSecondary,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun EmpireStatChip(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xB30A1627))
            .border(1.dp, accent.copy(alpha = .24f), RoundedCornerShape(12.dp))
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        leading?.invoke()
        Text(
            text = label,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun EmpireIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .94f else 1f, label = "iconButtonPress")
    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(EmpireGradients.Panel)
            .border(1.dp, EmpireColors.Gold.copy(alpha = .36f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
        content = { content() },
    )
}

@Composable
internal fun EmpireDockButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    accent: Color = EmpireColors.GoldBright,
    icon: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) .97f else 1f, label = "dockButtonPress")
    val activeAccent = if (highlighted) accent else Color(0xFFFFF0C8)
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (highlighted) {
                    Brush.verticalGradient(listOf(activeAccent.copy(alpha = .16f), Color(0xFF101A28)))
                } else {
                    Brush.verticalGradient(listOf(Color(0x30FFD68A), Color(0xFF101A28)))
                }
            )
            .border(
                1.dp,
                if (highlighted) activeAccent.copy(alpha = .48f) else activeAccent.copy(alpha = .72f),
                RoundedCornerShape(14.dp),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (enabled) activeAccent else EmpireColors.TextSecondary.copy(alpha = .55f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun EmpireSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(3.dp)
                .height(16.dp)
                .background(EmpireGradients.Gold, RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            color = EmpireColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp,
            modifier = Modifier.weight(1f),
        )
        trailing?.let {
            Text(
                text = it,
                color = EmpireColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
internal fun EmpireTabIcon(
    index: Int,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (active) EmpireColors.GoldBright else EmpireColors.TextSecondary.copy(alpha = .82f)
    Canvas(modifier.size(23.dp)) {
        val s = size.minDimension
        val stroke = 2.1.dp.toPx()
        when (index % 4) {
            0 -> {
                drawRoundRect(color, Offset(s * .10f, s * .46f), Size(s * .20f, s * .42f), CornerRadius(s * .035f))
                drawRoundRect(color, Offset(s * .38f, s * .24f), Size(s * .24f, s * .64f), CornerRadius(s * .04f))
                drawRoundRect(color, Offset(s * .70f, s * .38f), Size(s * .20f, s * .50f), CornerRadius(s * .035f))
            }
            1 -> {
                drawCircle(color, s * .15f, Offset(s * .5f, s * .30f), style = Stroke(stroke))
                drawArc(
                    color,
                    200f,
                    140f,
                    false,
                    Offset(s * .18f, s * .47f),
                    Size(s * .64f, s * .46f),
                    style = Stroke(stroke),
                )
            }
            2 -> {
                val p = Path().apply {
                    moveTo(s * .5f, s * .08f)
                    lineTo(s * .86f, s * .29f)
                    lineTo(s * .86f, s * .71f)
                    lineTo(s * .5f, s * .92f)
                    lineTo(s * .14f, s * .71f)
                    lineTo(s * .14f, s * .29f)
                    close()
                }
                drawPath(p, color, style = Stroke(stroke))
                drawCircle(color, s * .11f, Offset(s * .5f, s * .5f))
            }
            else -> {
                val p = Path().apply {
                    moveTo(s * .5f, s * .08f)
                    lineTo(s * .61f, s * .38f)
                    lineTo(s * .92f, s * .40f)
                    lineTo(s * .68f, s * .59f)
                    lineTo(s * .76f, s * .90f)
                    lineTo(s * .5f, s * .72f)
                    lineTo(s * .24f, s * .90f)
                    lineTo(s * .32f, s * .59f)
                    lineTo(s * .08f, s * .40f)
                    lineTo(s * .39f, s * .38f)
                    close()
                }
                drawPath(p, color, style = Stroke(stroke))
                if (active) drawCircle(color, s * .065f, Offset(s * .5f, s * .5f))
            }
        }
    }
}
