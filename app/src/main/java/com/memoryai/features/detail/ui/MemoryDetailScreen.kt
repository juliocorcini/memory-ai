package com.memoryai.features.detail.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.memoryai.R
import com.memoryai.core.model.ActionItem
import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.Entity
import com.memoryai.core.model.EntityType
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.TimelineEvent
import com.memoryai.core.model.Urgency
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.memoryDisplayBody
import com.memoryai.ui.components.memoryDisplayText
import com.memoryai.ui.components.memoryDisplayTitle
import com.memoryai.ui.theme.StitchColors
import com.memoryai.ui.theme.StitchTheme
import java.text.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

@Composable
fun MemoryDetailScreen(
    viewModel: MemoryDetailViewModel,
    onBack: () -> Unit,
    onNavigateToMemory: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    val isEditing by viewModel.isEditing.collectAsStateWithLifecycle()
    val editText by viewModel.editText.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }
    val colors = StitchTheme.colors
    val memory = uiState.memory

    LaunchedEffect(deleted) {
        if (deleted) onBack()
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.detail_delete_confirm),
                    style = StitchTheme.typography.bodyMain,
                    color = colors.onSurface
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteMemory()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = colors.primaryContainer
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.onSurfaceVariant
                    )
                }
            },
            containerColor = colors.surfaceContainerLow
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        DetailTopBar(
            onBack = onBack,
            onEdit = if (memory != null) {
                { viewModel.startEditing() }
            } else {
                null
            },
            onDelete = if (memory != null) {
                { showDeleteDialog = true }
            } else {
                null
            }
        )
        if (memory == null) {
            Text(
                text = stringResource(R.string.detail_not_found),
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(StitchTheme.spacing.marginPage)
            )
        } else {
            MemoryDetailContent(
                memory = memory,
                actionItems = uiState.actionItems,
                entities = uiState.entities,
                timelineEvents = uiState.timelineEvents,
                chains = uiState.relatedChains,
                isEditing = isEditing,
                editText = editText,
                onEditTextChange = viewModel::updateEditText,
                onCancelEdit = viewModel::cancelEditing,
                onSaveReprocess = viewModel::saveAndReprocess,
                onStartEdit = viewModel::startEditing,
                onToggleAction = { viewModel.toggleActionDone(it) },
                onChainClick = onNavigateToMemory,
                similarMemories = uiState.similarMemories
            )
        }
    }
}

