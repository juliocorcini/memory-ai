package com.memoryai.features.assistant.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.memoryai.R
import com.memoryai.ui.LocalHazeState
import com.memoryai.ui.theme.StitchTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.HazeMaterials

@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel,
    userPhotoUri: String,
    showSystemBack: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onOpenMemory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val spacing = StitchTheme.spacing
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val hazeState = LocalHazeState.current
    val isKeyboardVisible = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 0.dp

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceInput()
    }

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.size - 1)
        }
    }

    val composerBottomPad = if (isKeyboardVisible) {
        spacing.stackSm
    } else {
        spacing.bottomSafeZone
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        AssistantStitchHeader(
            userPhotoUri = userPhotoUri,
            showSystemBack = showSystemBack,
            onBack = onBack,
            onSearch = onSearch,
            onProfile = onProfile
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(
                start = spacing.marginPage,
                top = spacing.stackLg,
                end = spacing.marginPage,
                bottom = spacing.stackMd
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.stackLg)
        ) {
            items(uiState.messages, key = { it.id }) { message ->
                ChatTurn(
                    message = message,
                    hazeState = hazeState,
                    onSourceClick = { memoryId ->
                        if (memoryId.isNotBlank()) onOpenMemory(memoryId)
                    }
                )
            }
            if (uiState.isThinking) {
                item {
                    ThinkingRow()
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.surface,
                            colors.surface.copy(alpha = 0.9f),
                            Color.Transparent
                        )
                    )
                )
                .padding(top = spacing.stackLg)
                .imePadding()
                .padding(
                    start = spacing.marginPage,
                    end = spacing.marginPage,
                    bottom = composerBottomPad
                )
        ) {
            ComposerBar(
                text = uiState.inputText,
                onTextChange = viewModel::updateInput,
                onSend = {
                    viewModel.sendMessage()
                },
                onVoiceClick = {
                    if (uiState.isListening) {
                        viewModel.stopVoiceInput()
                    } else if (
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        viewModel.startVoiceInput()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                enabled = !uiState.isThinking,
                isListening = uiState.isListening
            )
        }
    }
}

@Composable
private fun AssistantStitchHeader(
    userPhotoUri: String,
    showSystemBack: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val spacing = StitchTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.appBarBackground.copy(alpha = 0.80f))
            .padding(horizontal = spacing.marginPage, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showSystemBack) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.primaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.30f), CircleShape)
                    .clickable(onClick = onProfile),
                contentAlignment = Alignment.Center
            ) {
                if (userPhotoUri.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(userPhotoUri)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = colors.primaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = stringResource(R.string.app_name),
            style = typography.h1.copy(
                letterSpacing = typography.appName.letterSpacing
            ),
            color = colors.primaryContainer,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSearch) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = stringResource(R.string.assistant_search),
                tint = colors.primaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun ChatTurn(
    message: ChatMessage,
    hazeState: HazeState?,
    onSourceClick: (String) -> Unit
) {
    if (message.isUser) {
        UserBubble(message = message, hazeState = hazeState)
    } else {
        AiTurn(message = message, hazeState = hazeState, onSourceClick = onSourceClick)
    }
}

@Composable
private fun UserBubble(message: ChatMessage, hazeState: HazeState?) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val shape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 4.dp,
        bottomEnd = 20.dp,
        bottomStart = 20.dp
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        StitchGlassUserBubble(
            modifier = Modifier.widthIn(max = 320.dp),
            hazeState = hazeState,
            shape = shape,
            borderColor = colors.surfaceVariant
        ) {
            Text(
                text = message.text,
                style = typography.bodyMain,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )
        }
    }
}

@Composable
private fun StitchGlassUserBubble(
    modifier: Modifier = Modifier,
    hazeState: HazeState?,
    shape: RoundedCornerShape,
    borderColor: Color,
    content: @Composable () -> Unit
) {
    val bg = Color.White.copy(alpha = 0.70f)
    Box(
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.05f)
            )
            .clip(shape)
            .then(
                if (hazeState != null) {
                    Modifier.hazeEffect(state = hazeState, style = HazeMaterials.thin())
                } else {
                    Modifier
                }
            )
            .background(bg)
            .border(width = 1.dp, color = borderColor.copy(alpha = 0.6f), shape = shape)
    ) {
        content()
    }
}

