package com.memoryai.ui.components

import android.text.format.DateUtils
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.memoryai.R
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.model.Urgency
import com.memoryai.ui.theme.MemoryAITheme
import com.memoryai.ui.theme.StitchColors
import com.memoryai.ui.theme.StitchTheme
import java.io.File

enum class MemoryCardAction {
    EDIT, DELETE, REPROCESS, SHARE
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MemoryCard(
    memory: Memory,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onAction: ((MemoryCardAction) -> Unit)? = null
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lift by animateDpAsState(
        targetValue = if (pressed) (-3).dp else 0.dp,
        animationSpec = tween(durationMillis = 120),
        label = "memoryCardLift"
    )
    val fullText = memory.memoryDisplayText()
    val title = remember(memory.title, fullText) { memory.memoryDisplayTitle() }
    val body = remember(memory.title, fullText) { memory.memoryDisplayBody() }
    val relative = remember(memory.createdAt) {
        DateUtils.getRelativeTimeSpanString(
            memory.createdAt,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }
    val isActivelyProcessing = memory.processingStatus !in TERMINAL_STATUSES
    val isTranscribingVoice = isActivelyProcessing
        && memory.source == MemorySource.VOICE
        && isVoicePlaceholder(memory.rawText)
    val isAiProcessing = isActivelyProcessing && !isTranscribingVoice

    val barColor = when {
        isTranscribingVoice -> Color(0xFFFF8A65)
        isAiProcessing -> colors.primaryContainer
        else -> categoryBarColor(memory.category, colors)
    }

    val isSplitChild = memory.parentSessionId != null
    val hasPhoto = !memory.photoPath.isNullOrBlank()
    val haptic = LocalHapticFeedback.current
    var showMenu by remember { mutableStateOf(false) }

    Box {
        Surface(
            modifier = modifier
                .offset(y = lift)
                .shadow(
                    elevation = 6.dp,
                    shape = StitchTheme.shapes.cardXl,
                    ambientColor = Color.Black.copy(alpha = 0.04f),
                    spotColor = Color.Black.copy(alpha = 0.04f)
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                    onLongClick = {
                        if (onAction != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMenu = true
                        }
                    }
                ),
            shape = StitchTheme.shapes.cardXl,
            color = Color.White.copy(alpha = 0.8f)
        ) {
            Box(
                modifier = Modifier
                    .border(
                        width = if (isSplitChild) 1.5.dp else 1.dp,
                        color = if (isSplitChild) colors.primaryContainer.copy(alpha = 0.4f)
                        else Color.White.copy(alpha = 0.5f),
                        shape = StitchTheme.shapes.cardXl
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(StitchTheme.spacing.gutterCard)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(3.dp)
                            .background(barColor, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(StitchTheme.spacing.stackMd))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
                    ) {
                        if (isTranscribingVoice) {
                            TranscribingBadge()
                            CardTranscribingContent(
                                audioDurationMs = memory.audioDurationMs
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
                            ) {
                                CategoryBadge(category = memory.category)
                                if (isSplitChild) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier
                                            .background(
                                                colors.primaryContainer.copy(alpha = 0.15f),
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Link,
                                            contentDescription = null,
                                            tint = colors.primaryContainer,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.memory_card_multi_note),
                                            style = typography.metadata,
                                            color = colors.primaryContainer
                                        )
                                    }
                                }
                                if (isAiProcessing) {
                                    AiProcessingBadge()
                                }
                            }
                            if (hasPhoto) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(File(memory.photoPath!!))
                                        .build(),
                                    contentDescription = "Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            if (title.isNotBlank()) {
                                Text(
                                    text = title,
                                    style = typography.h2,
                                    color = colors.onSurface,
                                    maxLines = 2
                                )
                            }
                            if (body.isNotBlank()) {
                                Text(
                                    text = body,
                                    style = typography.bodySecondary,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = relative,
                                    style = typography.metadata,
                                    color = colors.onSurfaceVariant
                                )
                                if (!isTranscribingVoice) {
                                    UrgencyIndicator(urgency = memory.urgency)
                                }
                            }
                            if (memory.source == MemorySource.VOICE && memory.audioDurationMs != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Link,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${memory.audioDurationMs / 60000} min",
                                        style = typography.metadata.copy(fontSize = 10.sp),
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (isAiProcessing) {
                            AiProcessingShimmerLine(modifier = Modifier.fillMaxWidth())
                        }
                        if (!isTranscribingVoice && !isAiProcessing && memory.hasActions) {
                            Text(
                                text = stringResource(R.string.memory_card_actions_hint),
                                style = typography.labelCaps,
                                color = colors.primaryContainer
                            )
                        }
                    }
                }
            }
        }

