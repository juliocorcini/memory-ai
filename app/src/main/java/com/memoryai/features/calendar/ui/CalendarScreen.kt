package com.memoryai.features.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.memoryai.R
import com.memoryai.core.model.ActionItem
import com.memoryai.core.model.TimelineEvent
import com.memoryai.navigation.Screen
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.theme.StitchTheme
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    navController: NavController,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .padding(horizontal = StitchTheme.spacing.marginPage),
        contentPadding = PaddingValues(
            top = StitchTheme.spacing.stackMd,
            bottom = StitchTheme.spacing.bottomSafeZone + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
    ) {
        item {
            StitchScreenTitle(
                title = uiState.currentMonth.format(rememberMonthFormatter()),
                subtitle = stringResource(R.string.calendar_upcoming)
            )
        }
        item {
            MonthHeader(
                yearMonth = uiState.currentMonth,
                onPrevious = {
                    viewModel.changeMonth(uiState.currentMonth.minusMonths(1))
                },
                onNext = {
                    viewModel.changeMonth(uiState.currentMonth.plusMonths(1))
                }
            )
        }
        item {
            StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.72f) {
                CalendarMonthGrid(
                    yearMonth = uiState.currentMonth,
                    today = today,
                    selectedDate = uiState.selectedDate,
                    datesWithEvents = uiState.datesWithEvents,
                    onDayClick = { day ->
                        viewModel.selectDate(
                            if (uiState.selectedDate == day) null else day
                        )
                    },
                    modifier = Modifier.padding(StitchTheme.spacing.gutterCard)
                )
            }
        }
        if (uiState.selectedDate != null) {
            item {
                SectionTitle(
                    text = stringResource(
                        R.string.calendar_selected_day,
                        formatSelectedHeading(uiState.selectedDate!!)
                    )
                )
            }
            if (uiState.selectedDateEvents.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.calendar_no_events),
                        style = typography.bodySecondary,
                        color = colors.onSurfaceVariant
                    )
                }
            } else {
                items(
                    items = uiState.selectedDateEvents,
                    key = { it.id }
                ) { event ->
                    CalendarEventRow(
                        event = event,
                        zone = zone,
                        onClick = {
                            navController.navigate(Screen.MemoryDetail.createRoute(event.memoryId))
                        }
                    )
                }
            }
        }
        item {
            SectionTitle(text = stringResource(R.string.calendar_today))
        }
        if (uiState.todayEvents.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.calendar_no_events),
                    style = typography.bodySecondary,
                    color = colors.onSurfaceVariant
                )
            }
        } else {
            items(
                items = uiState.todayEvents,
                key = { "today-${it.id}" }
            ) { event ->
                CalendarEventRow(
                    event = event,
                    zone = zone,
                    onClick = {
                        navController.navigate(Screen.MemoryDetail.createRoute(event.memoryId))
                    }
                )
            }
        }
        item {
            SectionTitle(text = stringResource(R.string.calendar_upcoming))
        }
        if (uiState.upcomingEvents.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.calendar_no_events),
                    style = typography.bodySecondary,
                    color = colors.onSurfaceVariant
                )
            }
        } else {
            items(
                items = uiState.upcomingEvents,
                key = { "up-${it.id}" }
            ) { event ->
                CalendarEventRow(
                    event = event,
                    zone = zone,
                    onClick = {
                        navController.navigate(Screen.MemoryDetail.createRoute(event.memoryId))
                    }
                )
            }
        }
        item {
            SectionTitle(text = stringResource(R.string.calendar_overdue))
        }
        if (uiState.overdueActions.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.calendar_no_overdue),
                    style = typography.bodySecondary,
                    color = colors.onSurfaceVariant
                )
            }
        } else {
            items(
                items = uiState.overdueActions,
                key = { "od-${it.id}" }
            ) { action ->
                OverdueActionRow(
                    action = action,
                    zone = zone,
                    onClick = {
                        navController.navigate(Screen.MemoryDetail.createRoute(action.memoryId))
                    }
                )
            }
        }
    }
}

@Composable
private fun MonthHeader(
    yearMonth: YearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formatter = rememberMonthFormatter()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.calendar_prev_month),
                tint = colors.primaryContainer
            )
        }
        Text(
            text = yearMonth.format(formatter),
            style = typography.h1,
            color = colors.onSurface
        )
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = stringResource(R.string.calendar_next_month),
                tint = colors.primaryContainer
            )
        }
    }
}