@Composable
private fun AiTurn(
    message: ChatMessage,
    hazeState: HazeState?,
    onSourceClick: (String) -> Unit
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val spacing = StitchTheme.spacing
    val bubbleShape = RoundedCornerShape(
        topStart = 4.dp,
        topEnd = 20.dp,
        bottomEnd = 20.dp,
        bottomStart = 20.dp
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(32.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Psychology,
                contentDescription = stringResource(R.string.assistant_ai_avatar),
                tint = colors.onPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.widthIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.stackSm)
        ) {
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 2.dp,
                        shape = bubbleShape,
                        ambientColor = Color.Black.copy(alpha = 0.04f),
                        spotColor = Color.Black.copy(alpha = 0.04f)
                    )
                    .clip(bubbleShape)
                    .then(
                        if (hazeState != null) {
                            Modifier.hazeEffect(state = hazeState, style = HazeMaterials.thin())
                        } else {
                            Modifier
                        }
                    )
                    .background(colors.surfaceContainer)
                    .border(1.dp, Color.Transparent, bubbleShape)
            ) {
                Text(
                    text = message.text,
                    style = typography.bodyMain,
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
            if (message.sources.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.assistant_sources_label),
                        style = typography.metadata,
                        color = colors.outline,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                    message.sources.forEachIndexed { index, label ->
                        val memoryId = message.sourceMemoryIds.getOrNull(index).orEmpty()
                        SourceChip(
                            label = label,
                            enabled = memoryId.isNotBlank(),
                            onClick = { onSourceClick(memoryId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val shape = StitchTheme.shapes.pill
    val modifier = Modifier.fillMaxWidth()
    if (enabled) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = colors.secondaryContainer.copy(alpha = 0.20f),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.secondaryContainer),
            modifier = modifier
        ) {
            SourceChipContent(label = label)
        }
    } else {
        Surface(
            shape = shape,
            color = colors.secondaryContainer.copy(alpha = 0.12f),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.secondaryContainer.copy(alpha = 0.5f)),
            modifier = modifier
        ) {
            SourceChipContent(label = label)
        }
    }
}

@Composable
private fun SourceChipContent(label: String) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Description,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = typography.metadata,
            color = colors.onSurfaceVariant,
            maxLines = 2
        )
    }
}

@Composable
private fun ThinkingRow() {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = colors.primaryContainer
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.assistant_thinking),
            style = typography.metadata,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun ComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onVoiceClick: () -> Unit,
    enabled: Boolean,
    isListening: Boolean
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val recessShape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 2.dp,
                shape = recessShape,
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.04f)
            )
            .clip(recessShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.surfaceVariant, recessShape)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        IconButton(
            onClick = { },
            enabled = false,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.assistant_attach_disabled),
                tint = colors.outline.copy(alpha = 0.5f)
            )
        }
        BasicTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 10.dp, horizontal = 4.dp)
                .heightIn(min = 24.dp, max = 128.dp),
            enabled = enabled,
            textStyle = typography.bodyMain.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primaryContainer),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(
                onSend = { if (text.isNotBlank() && enabled) onSend() }
            ),
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.assistant_input_hint),
                            style = typography.bodyMain,
                            color = colors.outline
                        )
                    }
                    inner()
                }
            }
        )
        IconButton(
            onClick = onVoiceClick,
            enabled = enabled,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (isListening) {
                    stringResource(R.string.assistant_voice_stop)
                } else {
                    stringResource(R.string.assistant_voice_start)
                },
                tint = if (isListening) colors.error else colors.outline
            )
        }
        IconButton(
            onClick = onSend,
            enabled = enabled && text.isNotBlank(),
            modifier = Modifier
                .size(40.dp)
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientColor = colors.primary.copy(alpha = 0.15f),
                    spotColor = colors.primary.copy(alpha = 0.20f)
                )
                .clip(CircleShape)
                .background(
                    if (enabled && text.isNotBlank()) colors.primaryContainer
                    else colors.outlineVariant
                )
        ) {
            Icon(
                imageVector = Icons.Filled.Send,
                contentDescription = stringResource(R.string.assistant_send),
                tint = if (enabled && text.isNotBlank()) colors.onPrimary else colors.outline
            )
        }
    }
}