        if (showMenu && onAction != null) {
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit)) },
                    onClick = {
                        showMenu = false
                        onAction(MemoryCardAction.EDIT)
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_reprocess)) },
                    onClick = {
                        showMenu = false
                        onAction(MemoryCardAction.REPROCESS)
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_share)) },
                    onClick = {
                        showMenu = false
                        onAction(MemoryCardAction.SHARE)
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_delete), color = Color(0xFFF44336)) },
                    onClick = {
                        showMenu = false
                        onAction(MemoryCardAction.DELETE)
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFF44336), modifier = Modifier.size(20.dp))
                    }
                )
            }
        }
    }
}

private val TERMINAL_STATUSES = setOf(
    ProcessingStatus.DONE,
    ProcessingStatus.FAILED,
    ProcessingStatus.SAVED
)

private val VOICE_PLACEHOLDER_TOKENS = setOf("voice note", "voice memo", "")

private fun isVoicePlaceholder(text: String): Boolean =
    text.trim().lowercase() in VOICE_PLACEHOLDER_TOKENS

internal fun Memory.memoryDisplayText(): String =
    processedText?.takeIf { it.isNotBlank() }?.trim() ?: rawText.trim()

internal fun Memory.memoryDisplayTitle(maxChars: Int = 80): String {
    val explicitTitle = title.trim()
    if (explicitTitle.isNotBlank()) return explicitTitle
    return fallbackTitleFrom(memoryDisplayText(), maxChars)
}

internal fun Memory.memoryDisplayBody(): String {
    val text = memoryDisplayText()
    val displayTitle = memoryDisplayTitle()
    return if (text == displayTitle) "" else text
}

internal fun Memory.memoryShareText(): String {
    val displayTitle = memoryDisplayTitle()
    val body = memoryDisplayText()
    return when {
        displayTitle.isBlank() -> body
        body.isBlank() || body == displayTitle -> displayTitle
        else -> "$displayTitle\n\n$body"
    }
}

private fun fallbackTitleFrom(text: String, maxChars: Int): String {
    val compact = compactWhitespace(text)
    if (compact.length <= maxChars) return compact
    val breakpoint = compact.lastIndexOf(' ', startIndex = maxChars)
        .takeIf { it >= 24 }
        ?: maxChars
    return compact.take(breakpoint).trimEnd() + "..."
}

private fun compactWhitespace(text: String): String = buildString(text.length) {
    var pendingSpace = false
    for (char in text.trim()) {
        if (char.isWhitespace()) {
            pendingSpace = isNotEmpty()
        } else {
            if (pendingSpace) append(' ')
            append(char)
            pendingSpace = false
        }
    }
}

private fun categoryBarColor(category: MemoryCategory, colors: StitchColors): Color =
    when (category) {
        MemoryCategory.TASK -> colors.categoryTask
        MemoryCategory.IDEA -> colors.categoryIdea
        MemoryCategory.PERSON -> colors.categoryPerson
        MemoryCategory.EVENT -> colors.categoryEvent
        MemoryCategory.HEALTH -> colors.categoryHealth
        MemoryCategory.FINANCIAL -> colors.categoryFinancial
        MemoryCategory.SHOPPING -> colors.categoryShopping
        MemoryCategory.LOCATION -> colors.categoryLocation
        MemoryCategory.LEARNING -> colors.categoryLearning
        MemoryCategory.GENERAL -> colors.categoryGeneral
    }

@Preview(showBackground = true)
@Composable
private fun MemoryCardPreview() {
    MemoryAITheme {
        MemoryCard(
            memory = Memory(
                id = "1",
                rawText = "Pick up groceries after work",
                category = MemoryCategory.SHOPPING,
                urgency = Urgency.MEDIUM,
                hasActions = true,
                processingStatus = ProcessingStatus.DONE,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            ),
            modifier = Modifier.padding(16.dp)
        )
    }
}
