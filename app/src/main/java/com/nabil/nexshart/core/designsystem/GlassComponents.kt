package com.nabil.nexshart.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun NexAtmosphereBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val glass = LocalNexGlassColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(glass.background)
            .drawBehind {
                val primaryAlpha = if (glass.isDark) 0.16f else 0.08f
                val secondaryAlpha = if (glass.isDark) 0.14f else 0.06f
                val tertiaryAlpha = if (glass.isDark) 0.08f else 0.04f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.accentPrimary.copy(alpha = primaryAlpha), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.05f),
                        radius = size.width * 0.9f
                    ),
                    radius = size.width * 0.9f,
                    center = Offset(size.width * 0.15f, size.height * 0.05f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.accentSecondary.copy(alpha = secondaryAlpha), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.28f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.92f, size.height * 0.28f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.accentTertiary.copy(alpha = tertiaryAlpha), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.95f),
                        radius = size.width * 0.75f
                    ),
                    radius = size.width * 0.75f,
                    center = Offset(size.width * 0.5f, size.height * 0.95f)
                )
            }
    ) {
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    cornerRadius: Dp = 24.dp,
    borderColor: Color? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalNexGlassColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = if (elevated) {
        Brush.linearGradient(
            colors = listOf(
                glass.glassFillElevated,
                glass.glassFill
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                glass.glassFill,
                glass.glassFill.copy(alpha = if (glass.isDark) 0.55f else 0.85f)
            )
        )
    }
    val strokeBrush = if (borderColor != null) {
        Brush.linearGradient(listOf(borderColor, borderColor.copy(alpha = 0.35f)))
    } else {
        Brush.linearGradient(
            colors = listOf(
                glass.glassBorderHighlight.copy(alpha = if (glass.isDark) 0.35f else 0.25f),
                glass.glassBorder,
                glass.glassBorder.copy(alpha = 0.08f)
            )
        )
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = strokeBrush, shape = shape)
            .then(clickableMod)
            .padding(padding),
        content = content
    )
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    gradient: Boolean = true,
    testTag: String? = null
) {
    val glass = LocalNexGlassColors.current
    val shape = RoundedCornerShape(18.dp)
    val bgBrush = if (gradient && enabled) {
        Brush.horizontalGradient(
            colors = listOf(glass.accentPrimary, glass.accentSecondary)
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                if (enabled) glass.glassFillElevated else glass.glassFill.copy(alpha = 0.4f),
                if (enabled) glass.glassFillElevated else glass.glassFill.copy(alpha = 0.4f)
            )
        )
    }

    val tagMod = if (testTag != null) modifier.testTag(testTag) else modifier

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = if (gradient) Color.White else MaterialTheme.colorScheme.onSurface,
            disabledContentColor = glass.textMuted
        ),
        modifier = tagMod
            .height(52.dp)
            .clip(shape)
            .background(bgBrush)
            .then(
                if (!gradient) Modifier.border(1.dp, glass.glassBorder, shape) else Modifier
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassStatusBadge(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    pulse: Boolean = false
) {
    val glass = LocalNexGlassColors.current
    val infinite = rememberInfiniteTransition(label = "status_pulse")
    val alpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = dotColor.copy(alpha = if (glass.isDark) 0.14f else 0.12f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = if (pulse) alpha else 1f))
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (glass.isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun NexTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.width(4.dp))
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

@Composable
fun LiquidProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 12.dp,
    label: String = "",
    sublabel: String = ""
) {
    val glass = LocalNexGlassColors.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "ring_progress"
    )
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = glass.glassBorder,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        glass.accentPrimary,
                        glass.accentTertiary,
                        glass.accentSecondary,
                        glass.accentPrimary
                    )
                ),
                startAngle = -90f,
                sweepAngle = animated * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MonoMetricLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (sublabel.isNotEmpty()) {
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SpeedSparklineGraph(
    samplesMbps: List<Double>,
    modifier: Modifier = Modifier
) {
    val glass = LocalNexGlassColors.current
    Canvas(modifier = modifier) {
        val gridLines = 3
        for (i in 0..gridLines) {
            val y = size.height * (i.toFloat() / gridLines)
            drawLine(
                color = glass.glassBorder.copy(alpha = 0.45f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }
        if (samplesMbps.size < 2) return@Canvas
        val maxVal = (samplesMbps.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val stepX = size.width / (samplesMbps.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        samplesMbps.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value / maxVal).toFloat().coerceIn(0f, 1f)
            val y = size.height - (normalized * size.height * 0.88f) - size.height * 0.06f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((samplesMbps.size - 1) * stepX, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    glass.accentPrimary.copy(alpha = 0.35f),
                    glass.accentSecondary.copy(alpha = 0.08f),
                    Color.Transparent
                )
            )
        )
        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(
                colors = listOf(glass.accentTertiary, glass.accentPrimary, glass.accentSecondary)
            ),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun ChunkMatrixBar(
    verifiedCount: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    failedIndices: Set<Int> = emptySet()
) {
    val glass = LocalNexGlassColors.current
    Canvas(modifier = modifier.height(10.dp)) {
        val count = totalCount.coerceIn(1, 64)
        val gap = 2.dp.toPx()
        val cellWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val scaledVerified = if (totalCount > 0) {
            ((verifiedCount.toFloat() / totalCount) * count).toInt()
        } else 0

        for (i in 0 until count) {
            val color = when {
                i in failedIndices -> glass.danger
                i < scaledVerified -> glass.accentTertiary
                i == scaledVerified && verifiedCount < totalCount -> glass.accentSecondary
                else -> glass.glassBorder
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (cellWidth + gap), 0f),
                size = Size(cellWidth, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
            )
        }
    }
}

@Composable
fun NexEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val glass = LocalNexGlassColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            glass.accentPrimary.copy(alpha = 0.22f),
                            glass.accentSecondary.copy(alpha = 0.16f)
                        )
                    )
                )
                .border(1.dp, glass.glassBorder, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glass.accentTertiary,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            GlassPillButton(
                text = actionLabel,
                onClick = onAction,
                gradient = true
            )
        }
    }
}
