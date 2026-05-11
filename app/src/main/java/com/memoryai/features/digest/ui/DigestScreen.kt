package com.memoryai.features.digest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.R
import com.memoryai.core.model.MemoryCategory
import com.memoryai.ui.LocalHazeState
import com.memoryai.ui.theme.StitchColors
import com.memoryai.ui.theme.StitchSpacing
import com.memoryai.ui.theme.StitchTheme
import com.memoryai.ui.theme.StitchTypography
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.HazeMaterials
import dev.chrisbanes.haze.rememberHazeState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DigestScreen(
    viewModel: DigestViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onMemoryClick: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val spacing = StitchTheme.spacing

    val hazeFromParent = LocalHazeState.current
    val ownHaze = rememberHazeState()
    val hazeState = hazeFromParent ?: ownHaze

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.appBarBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DigestTopBar(onBack = onBack)
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    uiState.isEmpty && !uiState.isGenerating -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(spacing.marginPage),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.digests_empty),
                                style = typography.bodyMain,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                horizontal = spacing.marginPage,
                                vertical = spacing.stackLg
                            ),
                            verticalArrangement = Arrangement.spacedBy(spacing.stackLg),
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (hazeFromParent == null) {
                                        Modifier.hazeSource(state = hazeState)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            val latest = uiState.digests.firstOrNull()
                            if (latest != null) {
                                item {
                                    StitchDigestHero(
                                        weekRange = latest.weekRange,
                                        typography = typography,
                                        colors = colors
                                    )
                                }
                                item {
                                    DigestStatsBento(
                                        hazeState = hazeState,
                                        total = latest.totalMemories,
                                        pending = latest.pendingTasks,
                                        ideas = latest.ideasCaptured,
                                        colors = colors,
                                        typography = typography,
                                        spacing = spacing
                                    )
                                }
                                item {
                                    DigestInsightsSection(
                                        hazeState = hazeState,
                                        markdown = latest.content,
                                        colors = colors,
                                        typography = typography,
                                        spacing = spacing
                                    )
                                }
                                if (uiState.weekHighlights.isNotEmpty()) {
                                    item {
                                        DigestHighlightsSection(
                                            hazeState = hazeState,
                                            highlights = uiState.weekHighlights,
                                            onMemoryClick = onMemoryClick,
                                            colors = colors,
                                            typography = typography,
                                            spacing = spacing
                                        )
                                    }
                                }
                            } else if (uiState.isGenerating) {
                                item {
                                    StitchDigestHero(
                                        weekRange = "",
                                        typography = typography,
                                        colors = colors
                                    )
                                }
                                item {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = colors.primaryContainer,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(spacing.stackMd))
                                        Text(
                                            text = stringResource(R.string.digest_generating),
                                            style = typography.bodyMain,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            val older = uiState.digests.drop(1)
                            if (older.isNotEmpty()) {
                                item {
                                    Text(
                                        text = stringResource(R.string.digest_earlier_weeks),
                                        style = typography.h2,
                                        color = colors.onSurface,
                                        modifier = Modifier.padding(top = spacing.stackSm)
                                    )
                                }
                                items(older, key = { it.id }) { digest ->
                                    DigestHistoryCard(
                                        hazeState = hazeState,
                                        digest = digest,
                                        colors = colors,
                                        typography = typography,
                                        spacing = spacing
                                    )
                                }
                            }
                            item { Spacer(modifier = Modifier.height(96.dp)) }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .size(56.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = colors.primary.copy(alpha = 0.22f),
                    spotColor = colors.primary.copy(alpha = 0.22f)
                )
                .clip(CircleShape)
                .background(colors.primaryContainer)
                .clickable { viewModel.generateCurrentWeekDigest() },
            contentAlignment = Alignment.Center
        ) {
            if (uiState.isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    color = colors.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.digests_generate),
                    tint = colors.onPrimary
                )
            }
        }
    }
}

