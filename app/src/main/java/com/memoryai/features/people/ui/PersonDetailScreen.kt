package com.memoryai.features.people.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.memoryai.R
import com.memoryai.core.model.Memory
import com.memoryai.core.model.Person
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchSectionLabel
import com.memoryai.ui.theme.StitchTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonDetailScreen(
    viewModel: PersonDetailViewModel,
    onBack: () -> Unit,
    onMemoryClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val person = uiState.person

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface.copy(alpha = 0.8f))
                .padding(horizontal = StitchTheme.spacing.stackSm, vertical = StitchTheme.spacing.stackSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.onSurface
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = { }) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Edit",
                    tint = colors.onSurfaceVariant
                )
            }
        }

        if (person != null) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
            ) {
                item { HeroSection(person = person) }

                if (uiState.preferences.isNotEmpty() ||
                    uiState.upcomingEvents.isNotEmpty() ||
                    uiState.pendingActions.isNotEmpty()
                ) {
                    item { BentoGrid(uiState = uiState) }
                }

                if (uiState.memories.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.person_detail_recent_memories),
                            style = StitchTheme.typography.h2,
                            color = colors.onSurface,
                            modifier = Modifier.padding(
                                horizontal = StitchTheme.spacing.marginPage,
                                vertical = 0.dp
                            )
                        )
                    }
                    item {
                        TimelineMemories(
                            memories = uiState.memories,
                            onMemoryClick = onMemoryClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSection(person: Person) {
    val colors = StitchTheme.colors
    val initials = person.name.split(" ")
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercase() }
        .joinToString("")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = StitchTheme.spacing.marginPage)
            .padding(top = StitchTheme.spacing.stackMd),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer.copy(alpha = 0.3f))
                    .blur(24.dp)
            )

            if (!person.photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = person.photoUri,
                    contentDescription = person.name,
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .border(4.dp, colors.surface, CircleShape)
                        .shadow(8.dp, CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer)
                        .border(4.dp, colors.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        style = StitchTheme.typography.displayMemory,
                        color = colors.onPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))

        Text(
            text = person.name,
            style = StitchTheme.typography.h1,
            color = colors.onSurface
        )

        person.relationship?.let { rel ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = rel.uppercase(),
                style = StitchTheme.typography.labelCaps,
                color = colors.onSecondaryContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.secondaryContainer.copy(alpha = 0.4f))
                    .border(1.dp, colors.secondaryContainer.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BentoGrid(uiState: PersonDetailUiState) {
    val colors = StitchTheme.colors

    Column(
        modifier = Modifier.padding(horizontal = StitchTheme.spacing.marginPage),
        verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.gutterCard)
    ) {
        if (uiState.preferences.isNotEmpty()) {
            BentoCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    StitchSectionLabel(text = stringResource(R.string.person_detail_preferences))
                }
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.preferences.forEach { pref ->
                        PreferenceChip(text = pref)
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.gutterCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.upcomingEvents.isNotEmpty()) {
                BentoCard(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cake,
                            contentDescription = null,
                            tint = colors.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        StitchSectionLabel(text = stringResource(R.string.person_detail_events))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    val event = uiState.upcomingEvents.first()
                    Text(
                        text = event.title,
                        style = StitchTheme.typography.bodySecondary,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = SimpleDateFormat("MMM d", Locale.getDefault())
                            .format(Date(event.eventDate)),
                        style = StitchTheme.typography.h2,
                        color = colors.onSurface
                    )
                }
            }

            if (uiState.pendingActions.isNotEmpty()) {
                BentoCard(
                    modifier = Modifier.weight(1f),
                    backgroundColor = colors.primaryContainer.copy(alpha = 0.1f),
                    borderColor = colors.primary.copy(alpha = 0.1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        StitchSectionLabel(text = stringResource(R.string.person_detail_pending))
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = uiState.pendingActions.first().text,
                        style = StitchTheme.typography.bodyMain,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color.White.copy(alpha = 0.6f),
    borderColor: Color = StitchTheme.colors.outlineVariant.copy(alpha = 0.3f),
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black.copy(alpha = 0.03f))
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(20.dp)
    ) {
        content()
    }
}

@Composable
private fun PreferenceChip(text: String) {
    val colors = StitchTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.4f))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(colors.primary)
        )
        Text(
            text = text,
            style = StitchTheme.typography.bodySecondary,
            color = colors.onSurface
        )
    }
}

@Composable
private fun TimelineMemories(
    memories: List<Memory>,
    onMemoryClick: (String) -> Unit
) {
    val colors = StitchTheme.colors
    val dateFormatter = SimpleDateFormat("MMM d", Locale.getDefault())

    Column(
        modifier = Modifier
            .padding(start = StitchTheme.spacing.marginPage + 8.dp, end = StitchTheme.spacing.marginPage)
            .padding(bottom = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height((memories.size * 120).dp)
                    .background(colors.surfaceVariant.copy(alpha = 0.6f))
                    .offset(x = 6.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)) {
                memories.forEachIndexed { index, memory ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == 0) colors.primary else colors.surfaceVariant
                                )
                                .border(3.dp, colors.surface, CircleShape)
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        StitchGlassBox(
                            modifier = Modifier.weight(1f),
                            alpha = 0.8f,
                            radius = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = dateFormatter.format(Date(memory.createdAt)),
                                    style = StitchTheme.typography.metadata,
                                    color = colors.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = memory.processedText?.takeIf { it.isNotBlank() }
                                        ?: memory.rawText,
                                    style = StitchTheme.typography.bodyMain,
                                    color = colors.onSurface,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
