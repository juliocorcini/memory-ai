package com.memoryai.features.reports.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.R
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.theme.StitchTheme

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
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
    ) {
        StitchBackHeader(
            title = stringResource(R.string.app_name),
            onBack = onBack
        )

        Column(
            modifier = Modifier.padding(horizontal = StitchTheme.spacing.marginPage),
            verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
        ) {
            StitchScreenTitle(
                title = stringResource(R.string.reports_title),
                subtitle = stringResource(R.string.reports_subtitle)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StitchTheme.spacing.marginPage)
                .padding(top = StitchTheme.spacing.stackMd),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReportButton(
                text = stringResource(R.string.report_daily),
                onClick = { viewModel.generateDailyReport() },
                enabled = !uiState.isGenerating,
                modifier = Modifier.weight(1f)
            )
            ReportButton(
                text = stringResource(R.string.report_weekly),
                onClick = { viewModel.generateWeeklyReport() },
                enabled = !uiState.isGenerating,
                modifier = Modifier.weight(1f)
            )
            ReportButton(
                text = stringResource(R.string.report_monthly),
                onClick = { viewModel.generateMonthlyReport() },
                enabled = !uiState.isGenerating,
                modifier = Modifier.weight(1f)
            )
        }

        if (uiState.isGenerating) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = colors.primaryContainer
                )
            }
        }

        if (uiState.reports.isEmpty() && !uiState.isGenerating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(StitchTheme.spacing.marginPage),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.reports_empty),
                    style = typography.bodyMain,
                    color = colors.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = StitchTheme.spacing.marginPage,
                    vertical = StitchTheme.spacing.stackMd
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(uiState.reports, key = { it.id }) { report ->
                    ReportCard(report = report)
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }
}

@Composable
private fun ReportButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primaryContainer,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.outlineVariant,
            disabledContentColor = colors.outline
        ),
        shape = StitchTheme.shapes.medium
    ) {
        Text(text = text, style = StitchTheme.typography.metadata)
    }
}

@Composable
private fun ReportCard(report: ReportItem) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography

    StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.78f) {
        Column(
            modifier = Modifier.padding(StitchTheme.spacing.gutterCard)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when (report.type) {
                    "daily" -> Icons.Filled.Today
                    "weekly" -> Icons.Filled.CalendarViewWeek
                    else -> Icons.Filled.CalendarMonth
                }
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = report.title,
                    style = typography.bodyMain,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            report.summary?.let {
                Text(
                    text = it,
                    style = typography.bodySecondary,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${report.memoryCount} memories",
                style = typography.metadata,
                color = colors.outline
            )
        }
    }
}
