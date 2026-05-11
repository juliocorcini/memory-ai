package com.memoryai.features.reminders.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.R
import com.memoryai.core.model.TimelineEvent
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchCheckCircle
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.theme.StitchTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel,
    onBack: () -> Unit,
    onOpenMemory: (String) -> Unit,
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
                    title = stringResource(R.string.reminders_title),
                    subtitle = stringResource(R.string.reminders_subtitle)
                )
            }

            if (uiState.overdueItems.isNotEmpty()) {
                item {
                    SectionHeader(
                        label = stringResource(R.string.reminders_overdue),
                        dotColor = colors.error
                    )
                }
                items(uiState.overdueItems, key = { it.id }) { event ->
                    OverdueCard(
                        event = event,
                        onSnooze = { viewModel.snooze(event.id) },
                        onDone = { viewModel.markDone(event.id) }
                    )
                }
            }

            if (uiState.upcomingItems.isNotEmpty()) {
                item {
                    SectionHeader(
                        label = stringResource(R.string.reminders_upcoming),
                        dotColor = colors.primaryFixedDim
                    )
                }
                items(uiState.upcomingItems, key = { it.id }) { event ->
                    UpcomingRow(
                        event = event,
                        onToggle = { viewModel.markDone(event.id) },
                        onClick = { onOpenMemory(event.memoryId) }
                    )
                }
            }

            if (uiState.overdueItems.isEmpty() && uiState.upcomingItems.isEmpty() && !uiState.isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_empty_upcoming),
                            style = StitchTheme.typography.bodyMain,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(StitchTheme.spacing.bottomSafeZone)) }
        }
    }
}

@Composable
private fun SectionHeader(label: String, dotColor: androidx.compose.ui.graphics.Color) {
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
            color = StitchTheme.colors.onSurface
        )
    }
}

@Composable
private fun OverdueCard(
    event: TimelineEvent,
    onSnooze: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors

    StitchGlassBox(
        modifier = modifier.fillMaxWidth(),
        alpha = 0.8f
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .matchParentSize()
                .background(colors.error, RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
                .align(Alignment.CenterStart)
        )

        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = colors.error,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${stringResource(R.string.reminders_overdue)} · ${formatRelativeDate(event.eventDate)}",
                    style = StitchTheme.typography.metadata,
                    color = colors.error
                )
            }

            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackSm))

            Text(
                text = event.title,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionPill(
                    icon = Icons.Outlined.Snooze,
                    label = stringResource(R.string.reminders_snooze),
                    backgroundColor = colors.surfaceContainer,
                    contentColor = colors.onSurface,
                    onClick = onSnooze
                )
                ActionPill(
                    icon = Icons.Filled.Check,
                    label = stringResource(R.string.reminders_mark_done),
                    backgroundColor = colors.primary.copy(alpha = 0.1f),
                    contentColor = colors.primary,
                    onClick = onDone
                )
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    backgroundColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = StitchTheme.typography.metadata,
            color = contentColor
        )
    }
}

@Composable
private fun UpcomingRow(
    event: TimelineEvent,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors

    StitchGlassBox(
        modifier = modifier.fillMaxWidth(),
        alpha = 0.6f,
        radius = RoundedCornerShape(12.dp),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StitchCheckCircle(
                checked = false,
                onToggle = onToggle,
                size = 24.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = StitchTheme.typography.bodyMain,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatEventDate(event.eventDate, event.isAllDay),
                    style = StitchTheme.typography.metadata,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatRelativeDate(dateMillis: Long): String {
    val now = Calendar.getInstance()
    val event = Calendar.getInstance().apply { timeInMillis = dateMillis }

    val diffDays = ((now.timeInMillis - event.timeInMillis) / (24 * 60 * 60 * 1000)).toInt()
    return when {
        diffDays <= 1 -> "Yesterday"
        diffDays < 7 -> "$diffDays days ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(dateMillis))
    }
}

private fun formatEventDate(dateMillis: Long, isAllDay: Boolean): String {
    val now = Calendar.getInstance()
    val event = Calendar.getInstance().apply { timeInMillis = dateMillis }

    val sameYear = now.get(Calendar.YEAR) == event.get(Calendar.YEAR)
    val diffDays = ((event.timeInMillis - now.timeInMillis) / (24 * 60 * 60 * 1000)).toInt()

    val dateStr = when {
        diffDays == 0 -> "Today"
        diffDays == 1 -> "Tomorrow"
        sameYear -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(dateMillis))
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(dateMillis))
    }

    return if (isAllDay) {
        dateStr
    } else {
        val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(dateMillis))
        "$dateStr $timeStr"
    }
}
