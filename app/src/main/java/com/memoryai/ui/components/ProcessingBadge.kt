package com.memoryai.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.memoryai.R
import com.memoryai.ui.theme.MemoryAITheme
import com.memoryai.ui.theme.StitchTheme
import kotlin.math.sin

private val PILL_SHAPE = RoundedCornerShape(9999.dp)

@Composable
fun TranscribingBadge(modifier: Modifier = Modifier) {
    val colors = StitchTheme.colors
    val transition = rememberInfiniteTransition(label = "transcribeShimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "transcribeShift"
    )
    val warmA = Color(0xFFFF8A65)
    val warmB = Color(0xFFFFAB40)
    val brush = Brush.linearGradient(
        colors = listOf(
            warmA.copy(alpha = 0.3f),
            warmB.copy(alpha = 0.08f),
            warmA.copy(alpha = 0.3f)
        ),
        start = Offset(shift * 220f, 0f),
        end = Offset(shift * 220f + 180f, 70f)
    )
    Row(
        modifier = modifier
            .clip(PILL_SHAPE)
            .background(brush)
            .border(1.dp, warmA.copy(alpha = 0.15f), PILL_SHAPE)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        MiniWaveformIcon(barColor = warmA.copy(alpha = 0.85f))
        Text(
            text = stringResource(R.string.card_transcribing),
            style = StitchTheme.typography.metadata,
            color = Color(0xFFE65100)
        )
    }
}

@Composable
fun AiProcessingBadge(modifier: Modifier = Modifier) {
    val colors = StitchTheme.colors
    val transition = rememberInfiniteTransition(label = "aiShimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aiShift"
    )
    val sparkleRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkleRotate"
    )
    val brush = Brush.linearGradient(
        colors = listOf(
            colors.primaryFixed.copy(alpha = 0.35f),
            colors.primaryContainer.copy(alpha = 0.08f),
            colors.primaryFixed.copy(alpha = 0.35f)
        ),
        start = Offset(shift * 200f, 0f),
        end = Offset(shift * 200f + 180f, 80f)
    )
    Row(
        modifier = modifier
            .clip(PILL_SHAPE)
            .background(brush)
            .border(1.dp, colors.primaryContainer.copy(alpha = 0.1f), PILL_SHAPE)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = colors.primaryContainer,
            modifier = Modifier
                .size(12.dp)
                .rotate(sparkleRotation)
        )
        Text(
            text = stringResource(R.string.card_ai_analyzing),
            style = StitchTheme.typography.metadata,
            color = colors.primaryContainer
        )
    }
}

@Composable
fun ProcessingBadge(modifier: Modifier = Modifier) {
    AiProcessingBadge(modifier)
}

@Composable
private fun MiniWaveformIcon(
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "miniWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "miniWavePhase"
    )
    Row(
        modifier = modifier.height(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        repeat(4) { i ->
            val h = (3f + sin(phase + i * 1.2f) * 4.5f).coerceIn(2f, 12f)
            Box(
                modifier = Modifier
                    .size(width = 2.dp, height = h.dp)
                    .background(barColor, RoundedCornerShape(1.dp))
            )
        }
    }
}

@Composable
fun CardTranscribingContent(
    audioDurationMs: Int?,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val warmAccent = Color(0xFFFF8A65)
    val transition = rememberInfiniteTransition(label = "cardWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cardWavePhase"
    )
    val textAlpha by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "transcribeTextAlpha"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        repeat(16) { i ->
            val h = (4f + sin(phase + i * 0.45f) * 10f).coerceIn(3f, 22f)
            Box(
                modifier = Modifier
                    .size(width = 2.5.dp, height = h.dp)
                    .background(
                        warmAccent.copy(alpha = 0.35f + sin(phase + i * 0.6f) * 0.25f),
                        RoundedCornerShape(1.dp)
                    )
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.card_transcribing),
        style = StitchTheme.typography.bodySecondary,
        color = Color(0xFFE65100).copy(alpha = textAlpha)
    )
    if (audioDurationMs != null && audioDurationMs > 0) {
        Spacer(modifier = Modifier.height(2.dp))
        val durationSec = audioDurationMs / 1000
        val label = if (durationSec >= 60) "${durationSec / 60} min ${durationSec % 60}s"
        else "${durationSec}s"
        Text(
            text = label,
            style = StitchTheme.typography.metadata,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
fun AiProcessingShimmerLine(modifier: Modifier = Modifier) {
    val colors = StitchTheme.colors
    val transition = rememberInfiniteTransition(label = "shimmerLine")
    val offset by transition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerOffset"
    )
    val brush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to Color.Transparent,
            (offset - 0.15f).coerceIn(0f, 1f) to Color.Transparent,
            offset.coerceIn(0f, 1f) to colors.primaryContainer.copy(alpha = 0.35f),
            (offset + 0.15f).coerceIn(0f, 1f) to Color.Transparent,
            1f to Color.Transparent
        )
    )
    Box(
        modifier = modifier
            .height(2.dp)
            .background(brush, RoundedCornerShape(1.dp))
    )
}

@Preview(showBackground = true)
@Composable
private fun TranscribingBadgePreview() {
    MemoryAITheme { TranscribingBadge() }
}

@Preview(showBackground = true)
@Composable
private fun AiProcessingBadgePreview() {
    MemoryAITheme { AiProcessingBadge() }
}
