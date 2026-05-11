package com.memoryai.features.tasks.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.R
import com.memoryai.core.database.entity.ActionItemWithMemory
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchCheckCircle
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.components.StitchSegmentedControl
import com.memoryai.ui.theme.StitchTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TasksScreen(
    viewModel: TasksViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        StitchBackHeader(
            title = stringResource(R.string.app_name),
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(
                horizontal = StitchTheme.spacing.marginPage,
                vertical = StitchTheme.spacing.stackMd
            ),
            verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                StitchScreenTitle(
                    title = stringResource(R.string.tasks_title),
                    subtitle = stringResource(R.string.tasks_subtitle)
                )
            }

            item {
                StitchSegmentedControl(
                    items = TaskTab.entries,
                    selectedItem = uiState.selectedTab,
                    onItemSelected = viewModel::selectTab,
                    label = { tab ->
                        when (tab) {
                            TaskTab.OPEN -> stringResource(R.string.tasks_tab_open)
                            TaskTab.DONE -> stringResource(R.string.tasks_tab_done)
                        }
                    }
                )
            }

            when (uiState.selectedTab) {
                TaskTab.OPEN -> {
                    if (uiState.openGroups.isEmpty() && !uiState.isLoading) {
                        item { EmptyState(stringResource(R.string.tasks_empty_open)) }
                    } else {
                        uiState.openGroups.forEach { (group, items) ->
                            item(key = "header_$group") {
                                DateGroupHeader(group)
                            }
                            items(items, key = { it.id }) { task ->
                                TaskCard(
                                    item = task,
                                    isDone = false,
                                    onToggle = { viewModel.toggleDone(task.id, false) }
                                )
                            }
                        }
                    }
                }
                TaskTab.DONE -> {
                    if (uiState.doneItems.isEmpty() && !uiState.isLoading) {
                        item { EmptyState(stringResource(R.string.tasks_empty_done)) }
                    } else {
                        items(uiState.doneItems, key = { it.id }) { task ->
                            TaskCard(
                                item = task,
                                isDone = true,
                                onToggle = { viewModel.toggleDone(task.id, true) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(StitchTheme.spacing.bottomSafeZone)) }
        }
    }
}

@Composable
private fun DateGroupHeader(group: TaskDateGroup) {
    val colors = StitchTheme.colors
    val dotColor = when (group) {
        TaskDateGroup.OVERDUE -> colors.error
        TaskDateGroup.TODAY -> colors.primary
        TaskDateGroup.TOMORROW -> colors.primaryContainer
        else -> colors.outlineVariant
    }
    val label = when (group) {
        TaskDateGroup.OVERDUE -> stringResource(R.string.tasks_overdue)
        TaskDateGroup.TODAY -> stringResource(R.string.tasks_today)
        TaskDateGroup.TOMORROW -> stringResource(R.string.tasks_tomorrow)
        TaskDateGroup.THIS_WEEK -> stringResource(R.string.tasks_this_week)
        TaskDateGroup.LATER -> stringResource(R.string.tasks_later)
        TaskDateGroup.NO_DATE -> stringResource(R.string.tasks_no_date)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = StitchTheme.typography.h2,
            color = colors.onSurface
        )
    }
}

@Composable
private fun TaskCard(
    item: ActionItemWithMemory,
    isDone: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val accentColor = resolveAccentColor(item.memoryUrgency, item.memoryCategory, colors)
    val contentAlpha = if (isDone) 0.5f else 1f

    StitchGlassBox(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        alpha = if (isDone) 0.6f else 0.78f
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .matchParentSize()
                .background(accentColor, RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
                .align(Alignment.CenterStart)
        )

        Column(
            modifier = Modifier
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)
                .alpha(contentAlpha)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    item.memoryCategory?.let { cat ->
                        CategoryPill(cat, accentColor)
                    }
                    DateLabel(item.dueDate)
                }
            }

            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackSm))

            Text(
                text = item.text,
                style = StitchTheme.typography.h2,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
            )

            item.memorySummary?.takeIf { it.isNotBlank() }?.let { summary ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = summary,
                    style = StitchTheme.typography.bodySecondary,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                )
            }

            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                StitchCheckCircle(
                    checked = isDone,
                    onToggle = onToggle
                )
            }
        }
    }
}

@Composable
private fun CategoryPill(category: String, accentColor: Color) {
    val displayName = category.replaceFirstChar { it.uppercase() }
    Text(
        text = displayName,
        style = StitchTheme.typography.labelCaps,
        color = accentColor,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(accentColor.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun DateLabel(dueDate: Long?) {
    val colors = StitchTheme.colors
    if (dueDate != null) {
        val formatter = SimpleDateFormat("MMM d", Locale.getDefault())
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = formatter.format(Date(dueDate)),
                style = StitchTheme.typography.metadata,
                color = colors.onSurfaceVariant
            )
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.PushPin,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.tasks_no_date),
                style = StitchTheme.typography.metadata,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = StitchTheme.typography.bodyMain,
            color = StitchTheme.colors.onSurfaceVariant
        )
    }
}

private fun resolveAccentColor(
    urgency: String?,
    category: String?,
    colors: com.memoryai.ui.theme.StitchColors
): Color = when {
    urgency == "high" || urgency == "critical" -> colors.error
    category == "idea" -> colors.tertiary
    category == "task" -> colors.categoryTask
    category == "shopping" -> colors.categoryShopping
    category == "health" -> colors.categoryHealth
    category == "financial" -> colors.categoryFinancial
    else -> colors.primary
}