@Composable
private fun DetailTopBar(
    onBack: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    StitchBackHeader(
        title = stringResource(R.string.app_name),
        onBack = onBack,
        modifier = modifier,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                onEdit?.let { edit ->
                    IconButton(onClick = edit) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.detail_edit_memory),
                            tint = colors.primaryContainer
                        )
                    }
                }
                onDelete?.let { delete ->
                    IconButton(onClick = delete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.detail_delete_memory),
                            tint = colors.primaryContainer
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun MemoryDetailContent(
    memory: Memory,
    actionItems: List<ActionItem>,
    entities: List<Entity>,
    timelineEvents: List<TimelineEvent>,
    chains: List<ChainDisplay>,
    similarMemories: List<SimilarMemoryDisplay>,
    isEditing: Boolean,
    editText: String,
    onEditTextChange: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onSaveReprocess: () -> Unit,
    onStartEdit: () -> Unit,
    onToggleAction: (String) -> Unit,
    onChainClick: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val displayTitle = memory.memoryDisplayTitle()
    val displayText = memory.memoryDisplayText()
    val displayBody = memory.memoryDisplayBody()
    val photoPath = memory.photoPath?.takeIf { it.isNotBlank() }
    val pendingActionCount = actionItems.count { it.isPendingLike() }
    val deadline = resolveDeadline(actionItems, timelineEvents, System.currentTimeMillis())

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            top = 12.dp,
            end = 20.dp,
            bottom = StitchTheme.spacing.stackMd
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (photoPath != null) {
            item {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(java.io.File(photoPath))
                        .build(),
                    contentDescription = "Photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }
        item {
            MemorySummaryCard(
                memory = memory,
                displayTitle = displayTitle,
                displayText = displayText,
                displayBody = displayBody,
                entities = entities,
                isEditing = isEditing,
                editText = editText,
                onEditTextChange = onEditTextChange,
                onCancelEdit = onCancelEdit,
                onSaveReprocess = onSaveReprocess
            )
        }
        if (deadline != null) {
            item {
                DeadlineCard(deadline = deadline)
            }
        }
        if (actionItems.isNotEmpty()) {
            item { ActionsHeader(pendingActionCount = pendingActionCount) }
            items(items = actionItems, key = { it.id }) { item ->
                ActionRow(item = item, onToggle = { onToggleAction(item.id) })
            }
        }
        if (entities.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.detail_entities_title)) }
            item {
                WrapRow(
                    horizontalGap = StitchTheme.spacing.stackSm,
                    verticalGap = StitchTheme.spacing.stackSm
                ) {
                    entities.forEach { entity ->
                        EntityChip(entity = entity)
                    }
                }
            }
        }
        item { DetailsCard(memory = memory) }
        if (chains.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.detail_chains_title)) }
            items(items = chains, key = { it.chainId }) { chain ->
                ChainRow(
                    chain = chain,
                    onClick = { onChainClick?.invoke(chain.otherMemoryId) }
                )
            }
        }
        if (similarMemories.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.detail_similar_title)) }
            items(items = similarMemories, key = { it.id }) { similar ->
                StitchGlassBox(
                    modifier = Modifier.fillMaxWidth(),
                    alpha = 0.68f,
                    radius = StitchTheme.shapes.card
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onChainClick?.invoke(similar.id) }
                            .padding(StitchTheme.spacing.gutterCard),
                        verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
                    ) {
                        Text(
                            text = similar.preview,
                            style = typography.bodySecondary,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        MemoryCategoryPill(category = MemoryCategory.fromJson(similar.category))
                    }
                }
            }
        }
        if (!isEditing) {
            item {
                OutlinedButton(
                    onClick = onStartEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    border = BorderStroke(1.dp, colors.primaryContainer),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = colors.primaryContainer
                    ),
                    shape = StitchTheme.shapes.card
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(StitchTheme.spacing.stackSm))
                    Text(
                        text = stringResource(R.string.detail_edit_memory),
                        style = typography.bodyMain.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd)) }
    }
}

@Composable
private fun MemorySummaryCard(
    memory: Memory,
    displayTitle: String,
    displayText: String,
    displayBody: String,
    entities: List<Entity>,
    isEditing: Boolean,
    editText: String,
    onEditTextChange: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onSaveReprocess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography

    StitchGlassBox(
        modifier = modifier.fillMaxWidth(),
        alpha = 0.82f,
        radius = StitchTheme.shapes.card,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(StitchTheme.shapes.card)
                        .background(colors.primaryFixed.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = null,
                        tint = colors.primaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
                DetailPill(
                    icon = null,
                    text = stringResource(R.string.detail_memory_badge),
                    contentColor = colors.primaryContainer,
                    backgroundColor = colors.primaryFixed.copy(alpha = 0.45f)
                )
            }

            if (isEditing) {
                if (displayTitle.isNotBlank()) {
                    Text(
                        text = displayTitle,
                        style = typography.h2,
                        color = colors.onSurface
                    )
                }
                OutlinedTextField(
                    value = editText,
                    onValueChange = onEditTextChange,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = typography.bodyMain,
                    shape = StitchTheme.shapes.medium,
                    minLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primaryContainer,
                        unfocusedBorderColor = colors.outlineVariant,
                        cursorColor = colors.primaryContainer,
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        focusedContainerColor = colors.surfaceContainerLow,
                        unfocusedContainerColor = colors.surfaceContainerLow
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
                ) {
                    OutlinedButton(
                        onClick = onCancelEdit,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colors.primaryContainer
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = typography.bodyMain
                        )
                    }
                    Button(
                        onClick = onSaveReprocess,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimary
                        ),
                        shape = StitchTheme.shapes.medium
                    ) {
                        Text(
                            text = stringResource(R.string.detail_save_reprocess),
                            style = typography.bodyMain
                        )
                    }
                }
            } else {
                if (displayTitle.isNotBlank()) {
                    Text(
                        text = displayTitle,
                        style = typography.h2,
                        color = colors.onSurface
                    )
                }
                if (displayBody.isNotBlank()) {
                    Text(
                        text = highlightedMemoryText(
                            text = displayText,
                            entities = entities,
                            highlightColor = colors.primaryContainer
                        ),
                        style = typography.bodyMain,
                        color = colors.onSurface
                    )
                }
            }

            WrapRow(
                horizontalGap = 8.dp,
                verticalGap = 8.dp
            ) {
                MemoryCategoryPill(category = memory.category)
                UrgencyPill(urgency = memory.urgency)
            }
        }
    }
}

