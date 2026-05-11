package com.memoryai.features.meeting.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.R
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.theme.StitchTheme

@Composable
fun MeetingScreen(
    viewModel: MeetingViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.liveTranscript.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val context = LocalContext.current
    var micPermissionDenied by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startRecording()
        } else {
            micPermissionDenied = true
        }
    }

    val requestRecording: () -> Unit = {
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            viewModel.startRecording()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        StitchBackHeader(
            title = stringResource(R.string.app_name),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(StitchTheme.spacing.marginPage),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackLg)
        ) {
            StitchScreenTitle(
                title = stringResource(R.string.meeting_title),
                subtitle = stringResource(R.string.meeting_subtitle)
            )

            StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.74f) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when {
                        uiState.isProcessing -> ProcessingState(colors, typography)

                        uiState.isRecording -> RecordingState(
                            elapsedSeconds = uiState.elapsedSeconds,
                            chunkCount = uiState.chunkCount,
                            finalizedTranscript = uiState.finalizedTranscriptSoFar,
                            liveTranscript = liveTranscript,
                            onStop = { viewModel.stopRecording() },
                            colors = colors,
                            typography = typography
                        )

                        uiState.resultMessage != null -> ResultState(
                            message = uiState.resultMessage!!,
                            onClear = { viewModel.clearResult() },
                            colors = colors,
                            typography = typography
                        )

                        else -> IdleState(
                            onStart = requestRecording,
                            colors = colors,
                            typography = typography,
                            permissionDenied = micPermissionDenied
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IdleState(
    onStart: () -> Unit,
    colors: com.memoryai.ui.theme.StitchColors,
    typography: com.memoryai.ui.theme.StitchTypography,
    permissionDenied: Boolean = false
) {
    Icon(
        imageVector = Icons.Filled.Mic,
        contentDescription = null,
        tint = colors.primaryContainer,
        modifier = Modifier.size(64.dp)
    )
    Spacer(modifier = Modifier.height(24.dp))
    Text(
        text = stringResource(R.string.meeting_hint),
        style = typography.bodyMain,
        color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    if (permissionDenied) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.meeting_mic_permission_required),
            style = typography.metadata,
            color = colors.error,
            textAlign = TextAlign.Center
        )
    }
    Spacer(modifier = Modifier.height(32.dp))
    Button(
        onClick = onStart,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimary
        ),
        shape = StitchTheme.shapes.medium
    ) {
        Text(text = stringResource(R.string.meeting_start), style = typography.bodyMain)
    }
}

@Composable
private fun RecordingState(
    elapsedSeconds: Int,
    chunkCount: Int,
    finalizedTranscript: String,
    liveTranscript: String,
    onStop: () -> Unit,
    colors: com.memoryai.ui.theme.StitchColors,
    typography: com.memoryai.ui.theme.StitchTypography
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(120.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(120.dp)
                .scale(pulse),
            shape = CircleShape,
            color = colors.error.copy(alpha = 0.15f)
        ) {}
        Icon(
            imageVector = Icons.Filled.FiberManualRecord,
            contentDescription = stringResource(R.string.meeting_recording),
            tint = colors.error,
            modifier = Modifier.size(48.dp)
        )
    }

    Spacer(modifier = Modifier.height(24.dp))

    val minutes = elapsedSeconds / 60
    val seconds = elapsedSeconds % 60
    Text(
        text = "%02d:%02d".format(minutes, seconds),
        style = typography.h1,
        color = colors.onSurface
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = stringResource(R.string.meeting_chunks, chunkCount),
        style = typography.bodySecondary,
        color = colors.onSurfaceVariant
    )

    Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
    Text(
        text = stringResource(R.string.live_transcript_label),
        style = typography.metadata,
        color = colors.primaryContainer,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(StitchTheme.spacing.stackSm))
    val transcriptScroll = rememberScrollState()
    val cdTranscript = stringResource(R.string.cd_live_transcript)
    val combined = buildString {
        val fin = finalizedTranscript.trimEnd()
        val live = liveTranscript.trim()
        if (fin.isNotEmpty()) append(fin)
        if (fin.isNotEmpty() && live.isNotEmpty()) append("\n\n")
        if (live.isNotEmpty()) append(live)
    }
    val displayText = combined.ifBlank { stringResource(R.string.meeting_live_transcript_placeholder) }
    val usesPlaceholder = combined.isBlank()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp, max = 220.dp)
            .clip(StitchTheme.shapes.cardXl)
            .background(colors.surfaceContainerLow)
            .padding(StitchTheme.spacing.gutterCard)
            .semantics { contentDescription = cdTranscript }
    ) {
        Text(
            text = displayText,
            style = typography.bodySecondary,
            color = if (usesPlaceholder) colors.outline else colors.onSurfaceVariant,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(transcriptScroll)
        )
    }

    Spacer(modifier = Modifier.height(StitchTheme.spacing.stackLg))

    Button(
        onClick = onStop,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.error,
            contentColor = colors.onPrimary
        ),
        shape = StitchTheme.shapes.medium
    ) {
        Icon(
            imageVector = Icons.Filled.Stop,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = stringResource(R.string.meeting_stop),
            style = typography.bodyMain,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun ProcessingState(
    colors: com.memoryai.ui.theme.StitchColors,
    typography: com.memoryai.ui.theme.StitchTypography
) {
    CircularProgressIndicator(
        modifier = Modifier.size(48.dp),
        color = colors.primaryContainer
    )
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = stringResource(R.string.meeting_processing),
        style = typography.bodyMain,
        color = colors.onSurfaceVariant
    )
}

@Composable
private fun ResultState(
    message: String,
    onClear: () -> Unit,
    colors: com.memoryai.ui.theme.StitchColors,
    typography: com.memoryai.ui.theme.StitchTypography
) {
    Text(
        text = message,
        style = typography.bodyMain,
        color = colors.onSurface,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(24.dp))
    Button(
        onClick = onClear,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimary
        ),
        shape = StitchTheme.shapes.medium
    ) {
        Text(text = stringResource(R.string.meeting_start), style = typography.bodyMain)
    }
}
