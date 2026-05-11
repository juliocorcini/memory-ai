package com.memoryai.features.bulkimport.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.R
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.theme.StitchTheme

@Composable
fun BulkImportScreen(
    viewModel: BulkImportViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .verticalScroll(rememberScrollState())
    ) {
        StitchBackHeader(
            title = stringResource(R.string.app_name),
            onBack = onBack
        )

        Column(
            modifier = Modifier.padding(horizontal = StitchTheme.spacing.marginPage)
        ) {
            StitchScreenTitle(
                title = stringResource(R.string.import_title),
                subtitle = stringResource(R.string.import_description)
            )

            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))

            Text(
                text = stringResource(R.string.import_separator_label),
                style = typography.metadata,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImportSeparator.entries.forEach { sep ->
                    FilterChip(
                        selected = uiState.separator == sep,
                        onClick = { viewModel.setSeparator(sep) },
                        label = { Text(sep.label, style = typography.metadata) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.primaryContainer,
                            selectedLabelColor = colors.onPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.72f) {
                OutlinedTextField(
                    value = uiState.inputText,
                    onValueChange = viewModel::updateInput,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .padding(4.dp),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.import_placeholder),
                            style = typography.bodyMain,
                            color = colors.onSurfaceVariant
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = colors.primaryContainer,
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.preview.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.import_preview, uiState.preview.size),
                    style = typography.bodyMain,
                    color = colors.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                uiState.preview.take(5).forEachIndexed { index, chunk ->
                    StitchGlassBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        alpha = 0.72f,
                        radius = StitchTheme.shapes.card
                    ) {
                        Text(
                            text = "${index + 1}. ${chunk.take(100)}${if (chunk.length > 100) "..." else ""}",
                            style = typography.bodySecondary,
                            color = colors.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                if (uiState.preview.size > 5) {
                    Text(
                        text = stringResource(R.string.import_more, uiState.preview.size - 5),
                        style = typography.metadata,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = viewModel::importAll,
                enabled = uiState.preview.isNotEmpty() && !uiState.isImporting,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimary
                ),
                shape = StitchTheme.shapes.medium
            ) {
                if (uiState.isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colors.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = stringResource(R.string.import_button, uiState.preview.size),
                        style = typography.bodyMain
                    )
                }
            }

            if (uiState.showSuccess) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = StitchTheme.shapes.medium,
                    color = colors.primaryContainer.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = stringResource(R.string.import_success, uiState.importedCount),
                        style = typography.bodyMain,
                        color = colors.primaryContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
        }
    }
}