@Composable
private fun DeadlineCard(
    deadline: DeadlineDisplay,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography

    StitchGlassBox(
        modifier = modifier.fillMaxWidth(),
        alpha = 0.82f,
        radius = StitchTheme.shapes.card,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(StitchTheme.shapes.card)
                    .background(colors.primaryFixed.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    tint = colors.primaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.detail_deadline_title),
                        style = typography.bodySecondary.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    DetailPill(
                        icon = Icons.Outlined.AccessTime,
                        text = stringResource(R.string.detail_status_pending),
                        contentColor = Color(0xFFE67300),
                        backgroundColor = colors.tertiaryFixed.copy(alpha = 0.45f),
                        horizontalPadding = 8.dp,
                        verticalPadding = 5.dp
                    )
                }
                Text(
                    text = formatLargeDate(deadline.timestamp),
                    style = typography.displayMemory.copy(
                        fontSize = 24.sp,
                        lineHeight = 30.sp
                    ),
                    color = colors.primaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.detail_deadline_subtitle),
                    style = typography.bodySecondary.copy(textDecoration = TextDecoration.Underline),
                    color = colors.outline
                )
            }
        }
    }
}

@Composable
private fun ActionsHeader(pendingActionCount: Int) {
    val colors = StitchTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionHeader(text = stringResource(R.string.detail_actions_title))
        if (pendingActionCount > 0) {
            Text(
                text = pluralStringResource(
                    R.plurals.detail_pending_action_count,
                    pendingActionCount,
                    pendingActionCount
                ),
                style = StitchTheme.typography.bodySecondary,
                color = colors.primaryContainer
            )
        }
    }
}

@Composable
private fun EntityChip(entity: Entity) {
    val colors = StitchTheme.colors
    DetailPill(
        icon = entityTypeIcon(entity.type),
        text = entity.value,
        contentColor = colors.primaryContainer,
        backgroundColor = colors.surfaceContainerLowest.copy(alpha = 0.45f),
        borderColor = colors.primaryContainer.copy(alpha = 0.18f),
        horizontalPadding = 10.dp,
        verticalPadding = 7.dp,
        modifier = Modifier.widthIn(max = 220.dp)
    )
}

