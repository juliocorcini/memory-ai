package com.memoryai.features.capture.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memoryai.R
import com.memoryai.features.capture.CaptureUiState
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.theme.StitchTheme
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun CaptureScreen(
    viewModel: CaptureViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val modelsAvailable by viewModel.modelsAvailable.collectAsStateWithLifecycle()

    if (!modelsAvailable) {
        ModelsNotAvailableScreen(onClose = onClose)
        return
    }

    LaunchedEffect(Unit) {
        viewModel.startRecording()
    }
    LaunchedEffect(uiState) {
        if (uiState is CaptureUiState.Saved) {
            delay(450)
            onClose()
        }
    }

    val colors = StitchTheme.colors
    val gradient = Brush.verticalGradient(
        colors = listOf(colors.surface, colors.surfaceContainerLow)
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(gradient)
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = StitchTheme.spacing.marginPage),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.weight(1f))
            VoiceCaptureOrb(
                amplitudeRms = (uiState as? CaptureUiState.Recording)?.amplitudeRms ?: 0f,
                isActive = uiState is CaptureUiState.Recording
            )
            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackLg))
            val durationMs = (uiState as? CaptureUiState.Recording)?.durationMs ?: 0L
            Text(
                text = formatDurationMs(durationMs),
                style = StitchTheme.typography.displayMemory.copy(fontSize = 32.sp),
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
            WaveformBarRow(
                amplitudeRms = (uiState as? CaptureUiState.Recording)?.amplitudeRms ?: 0f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            )
            if (uiState is CaptureUiState.Recording) {
                Spacer(modifier = Modifier.height(StitchTheme.spacing.stackLg))
                RecordingIndicator()
            }
            Spacer(modifier = Modifier.weight(1f))
            when (val s = uiState) {
                is CaptureUiState.Error -> {
                    Text(
                        text = s.message,
                        style = StitchTheme.typography.bodySecondary,
                        color = colors.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = StitchTheme.spacing.stackMd)
                    )
                }
                is CaptureUiState.Saving -> {
                    Text(
                        text = stringResource(R.string.capture_saving),
                        style = StitchTheme.typography.bodySecondary,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = StitchTheme.spacing.stackMd)
                    )
                }
                else -> Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
            }
            Button(
                onClick = { viewModel.stopRecording() },
                enabled = uiState is CaptureUiState.Recording,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = StitchTheme.spacing.stackLg),
                shape = StitchTheme.shapes.card,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimary,
                    disabledContainerColor = colors.surfaceContainerHigh,
                    disabledContentColor = colors.outline
                )
            ) {
                Text(
                    text = stringResource(R.string.capture_done),
                    style = StitchTheme.typography.h2
                )
            }
            OutlinedButton(
                onClick = {
                    viewModel.cancelRecording()
                    onClose()
                },
                enabled = uiState is CaptureUiState.Recording ||
                    uiState is CaptureUiState.Idle ||
                    uiState is CaptureUiState.Error,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = StitchTheme.spacing.stackMd),
                shape = StitchTheme.shapes.card,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = colors.onSurfaceVariant
                )
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = StitchTheme.typography.bodyMain
                )
            }
        }
    }
}

@Composable
private fun VoiceCaptureOrb(
    amplitudeRms: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val pulse = rememberInfiniteTransition(label = "orbPulse")
    val breathe by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val glowBoost = if (isActive) 1f + amplitudeRms * 0.35f else 1f
    val scale = breathe * glowBoost
    Box(
        modifier = modifier.size(220.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(200.dp)
                .scale(scale)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.primaryFixed.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )
        Box(
            modifier = Modifier
                .size(168.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.25f),
                            colors.surfaceTint.copy(alpha = 0.12f)
                        )
                    ),
                    shape = CircleShape
                )
        )
        Box(
            modifier = Modifier
                .size(120.dp)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(colors.primary, colors.surfaceTint)
                    ),
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun WaveformBarRow(
    amplitudeRms: Float,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val tick = rememberInfiniteTransition(label = "wave")
    val phase by tick.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        repeat(28) { index ->
            val wobble = sin(phase + index * 0.35f) * 0.35f + 0.65f
            val h = (8f + amplitudeRms * 52f * wobble).coerceIn(4f, 56f)
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = h.dp)
                    .background(
                        color = colors.primaryContainer.copy(alpha = 0.35f + amplitudeRms * 0.5f),
                        shape = StitchTheme.shapes.small
                    )
            )
        }
    }
}

private fun formatDurationMs(durationMs: Long): String {
    val totalSec = (durationMs / 1000).toInt().coerceAtLeast(0)
    val m = totalSec / 60
    val s = totalSec % 60
    return "%02d:%02d".format(m, s)
}

@Composable
private fun RecordingIndicator(modifier: Modifier = Modifier) {
    val colors = StitchTheme.colors
    val pulse = rememberInfiniteTransition(label = "recPulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recAlpha"
    )
    val dotPhase by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dotPhase"
    )
    val dots = ".".repeat(dotPhase.toInt().coerceIn(0, 3))
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = Color(0xFFEF5350).copy(alpha = alpha),
                        shape = CircleShape
                    )
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.capture_recording_indicator) + dots,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface.copy(alpha = alpha),
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(StitchTheme.spacing.stackSm))
        Text(
            text = stringResource(R.string.capture_will_transcribe),
            style = StitchTheme.typography.metadata,
            color = colors.onSurfaceVariant.copy(alpha = 0.6f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ModelsNotAvailableScreen(onClose: () -> Unit) {
    val colors = StitchTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .padding(horizontal = 24.dp)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.74f) {
            Column(
                modifier = Modifier.padding(StitchTheme.spacing.stackLg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "AI Models Required",
                    style = StitchTheme.typography.h1,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Voice capture requires AI models to be downloaded. Please download the models first.",
                    style = StitchTheme.typography.bodyMain,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(32.dp))
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("Go Back")
                }
            }
        }
    }
}
