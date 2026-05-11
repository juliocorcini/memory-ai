package com.memoryai.features.search.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.memoryai.R
import com.memoryai.core.model.MemoryCategory
import com.memoryai.navigation.Screen
import com.memoryai.ui.components.MemoryCard
import com.memoryai.ui.theme.StitchTheme

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    navController: NavController,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .padding(horizontal = StitchTheme.spacing.marginPage)
    ) {
        Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
        TextField(
            value = query,
            onValueChange = { viewModel.query.value = it },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .background(
                    color = colors.recessedInput,
                    shape = StitchTheme.shapes.card
                ),
            placeholder = {
                Text(
                    text = stringResource(R.string.search_hint),
                    style = typography.bodyMain,
                    color = colors.outline
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.search_hint),
                    tint = colors.outline
                )
            },
            textStyle = typography.bodyMain.copy(color = colors.onSurface),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = colors.primaryContainer
            )
        )
        Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
        CategoryFilterRow(
            selectedCategory = selectedCategory,
            onCategorySelected = { viewModel.setCategoryFilter(it) }
        )
        Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
        when (val state = uiState) {
            SearchUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = StitchTheme.spacing.bottomSafeZone + 88.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.search_empty),
                        style = typography.bodySecondary,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            is SearchUiState.Results -> {
                if (state.memories.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = StitchTheme.spacing.bottomSafeZone + 88.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.search_no_results, state.query),
                            style = typography.bodySecondary,
                            color = colors.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            bottom = StitchTheme.spacing.bottomSafeZone + 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = state.memories,
                            key = { it.id }
                        ) { memory ->
                            MemoryCard(
                                memory = memory,
                                onClick = {
                                    navController.navigate(Screen.MemoryDetail.createRoute(memory.id))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: MemoryCategory?,
    onCategorySelected: (MemoryCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    val typography = StitchTheme.typography
    val colors = StitchTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
    ) {
        FilterPill(
            text = stringResource(R.string.search_filter_all),
            selected = selectedCategory == null,
            onClick = { onCategorySelected(null) }
        )
        MemoryCategory.entries.forEach { category ->
            FilterPill(
                text = categoryLabel(category),
                selected = selectedCategory == category,
                onClick = {
                    onCategorySelected(
                        if (selectedCategory == category) null else category
                    )
                }
            )
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val bgColor = if (selected) colors.primary else colors.surfaceContainer
    val textColor = if (selected) colors.onPrimary else colors.onSurfaceVariant
    val shape = RoundedCornerShape(9999.dp)

    Box(
        modifier = modifier
            .background(bgColor, shape)
            .then(
                if (!selected) Modifier.border(1.dp, colors.outlineVariant.copy(alpha = 0.3f), shape)
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = typography.bodySecondary,
            color = textColor
        )
    }
}

@Composable
private fun categoryLabel(category: MemoryCategory): String = when (category) {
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