@Composable
private fun DetailsCard(
    memory: Memory,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    StitchGlassBox(
        modifier = modifier.fillMaxWidth(),
        alpha = 0.82f,
        radius = StitchTheme.shapes.card,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = stringResource(R.string.detail_metadata_title),
                style = StitchTheme.typography.h2,
                color = colors.onSurface
            )
            DetailInfoRow(
                icon = sourceIcon(memory.source),
                label = stringResource(R.string.detail_source_prefix),
                value = sourceLabel(memory.source)
            )
            DetailDivider()
            DetailInfoRow(
                icon = Icons.Outlined.AccessTime,
                label = stringResource(R.string.detail_created_prefix),
                value = formatDetailDateTime(memory.createdAt)
            )
            val location = memory.locationName
            if (!location.isNullOrBlank()) {
                DetailDivider()
                DetailInfoRow(
                    icon = Icons.Outlined.LocationOn,
                    label = stringResource(R.string.detail_location_prefix),
                    value = location,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    val colors = StitchTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primaryContainer,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = buildAnnotatedString {
                pushStyle(
                    SpanStyle(
                        color = colors.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                append(label)
                append(" ")
                pop()
                append(value)
            },
            style = StitchTheme.typography.bodySecondary,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 34.dp),
        color = StitchTheme.colors.outlineVariant.copy(alpha = 0.70f)
    )
}

@Composable
private fun MemoryCategoryPill(category: MemoryCategory) {
    val colors = StitchTheme.colors
    val tint = categoryColor(category, colors)
    DetailPill(
        icon = categoryIcon(category),
        text = detailCategoryLabel(category),
        contentColor = tint,
        backgroundColor = tint.copy(alpha = 0.12f),
        horizontalPadding = 12.dp,
        verticalPadding = 7.dp
    )
}

@Composable
private fun UrgencyPill(urgency: Urgency) {
    if (urgency == Urgency.NONE) return
    val colors = StitchTheme.colors
    val (contentColor, backgroundColor) = when (urgency) {
        Urgency.HIGH -> colors.error to colors.errorContainer.copy(alpha = 0.55f)
        Urgency.MEDIUM -> Color(0xFFF59E0B) to colors.tertiaryFixed.copy(alpha = 0.45f)
        Urgency.LOW -> colors.categoryShopping to colors.secondaryFixed.copy(alpha = 0.45f)
        Urgency.NONE -> Color.Transparent to Color.Transparent
    }
    DetailPill(
        icon = Icons.Outlined.Flag,
        text = urgencyLabel(urgency),
        contentColor = contentColor,
        backgroundColor = backgroundColor,
        horizontalPadding = 12.dp,
        verticalPadding = 7.dp
    )
}

@Composable
private fun DetailPill(
    icon: ImageVector?,
    text: String,
    contentColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    horizontalPadding: Dp = 10.dp,
    verticalPadding: Dp = 6.dp
) {
    val shape = StitchTheme.shapes.medium
    val borderModifier = borderColor?.let {
        Modifier.border(1.dp, it, shape)
    } ?: Modifier
    Row(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .then(borderModifier)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = text,
            style = StitchTheme.typography.bodySecondary.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = StitchTheme.typography.h2,
        color = StitchTheme.colors.onSurface
    )
}

@Composable
private fun ActionRow(
    item: ActionItem,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val isDone = item.status == ActionStatus.DONE
    StitchGlassBox(
        modifier = modifier.fillMaxWidth(),
        alpha = 0.82f,
        radius = StitchTheme.shapes.card,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionCheckbox(
                checked = isDone,
                onClick = onToggle,
                contentDescription = stringResource(
                    if (isDone) {
                        R.string.detail_action_mark_pending
                    } else {
                        R.string.detail_action_mark_done
                    },
                    item.text
                )
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.text,
                    style = typography.bodyMain.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isDone) colors.onSurfaceVariant else colors.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                val dueDate = item.dueDate
                if (dueDate != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = colors.outline,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.detail_action_due_date,
                                formatLargeDate(dueDate)
                            ),
                            style = typography.metadata,
                            color = colors.outline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionCheckbox(
    checked: Boolean,
    onClick: () -> Unit,
    contentDescription: String
) {
    val colors = StitchTheme.colors
    Box(
        modifier = Modifier
            .size(48.dp)
            .semantics {
                this.contentDescription = contentDescription
            }
            .clickable(
                role = Role.Checkbox,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(StitchTheme.shapes.medium)
                .background(
                    if (checked) colors.primaryContainer else Color.Transparent
                )
                .border(
                    width = 2.dp,
                    color = colors.primaryContainer,
                    shape = StitchTheme.shapes.medium
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ChainRow(
    chain: ChainDisplay,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    StitchGlassBox(
        modifier = modifier.fillMaxWidth(),
        alpha = 0.68f,
        radius = StitchTheme.shapes.card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(StitchTheme.spacing.gutterCard),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = null,
                tint = colors.primaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chain.otherMemoryPreview,
                    style = typography.bodySecondary,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chainTypeLabel(chain.relationshipType),
                        style = typography.metadata,
                        color = colors.primaryContainer
                    )
                    chain.description?.let {
                        Text(
                            text = it,
                            style = typography.metadata,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun sourceLabel(source: MemorySource): String = when (source) {
    MemorySource.VOICE -> stringResource(R.string.source_voice)
    MemorySource.TEXT -> stringResource(R.string.source_text)
    MemorySource.SHARE -> stringResource(R.string.source_share)
    MemorySource.PHOTO -> stringResource(R.string.source_photo)
}

private data class DeadlineDisplay(
    val timestamp: Long
)

private fun resolveDeadline(
    actionItems: List<ActionItem>,
    timelineEvents: List<TimelineEvent>,
    nowMillis: Long
): DeadlineDisplay? {
    val actionDueDate = actionItems
        .firstOrNull { it.isPendingLike() && it.dueDate != null }
        ?.dueDate
    if (actionDueDate != null) {
        return DeadlineDisplay(timestamp = actionDueDate)
    }

    return timelineEvents
        .firstOrNull { it.eventDate > nowMillis }
        ?.let { DeadlineDisplay(timestamp = it.eventDate) }
}

private fun ActionItem.isPendingLike(): Boolean =
    status != ActionStatus.DONE && status != ActionStatus.CANCELLED

private fun highlightedMemoryText(
    text: String,
    entities: List<Entity>,
    highlightColor: Color
): AnnotatedString {
    val validRanges = entities
        .mapNotNull { entity ->
            val start = entity.startPos
            val end = entity.endPos
            if (start != null && end != null && start >= 0 && end <= text.length && start < end) {
                start to end
            } else {
                null
            }
        }
        .sortedWith(compareBy({ it.first }, { it.second }))

    var lastEnd = 0
    return buildAnnotatedString {
        append(text)
        validRanges.forEach { (start, end) ->
            if (start >= lastEnd) {
                addStyle(
                    style = SpanStyle(
                        color = highlightColor,
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = start,
                    end = end
                )
                lastEnd = end
            }
        }
    }
}

@Composable
private fun detailCategoryLabel(category: MemoryCategory): String = stringResource(
    when (category) {
        MemoryCategory.TASK -> R.string.detail_category_task
        MemoryCategory.IDEA -> R.string.detail_category_idea
        MemoryCategory.PERSON -> R.string.detail_category_person
        MemoryCategory.EVENT -> R.string.detail_category_event
        MemoryCategory.HEALTH -> R.string.detail_category_health
        MemoryCategory.FINANCIAL -> R.string.detail_category_financial
        MemoryCategory.SHOPPING -> R.string.detail_category_shopping
        MemoryCategory.LOCATION -> R.string.detail_category_location
        MemoryCategory.LEARNING -> R.string.detail_category_learning
        MemoryCategory.GENERAL -> R.string.detail_category_general
    }
)

private fun categoryIcon(category: MemoryCategory): ImageVector = when (category) {
    MemoryCategory.TASK -> Icons.Outlined.TaskAlt
    MemoryCategory.IDEA -> Icons.Outlined.LocalOffer
    MemoryCategory.PERSON -> Icons.Outlined.Person
    MemoryCategory.EVENT -> Icons.Outlined.Event
    MemoryCategory.HEALTH -> Icons.Outlined.LocalOffer
    MemoryCategory.FINANCIAL -> Icons.Outlined.AttachMoney
    MemoryCategory.SHOPPING -> Icons.Outlined.ShoppingCart
    MemoryCategory.LOCATION -> Icons.Outlined.LocationOn
    MemoryCategory.LEARNING -> Icons.Outlined.School
    MemoryCategory.GENERAL -> Icons.Outlined.LocalOffer
}

private fun categoryColor(category: MemoryCategory, colors: StitchColors): Color = when (category) {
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

private fun entityTypeIcon(type: EntityType): ImageVector = when (type) {
    EntityType.PERSON -> Icons.Outlined.Person
    EntityType.PLACE -> Icons.Outlined.LocationOn
    EntityType.AMOUNT -> Icons.Outlined.AttachMoney
    EntityType.DATE -> Icons.Outlined.CalendarToday
    EntityType.PRODUCT -> Icons.Outlined.LocalOffer
    EntityType.ORGANIZATION -> Icons.Outlined.AccountBalance
    EntityType.PHONE -> Icons.Outlined.Phone
    EntityType.EMAIL -> Icons.Outlined.Email
}

@Composable
private fun urgencyLabel(urgency: Urgency): String = stringResource(
    when (urgency) {
        Urgency.HIGH -> R.string.detail_urgency_high
        Urgency.MEDIUM -> R.string.detail_urgency_medium
        Urgency.LOW -> R.string.detail_urgency_low
        Urgency.NONE -> R.string.detail_urgency_none
    }
)

private fun sourceIcon(source: MemorySource): ImageVector = when (source) {
    MemorySource.VOICE -> Icons.Filled.Mic
    MemorySource.TEXT -> Icons.Outlined.LocalOffer
    MemorySource.SHARE -> Icons.Outlined.ChevronRight
    MemorySource.PHOTO -> Icons.Outlined.LocalOffer
}

private fun formatLargeDate(timestamp: Long): String {
    val locale = Locale.getDefault()
    val zonedDate = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
    return DateTimeFormatter.ofPattern("dd MMM yyyy", locale)
        .format(zonedDate)
        .replace(".", "")
        .lowercase(locale)
}

private fun formatDetailDateTime(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
        .format(Date(timestamp))

@Composable
private fun WrapRow(
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 8.dp,
    verticalGap: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val horizontalGapPx = horizontalGap.roundToPx()
        val verticalGapPx = verticalGap.roundToPx()
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val placeables = measurables.map {
            it.measure(constraints.copy(minWidth = 0))
        }
        val positions = mutableListOf<Pair<Int, Int>>()
        var x = 0
        var y = 0
        var rowHeight = 0
        var layoutWidth = 0

        placeables.forEach { placeable ->
            if (x > 0 && x + placeable.width > maxWidth) {
                y += rowHeight + verticalGapPx
                x = 0
                rowHeight = 0
            }

            positions += x to y
            layoutWidth = maxOf(layoutWidth, x + placeable.width)
            x += placeable.width + horizontalGapPx
            rowHeight = maxOf(rowHeight, placeable.height)
        }

        val measuredWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            layoutWidth.coerceAtLeast(constraints.minWidth)
        }
        val measuredHeight = (y + rowHeight).coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(measuredWidth, measuredHeight) {
            placeables.forEachIndexed { index, placeable ->
                val (placeX, placeY) = positions[index]
                placeable.placeRelative(placeX, placeY)
            }
        }
    }
}

@Composable
private fun chainTypeLabel(type: String): String = when (type) {
    "related" -> stringResource(R.string.chain_related)
    "conflicts" -> stringResource(R.string.chain_conflicts)
    "updates" -> stringResource(R.string.chain_updates)
    "follows_up" -> stringResource(R.string.chain_follows_up)
    "pattern" -> stringResource(R.string.chain_pattern)
    else -> type
}