@Composable
private fun DigestTopBar(onBack: () -> Unit) {
    val colors = StitchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.appBarBackground.copy(alpha = 0.92f))
            .padding(horizontal = StitchTheme.spacing.stackSm)
            .padding(top = StitchTheme.spacing.stackSm, bottom = StitchTheme.spacing.stackSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = colors.primaryContainer
            )
        }
        Text(
            text = stringResource(R.string.app_name),
            style = StitchTheme.typography.h1,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StitchDigestHero(
    weekRange: String,
    typography: StitchTypography,
    colors: StitchColors
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
    ) {
        Text(
            text = stringResource(R.string.digest_hero_title),
            style = typography.displayMemory,
            color = colors.onSurface
        )
        if (weekRange.isNotBlank()) {
            Text(
                text = weekRange,
                style = typography.bodySecondary,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DigestStatsBento(
    hazeState: HazeState,
    total: Int,
    pending: Int,
    ideas: Int,
    colors: StitchColors,
    typography: StitchTypography,
    spacing: StitchSpacing
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.gutterCard)) {
        DigestStatCard(
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Filled.Memory,
            iconBackground = colors.primary.copy(alpha = 0.10f),
            iconTint = colors.primary,
            orbTint = colors.primary,
            value = total.toString(),
            label = stringResource(R.string.digest_stats_total_memories),
            fullWidth = true
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.gutterCard)
        ) {
            DigestStatCard(
                hazeState = hazeState,
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.TaskAlt,
                iconBackground = colors.tertiary.copy(alpha = 0.10f),
                iconTint = colors.tertiary,
                orbTint = colors.tertiary,
                value = pending.toString(),
                label = stringResource(R.string.digest_stats_pending_tasks),
                fullWidth = false
            )
            DigestStatCard(
                hazeState = hazeState,
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Lightbulb,
                iconBackground = colors.secondary.copy(alpha = 0.10f),
                iconTint = colors.secondary,
                orbTint = colors.secondary,
                value = ideas.toString(),
                label = stringResource(R.string.digest_stats_ideas_captured),
                fullWidth = false
            )
        }
    }
}

@Composable
private fun DigestStatCard(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBackground: Color,
    iconTint: Color,
    orbTint: Color,
    value: String,
    label: String,
    fullWidth: Boolean
) {
    val shape = StitchTheme.shapes.cardXl
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Box(
        modifier = modifier
            .heightIn(min = if (fullWidth) 120.dp else 112.dp)
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.05f)
            )
            .clip(shape)
            .border(1.dp, colors.borderWhite50, shape)
            .hazeEffect(state = hazeState, style = HazeMaterials.regular())
            .background(colors.cardWhite60)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 16.dp, y = (-16).dp)
                .size(96.dp)
                .background(orbTint.copy(alpha = 0.06f), CircleShape)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(StitchTheme.spacing.gutterCard),
            verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(iconBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text(
                    text = value,
                    style = typography.h1,
                    color = colors.onSurface
                )
                Text(
                    text = label,
                    style = typography.metadata,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DigestInsightsSection(
    hazeState: HazeState,
    markdown: String,
    colors: StitchColors,
    typography: StitchTypography,
    spacing: StitchSpacing
) {
    val sections = remember(markdown) { parseDigestMarkdownSections(markdown, maxSections = 4) }
    if (sections.isEmpty()) return

    val overviewFallback = stringResource(R.string.digest_section_overview)

    Column(verticalArrangement = Arrangement.spacedBy(spacing.stackMd)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Psychology,
                contentDescription = null,
                tint = colors.primaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.digest_section_cognitive_patterns),
                style = typography.h2,
                color = colors.onSurface
            )
        }

        sections.forEachIndexed { index, section ->
            val title = section.title.ifBlank { overviewFallback }
            val accent = when {
                index % 2 == 0 -> colors.error.copy(alpha = 0.72f)
                else -> colors.primary.copy(alpha = 0.72f)
            }
            val (leadingIcon, iconBg, iconTintVec) = insightVisuals(title, colors)
            DigestInsightCard(
                hazeState = hazeState,
                title = title,
                bodyAnnotated = digestBoldAnnotated(section.body, colors.onSurface),
                leftAccent = accent,
                leadingIcon = leadingIcon,
                iconBackground = iconBg,
                iconTint = iconTintVec,
                colors = colors,
                typography = typography,
                spacing = spacing
            )
        }
    }
}

private fun insightVisuals(
    title: String,
    colors: StitchColors
): Triple<androidx.compose.ui.graphics.vector.ImageVector, Color, Color> {
    val low = title.lowercase(Locale.getDefault())
    return when {
        low.contains("health") || low.contains("stress") || low.contains("headache") ->
            Triple(Icons.Filled.HealthAndSafety, colors.error.copy(alpha = 0.10f), colors.error)
        low.contains("productivity") || low.contains("work") || low.contains("peak") ->
            Triple(Icons.Filled.AutoAwesome, colors.primary.copy(alpha = 0.10f), colors.primary)
        else ->
            Triple(Icons.Filled.Psychology, colors.primary.copy(alpha = 0.10f), colors.primary)
    }
}

