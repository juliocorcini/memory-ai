package com.memoryai.features.people.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.memoryai.R
import com.memoryai.core.model.Person
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.components.StitchSectionLabel
import com.memoryai.ui.theme.StitchTheme

@Composable
fun PeopleHubScreen(
    viewModel: PeopleHubViewModel,
    onBack: () -> Unit,
    onPersonClick: (String) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
        ) {
            item {
                StitchScreenTitle(
                    title = stringResource(R.string.people_hub_title),
                    subtitle = stringResource(R.string.people_hub_subtitle)
                )
            }

            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::updateSearch,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.people_hub_search_hint),
                            style = StitchTheme.typography.bodySecondary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = colors.outlineVariant.copy(alpha = 0.5f),
                        focusedBorderColor = colors.primary,
                        unfocusedContainerColor = colors.surfaceContainerLow,
                        focusedContainerColor = colors.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (uiState.isSearching) {
                if (uiState.searchResults.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.people_hub_empty),
                                style = StitchTheme.typography.bodyMain,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(uiState.searchResults, key = { it.id }) { person ->
                        CloseCircleCard(person = person, onClick = { onPersonClick(person.id) })
                    }
                }
            } else {
                val allEmpty = uiState.closeCircle.isEmpty() && uiState.familiarFaces.isEmpty()

                if (allEmpty && !uiState.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.people_hub_empty),
                                style = StitchTheme.typography.bodyMain,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }

                if (uiState.closeCircle.isNotEmpty()) {
                    item {
                        StitchSectionLabel(
                            text = stringResource(R.string.people_hub_close_circle),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(uiState.closeCircle, key = { it.id }) { person ->
                        CloseCircleCard(person = person, onClick = { onPersonClick(person.id) })
                    }
                }

                if (uiState.familiarFaces.isNotEmpty()) {
                    item {
                        StitchSectionLabel(
                            text = stringResource(R.string.people_hub_familiar_faces),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    item {
                        FamiliarFacesGrid(
                            people = uiState.familiarFaces,
                            onPersonClick = onPersonClick
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun CloseCircleCard(
    person: Person,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors

    StitchGlassBox(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        alpha = 0.78f
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .matchParentSize()
                .background(colors.primary, RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
                .align(Alignment.CenterStart)
        )

        Row(
            modifier = Modifier.padding(StitchTheme.spacing.gutterCard),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PersonAvatar(person = person, size = 56)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = person.name,
                        style = StitchTheme.typography.h2,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    person.relationship?.let { rel ->
                        Text(
                            text = rel,
                            style = StitchTheme.typography.labelCaps,
                            color = colors.onSecondaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.secondaryContainer.copy(alpha = 0.5f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                person.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = notes,
                        style = StitchTheme.typography.bodySecondary,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoStories,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.people_memory_count, person.memoryCount),
                        style = StitchTheme.typography.metadata,
                        color = colors.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun FamiliarFacesGrid(
    people: List<Person>,
    onPersonClick: (String) -> Unit
) {
    val columns = 2
    val rows = (people.size + columns - 1) / columns

    Column(verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.gutterCard)) {
        repeat(rows) { rowIndex ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.gutterCard),
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(columns) { colIndex ->
                    val index = rowIndex * columns + colIndex
                    if (index < people.size) {
                        FamiliarFaceCard(
                            person = people[index],
                            onClick = { onPersonClick(people[index].id) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FamiliarFaceCard(
    person: Person,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors

    StitchGlassBox(
        modifier = modifier.clickable(onClick = onClick),
        alpha = 0.7f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(StitchTheme.spacing.gutterCard),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PersonAvatar(person = person, size = 48)
            Text(
                text = person.name.split(" ").let {
                    if (it.size > 1) "${it.first()} ${it.last().first()}."
                    else it.first()
                },
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            person.relationship?.let {
                Text(
                    text = it,
                    style = StitchTheme.typography.metadata,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = stringResource(R.string.people_memory_count, person.memoryCount),
                style = StitchTheme.typography.metadata,
                color = colors.primary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PersonAvatar(
    person: Person,
    size: Int,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val initials = person.name.split(" ")
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercase() }
        .joinToString("")

    if (!person.photoUri.isNullOrBlank()) {
        AsyncImage(
            model = person.photoUri,
            contentDescription = person.name,
            modifier = modifier
                .size(size.dp)
                .clip(CircleShape)
                .border(2.dp, colors.surface, CircleShape),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier
                .size(size.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = if (size > 50) StitchTheme.typography.h1
                else StitchTheme.typography.bodyMain,
                color = colors.onPrimary
            )
        }
    }
}