@Composable
private fun rememberMonthFormatter(): DateTimeFormatter {
    return remember {
        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    }
}

@Composable
private fun CalendarMonthGrid(
    yearMonth: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate?,
    datesWithEvents: Set<LocalDate>,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf(
                R.string.calendar_dow_sun,
                R.string.calendar_dow_mon,
                R.string.calendar_dow_tue,
                R.string.calendar_dow_wed,
                R.string.calendar_dow_thu,
                R.string.calendar_dow_fri,
                R.string.calendar_dow_sat
            ).forEach { labelRes ->
                Text(
                    text = stringResource(labelRes),
                    style = typography.metadata,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(modifier = Modifier.height(StitchTheme.spacing.stackSm))
        val firstOfMonth = yearMonth.atDay(1)
        val daysInMonth = yearMonth.lengthOfMonth()
        val pad = firstOfMonth.dayOfWeek.value % 7
        val totalCells = ((pad + daysInMonth + 6) / 7) * 7
        Column {
            for (row in 0 until totalCells / 7) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (col in 0 until 7) {
                        val index = row * 7 + col
                        val dayNum = index - pad + 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(StitchTheme.spacing.unit)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dayNum in 1..daysInMonth) {
                                val date = LocalDate.of(yearMonth.year, yearMonth.month, dayNum)
                                val isToday = date == today
                                val isSelected = date == selectedDate
                                val hasEvent = date in datesWithEvents
                                DayCell(
                                    dayNum = dayNum,
                                    isToday = isToday,
                                    isSelected = isSelected,
                                    hasEvent = hasEvent,
                                    onClick = { onDayClick(date) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    dayNum: Int,
    isToday: Boolean,
    isSelected: Boolean,
    hasEvent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val shape = CircleShape
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .then(
                if (isSelected) {
                    Modifier.border(
                        width = 2.dp,
                        color = colors.primaryContainer,
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .padding(StitchTheme.spacing.unit)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    color = if (isToday) colors.primaryContainer.copy(alpha = 0.35f)
                    else Color.Transparent,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dayNum.toString(),
                style = typography.bodyMain,
                color = if (isToday) colors.primary else colors.onSurface,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(
                    if (hasEvent) colors.primaryContainer
                    else Color.Transparent
                )
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = StitchTheme.typography.h2,
        color = StitchTheme.colors.onSurface,
        modifier = Modifier.padding(top = StitchTheme.spacing.stackSm)
    )
}

@Composable
private fun CalendarEventRow(
    event: TimelineEvent,
    zone: ZoneId,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    StitchGlassBox(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        alpha = 0.78f,
        radius = StitchTheme.shapes.card
    ) {
        Row(
            modifier = Modifier.padding(StitchTheme.spacing.gutterCard),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
        ) {
            Icon(
                imageVector = Icons.Outlined.Event,
                contentDescription = null,
                tint = colors.primaryContainer
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = typography.bodyMain,
                    color = colors.onSurface
                )
                Text(
                    text = formatEventTimeLabel(event, zone),
                    style = typography.metadata,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OverdueActionRow(
    action: ActionItem,
    zone: ZoneId,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(StitchTheme.shapes.card)
            .background(colors.errorContainer.copy(alpha = 0.35f))
            .clickable(onClick = onClick)
            .padding(StitchTheme.spacing.gutterCard),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
    ) {
        Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = colors.error
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = action.text,
                style = typography.bodyMain,
                color = colors.onSurface
            )
            val due = action.dueDate
            if (due != null) {
                Text(
                    text = formatDueLabel(due, zone),
                    style = typography.metadata,
                    color = colors.error
                )
            }
        }
    }
}

@Composable
private fun formatEventTimeLabel(event: TimelineEvent, zone: ZoneId): String {
    return if (event.isAllDay) {
        stringResource(R.string.calendar_all_day)
    } else {
        val time = Instant.ofEpochMilli(event.eventDate).atZone(zone).toLocalTime()
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(time)
    }
}

private fun formatDueLabel(dueMillis: Long, zone: ZoneId): String {
    val date = Instant.ofEpochMilli(dueMillis).atZone(zone).toLocalDate()
    return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date)
}

private fun formatSelectedHeading(date: LocalDate): String {
    return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date)
}