@Composable
private fun DigestInsightCard(
    hazeState: HazeState,
    title: String,
    bodyAnnotated: AnnotatedString,
    leftAccent: Color,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBackground: Color,
    iconTint: Color,
    colors: StitchColors,
    typography: StitchTypography,
    spacing: StitchSpacing
) {
    val shape = StitchTheme.shapes.cardXl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.05f)
            )
            .clip(shape)
            .border(1.dp, colors.borderWhite50, shape)
            .hazeEffect(state = hazeState, style = HazeMaterials.regular())
            .background(colors.cardWhite60)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(leftAccent)
        )
        Row(
            modifier = Modifier.padding(spacing.gutterCard),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = typography.h2,
                    color = colors.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = bodyAnnotated,
                    style = typography.bodyMain,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

private fun digestBoldAnnotated(raw: String, onSurface: Color): AnnotatedString {
    val re = Regex("\\*\\*(.+?)\\*\\*")
    return buildAnnotatedString {
        var idx = 0
        for (m in re.findAll(raw)) {
            append(raw.substring(idx, m.range.first))
            pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = onSurface))
            append(m.groupValues[1])
            pop()
            idx = m.range.last + 1
        }
        append(raw.substring(idx))
    }
}

@Composable
private fun DigestHighlightsSection(
    hazeState: HazeState,
    highlights: List<DigestHighlight>,
    onMemoryClick: (String) -> Unit,
    colors: StitchColors,
    typography: StitchTypography,
    spacing: StitchSpacing
) {
    val zone = remember { ZoneId.systemDefault() }
    val fmt = remember {
        DateTimeFormatter.ofPattern("EEEE, h:mm a", Locale.getDefault())
    }
    Column(verticalArrangement = Arrangement.spacedBy(spacing.stackMd)) {
        Text(
            text = stringResource(R.string.digest_section_weekly_highlights),
            style = typography.h2,
            color = colors.onSurface
        )
        Column(verticalArrangement = Arrangement.spacedBy(spacing.stackSm)) {
            highlights.forEach { h ->
                DigestHighlightRow(
                    hazeState = hazeState,
                    title = h.title,
                    subtitle = highlightSubtitle(h, zone, fmt),
                    barColor = digestCategoryBarColor(h.category, colors),
                    onClick = { onMemoryClick(h.memoryId) },
                    colors = colors,
                    typography = typography
                )
            }
        }
    }
}

@Composable
private fun highlightSubtitle(
    h: DigestHighlight,
    zone: ZoneId,
    fmt: DateTimeFormatter
): String {
    val time = Instant.ofEpochMilli(h.createdAt).atZone(zone).format(fmt)
    val cat = categoryDisplayName(h.category)
    return "$time • $cat"
}

@Composable
private fun categoryDisplayName(category: MemoryCategory): String = when (category) {
    MemoryCategory.TASK -> stringResource(R.string.category_task)
    MemoryCategory.IDEA -> stringResource(R.string.category_idea)
    MemoryCategory.PERSON -> stringResource(R.string.category_person)
    MemoryCategory.EVENT -> stringResource(R.string.category_event)
    MemoryCategory.HEALTH -> stringResource(R.string.category_health)
    MemoryCategory.FINANCIAL -> stringResource(R.string.category_financial)
    MemoryCategory.SHOPPING -> stringResource(R.string.category_shopping)
    MemoryCategory.LOCATION -> stringResource(R.string.category_location)
    MemoryCategory.LEARNING -> stringResource(R.string.category_learning)
    MemoryCategory.GENERAL -> stringResource(R.string.category_general)
}

private fun digestCategoryBarColor(category: MemoryCategory, colors: StitchColors): Color =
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

@Composable
private fun DigestHighlightRow(
    hazeState: HazeState,
    title: String,
    subtitle: String,
    barColor: Color,
    onClick: () -> Unit,
    colors: StitchColors,
    typography: StitchTypography
) {
    val shape = StitchTheme.shapes.cardXl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.05f)
            )
            .clip(shape)
            .border(1.dp, colors.borderWhite50, shape)
            .hazeEffect(state = hazeState, style = HazeMaterials.regular())
            .background(colors.cardWhite60)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(40.dp)
                    .clip(StitchTheme.shapes.medium)
                    .background(barColor)
            )
            Column {
                Text(
                    text = title,
                    style = typography.bodyMain,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = typography.metadata,
                    color = colors.onSurfaceVariant
                )
            }
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = colors.outlineVariant
        )
    }
}

@Composable
private fun DigestHistoryCard(
    hazeState: HazeState,
    digest: DigestItem,
    colors: StitchColors,
    typography: StitchTypography,
    spacing: StitchSpacing
) {
    val shape = StitchTheme.shapes.cardXl
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.05f)
            )
            .clip(shape)
            .border(1.dp, colors.borderWhite50, shape)
            .hazeEffect(state = hazeState, style = HazeMaterials.regular())
            .background(colors.cardWhite60)
            .padding(spacing.gutterCard)
    ) {
        Text(
            text = digest.title,
            style = typography.h2,
            color = colors.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = digest.content.take(280) + if (digest.content.length > 280) "…" else "",
            style = typography.bodySecondary,
            color = colors.onSurfaceVariant,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
    }
}
