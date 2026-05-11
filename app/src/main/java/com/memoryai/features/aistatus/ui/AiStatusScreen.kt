package com.memoryai.features.aistatus.ui

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.R
import com.memoryai.core.ai.DownloadableModel
import com.memoryai.core.ai.ModelStatus
import com.memoryai.core.ai.ModelType
import com.memoryai.core.database.entity.AiProcessingLogEntity
import com.memoryai.ui.components.StitchBackHeader
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchScreenTitle
import com.memoryai.ui.theme.StitchTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val StatusReady = Color(0xFF4CAF50)
private val StatusLoading = Color(0xFFFFC107)
private val StatusError = Color(0xFFF44336)
private val StatusNotFound = Color(0xFF9E9E9E)

@Composable
fun AiStatusScreen(
    viewModel: AiStatusViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modelState by viewModel.modelState.collectAsStateWithLifecycle()
    val avgInference by viewModel.avgInferenceMs.collectAsStateWithLifecycle()
    val logEntries by viewModel.lastLogEntries.collectAsStateWithLifecycle()
    val modelFiles by viewModel.modelFiles.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val isLoggingEnabled by viewModel.isLoggingEnabled.collectAsStateWithLifecycle()

    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val spacing = StitchTheme.spacing
    val dateFormat = remember {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault())
    }
    val maxHeapMb = remember { Runtime.getRuntime().maxMemory() / (1024L * 1024L) }
    val deviceRamMb = remember { viewModel.getDeviceRamMb() }
    val context = LocalContext.current
    val isOnWifi = remember { isWifiConnected(context) }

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
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(spacing.marginPage)
        ) {
            StitchScreenTitle(
                title = stringResource(R.string.ai_status_title),
                subtitle = stringResource(R.string.ai_status_subtitle)
            )

            Spacer(modifier = Modifier.height(spacing.stackLg))

            Text(
                text = "Active Models",
                style = typography.h2,
                color = colors.onSurface,
                modifier = Modifier.padding(bottom = spacing.stackSm)
            )

            ActiveModelCard(
                title = "Gemma (LLM)",
                status = modelState.gemmaStatus,
                loadTimeMs = modelState.gemmaLoadTimeMs,
                errorMessage = modelState.gemmaError,
                activePath = modelState.activeGemmaPath,
                onLoad = { viewModel.loadGemma() },
                onUnload = { viewModel.unloadAll() }
            )

            Spacer(modifier = Modifier.height(spacing.stackMd))

            ActiveModelCard(
                title = "Whisper (STT)",
                status = modelState.whisperStatus,
                loadTimeMs = modelState.whisperLoadTimeMs,
                errorMessage = modelState.whisperError,
                activePath = modelState.activeWhisperPath,
                onLoad = { viewModel.loadWhisper() },
                onUnload = { viewModel.unloadAll() }
            )

            Spacer(modifier = Modifier.height(spacing.stackMd))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.stackSm)
            ) {
                FilledTonalButton(
                    onClick = { viewModel.loadAll() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.ai_status_load_all))
                }
                FilledTonalButton(
                    onClick = { viewModel.unloadAll() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.ai_status_unload_all))
                }
            }

            Spacer(modifier = Modifier.height(spacing.stackLg))

            Text(
                text = "Whisper Models (Speech-to-Text)",
                style = typography.h2,
                color = colors.onSurface,
                modifier = Modifier.padding(bottom = spacing.stackSm)
            )

            Text(
                text = "Device RAM: ${deviceRamMb} MB. ${recommendedModelNote(deviceRamMb)}",
                style = typography.metadata,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = spacing.stackMd)
            )

            val whisperModels = modelFiles.filter { it.model.type == ModelType.WHISPER }
            for (info in whisperModels) {
                val progress = downloadProgress[info.model.id]
                DownloadableModelCard(
                    info = info,
                    downloadProgress = progress,
                    deviceRamMb = deviceRamMb,
                    isOnWifi = isOnWifi,
                    onDownload = { viewModel.downloadModel(info.model) },
                    onDelete = { viewModel.deleteModel(info.model) },
                    onCancel = { viewModel.cancelDownload(info.model.id) },
                    onLoad = { viewModel.loadWhisper() }
                )
                Spacer(modifier = Modifier.height(spacing.stackSm))
            }

            Spacer(modifier = Modifier.height(spacing.stackLg))

            Text(
                text = "LLM Models (Intelligence)",
                style = typography.h2,
                color = colors.onSurface,
                modifier = Modifier.padding(bottom = spacing.stackSm)
            )

            Text(
                text = "Gemma powers categorization, analysis, the AI assistant, and language correction. Download the model that fits your device.",
                style = typography.metadata,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = spacing.stackMd)
            )

            val gemmaModels = modelFiles.filter { it.model.type == ModelType.GEMMA }
            for (info in gemmaModels) {
                val progress = downloadProgress[info.model.id]
                DownloadableModelCard(
                    info = info,
                    downloadProgress = progress,
                    deviceRamMb = deviceRamMb,
                    isOnWifi = isOnWifi,
                    onDownload = { viewModel.downloadModel(info.model) },
                    onDelete = { viewModel.deleteModel(info.model) },
                    onCancel = { viewModel.cancelDownload(info.model.id) },
                    onLoad = { viewModel.loadGemma() }
                )
                Spacer(modifier = Modifier.height(spacing.stackSm))
            }

            Spacer(modifier = Modifier.height(spacing.stackLg))

            Text(
                text = stringResource(R.string.ai_status_device),
                style = typography.h2,
                color = colors.onSurface,
                modifier = Modifier.padding(bottom = spacing.stackSm)
            )

            StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.72f) {
                Column(modifier = Modifier.padding(spacing.gutterCard)) {
                    Text(
                        text = stringResource(
                            R.string.ai_status_native_heap,
                            modelState.nativeHeapMb.toInt()
                        ),
                        style = typography.bodyMain,
                        color = colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(spacing.stackSm))
                    Text(
                        text = stringResource(R.string.ai_status_max_heap, maxHeapMb.toInt()),
                        style = typography.metadata,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Device RAM: $deviceRamMb MB",
                        style = typography.metadata,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.stackLg))

            Text(
                text = "AI Interaction Logging",
                style = typography.h2,
                color = colors.onSurface,
                modifier = Modifier.padding(bottom = spacing.stackSm)
            )

            StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.72f) {
                Column(modifier = Modifier.padding(spacing.gutterCard)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Save all AI exchanges",
                                style = typography.bodyMain,
                                color = colors.onSurface
                            )
                            Text(
                                text = "When enabled, saves input/output for every AI interaction (local and cloud). Persists across restarts.",
                                style = typography.metadata,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = isLoggingEnabled,
                            onCheckedChange = { viewModel.toggleLogging(it) },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = colors.primaryContainer,
                                checkedThumbColor = Color.White
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.stackLg))

            Text(
                text = stringResource(R.string.ai_status_recent),
                style = typography.h2,
                color = colors.onSurface,
                modifier = Modifier.padding(bottom = spacing.stackSm)
            )

            Text(
                text = "${logEntries.size} entries",
                style = typography.metadata,
                color = colors.outline,
                modifier = Modifier.padding(bottom = 4.dp)
            )

            if (logEntries.isEmpty()) {
                Text(
                    text = stringResource(R.string.ai_status_no_logs),
                    style = typography.metadata,
                    color = colors.onSurfaceVariant
                )
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.stackSm)
                ) {
                    items(logEntries.size) { index ->
                        LogEntryRow(
                            entry = logEntries[index],
                            dateFormat = dateFormat,
                            showDetails = isLoggingEnabled
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.stackMd))

            Text(
                text = stringResource(
                    R.string.ai_status_avg_inference,
                    avgInference.toInt()
                ),
                style = typography.metadata,
                color = colors.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(spacing.bottomSafeZone))
        }
    }
}

private fun isWifiConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

private fun recommendedModelNote(ramMb: Int): String = when {
    ramMb >= 8000 -> "Recommended: Whisper Small + Gemma 4 E4B for best accuracy."
    ramMb >= 6000 -> "Recommended: Whisper Base + Gemma 4 E2B for balanced performance."
    ramMb >= 4000 -> "Recommended: Whisper Base + Gemma 4 E2B."
    else -> "Recommended: Whisper Tiny. Gemma requires 6+ GB RAM."
}

private fun formatFileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024 * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    else -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
}

@Composable
private fun ActiveModelCard(
    title: String,
    status: ModelStatus,
    loadTimeMs: Long,
    errorMessage: String?,
    activePath: String?,
    onLoad: () -> Unit,
    onUnload: () -> Unit
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val spacing = StitchTheme.spacing

    StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.78f) {
        Column(modifier = Modifier.padding(spacing.gutterCard)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(status = status)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = typography.bodyMain,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = statusLabel(status),
                    style = typography.metadata,
                    color = when (status) {
                        ModelStatus.READY -> StatusReady
                        ModelStatus.ERROR -> StatusError
                        else -> colors.onSurfaceVariant
                    }
                )
            }

            if (activePath != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = activePath.substringAfterLast("/"),
                    style = typography.metadata,
                    color = colors.onSurfaceVariant
                )
            }

            if (loadTimeMs > 0L) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.ai_status_loaded_in, loadTimeMs.toInt()),
                    style = typography.metadata,
                    color = colors.onSurfaceVariant
                )
            }

            errorMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = msg, style = typography.metadata, color = colors.error)
            }

            Spacer(modifier = Modifier.height(spacing.stackSm))

            when (status) {
                ModelStatus.LOADING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = colors.primaryContainer,
                            strokeWidth = 2.dp
                        )
                    }
                }
                ModelStatus.READY -> {
                    FilledTonalButton(
                        onClick = onUnload,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.ai_status_unload))
                    }
                }
                ModelStatus.NOT_FOUND, ModelStatus.ERROR -> {
                    FilledTonalButton(
                        onClick = onLoad,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.ai_status_load))
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadableModelCard(
    info: ModelFileInfo,
    downloadProgress: com.memoryai.core.ai.DownloadProgress?,
    deviceRamMb: Int = 0,
    isOnWifi: Boolean = false,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    onLoad: () -> Unit
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val spacing = StitchTheme.spacing
    var showDeleteDialog by remember { mutableStateOf(false) }
    val meetsRamReq = info.model.minRamMb <= 0 || deviceRamMb >= info.model.minRamMb
    val isLargeDownload = info.model.sizeBytes > 500_000_000L

    StitchGlassBox(modifier = Modifier.fillMaxWidth(), alpha = 0.78f) {
        Column(modifier = Modifier.padding(spacing.gutterCard)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (info.model.recommended) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = StatusLoading,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = info.model.displayName,
                    style = typography.bodyMain,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (info.isActive) {
                    Text(
                        text = "ACTIVE",
                        style = typography.metadata,
                        color = StatusReady,
                        modifier = Modifier
                            .background(
                                StatusReady.copy(alpha = 0.15f),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = info.model.description,
                style = typography.metadata,
                color = colors.onSurfaceVariant
            )

            if (info.model.minRamMb > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Requires ${info.model.minRamMb} MB RAM",
                    style = typography.metadata,
                    color = if (meetsRamReq) colors.onSurfaceVariant else StatusLoading
                )
            }

            if (!meetsRamReq) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = StatusLoading,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Your device has $deviceRamMb MB RAM. This model may not run well.",
                        style = typography.metadata,
                        color = StatusLoading
                    )
                }
            }

            if (info.isDownloaded) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Downloaded (${formatFileSize(info.downloadedSizeBytes)})",
                    style = typography.metadata,
                    color = StatusReady
                )
            }

            if (downloadProgress != null && downloadProgress.isDownloading) {
                Spacer(modifier = Modifier.height(8.dp))
                if (downloadProgress.stage.isNotBlank()) {
                    Text(
                        text = downloadProgress.stage,
                        style = typography.metadata,
                        color = colors.primaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                LinearProgressIndicator(
                    progress = { downloadProgress.progressFraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.primaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${formatFileSize(downloadProgress.bytesDownloaded)} / ${formatFileSize(downloadProgress.totalBytes)}",
                    style = typography.metadata,
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(spacing.stackSm))
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)
                ) {
                    Text("Cancel Download")
                }
            }

            downloadProgress?.error?.let { err ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = err, style = typography.metadata, color = colors.error)
                if (err != "Cancelled") {
                    Spacer(modifier = Modifier.height(spacing.stackSm))
                    OutlinedButton(
                        onClick = onDownload,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry Download")
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.stackSm))

            if (info.isDownloaded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.stackSm)
                ) {
                    if (!info.isActive) {
                        FilledTonalButton(
                            onClick = onLoad,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Load")
                        }
                    }
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        modifier = if (!info.isActive) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = colors.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
            } else if (downloadProgress?.isDownloading != true && downloadProgress?.error == null) {
                if (isLargeDownload && !isOnWifi) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = spacing.stackSm)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = StatusLoading,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Large download (${formatFileSize(info.model.sizeBytes)}). Wi-Fi recommended.",
                            style = typography.metadata,
                            color = StatusLoading
                        )
                    }
                }
                Button(
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = meetsRamReq || info.model.type == ModelType.WHISPER
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Download (${formatFileSize(info.model.sizeBytes)})")
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Model?") },
            text = { Text("Delete ${info.model.displayName}? You can download it again later.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDelete()
                }) {
                    Text("Delete", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatusDot(status: ModelStatus) {
    val color = when (status) {
        ModelStatus.READY -> StatusReady
        ModelStatus.LOADING -> StatusLoading
        ModelStatus.ERROR -> StatusError
        ModelStatus.NOT_FOUND -> StatusNotFound
    }
    Box(
        modifier = Modifier
            .size(10.dp)
            .background(color, CircleShape)
    )
}

private fun statusLabel(status: ModelStatus): String = when (status) {
    ModelStatus.READY -> "Ready"
    ModelStatus.LOADING -> "Loading..."
    ModelStatus.ERROR -> "Error"
    ModelStatus.NOT_FOUND -> "Not found"
}

@Composable
private fun LogEntryRow(
    entry: AiProcessingLogEntity,
    dateFormat: DateFormat,
    showDetails: Boolean = false
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val isCloud = entry.executionTarget == "cloud"
    var expanded by remember { mutableStateOf(false) }
    var showJsonDialog by remember { mutableStateOf(false) }

    StitchGlassBox(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        alpha = 0.72f
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (entry.success) Icons.Filled.CheckCircle else Icons.Filled.Error,
                    contentDescription = null,
                    tint = if (entry.success) StatusReady else StatusError,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = entry.providerName ?: entry.modelUsed,
                            style = typography.bodyMain,
                            color = colors.onSurface,
                            maxLines = 1
                        )
                        if (isCloud) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "CLOUD",
                                style = typography.metadata,
                                color = Color(0xFF2196F3),
                                modifier = Modifier
                                    .background(
                                        Color(0xFF2196F3).copy(alpha = 0.12f),
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        } else if (entry.executionTarget == "local") {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LOCAL",
                                style = typography.metadata,
                                color = StatusReady,
                                modifier = Modifier
                                    .background(
                                        StatusReady.copy(alpha = 0.12f),
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        entry.promptType?.let { type ->
                            Text(
                                text = type,
                                style = typography.metadata,
                                color = Color(0xFFFF9800),
                                modifier = Modifier
                                    .background(
                                        Color(0xFFFF9800).copy(alpha = 0.10f),
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        if (entry.providerName != null && entry.providerName != entry.modelUsed) {
                            Text(
                                text = "model: ${entry.modelUsed}",
                                style = typography.metadata,
                                color = colors.outline
                            )
                        }
                    }

                    Text(
                        text = "${entry.inferenceMs}ms \u00b7 ${dateFormat.format(Date(entry.createdAt))}",
                        style = typography.metadata,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(8.dp))

                entry.userMode?.let {
                    DetailLine("Mode", it)
                }
                entry.taskType?.let {
                    DetailLine("Task", it)
                }
                entry.networkState?.let {
                    DetailLine("Network", it)
                }
                entry.batteryState?.let {
                    DetailLine("Battery", it)
                }
                entry.routingReason?.let { reason ->
                    DetailLine("Routing", reason)
                }
                if (entry.wasBackground) {
                    DetailLine("Background", "Yes")
                }
                if (entry.fallbackCount > 0) {
                    DetailLine("Fallbacks", entry.fallbackCount.toString())
                }
                entry.errorMessage?.let {
                    DetailLine("Error", it)
                }

                if (showDetails) {
                    entry.inputText?.let { input ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Input:", style = typography.metadata, color = colors.primaryContainer)
                        Text(
                            text = input.take(800),
                            style = typography.metadata,
                            color = colors.onSurfaceVariant,
                            maxLines = 10
                        )
                    }
                    entry.outputText?.let { output ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Output:", style = typography.metadata, color = colors.primaryContainer)
                        Text(
                            text = output.take(800),
                            style = typography.metadata,
                            color = colors.onSurfaceVariant,
                            maxLines = 10
                        )
                    }

                    val hasJson = entry.requestJson != null || entry.responseJson != null
                    if (hasJson) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "\uD83D\uDD0D  View Full JSON",
                            style = typography.bodyMain,
                            color = Color(0xFF2196F3),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showJsonDialog = true }
                                .background(
                                    Color(0xFF2196F3).copy(alpha = 0.08f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    if (showJsonDialog) {
        JsonDetailDialog(
            entry = entry,
            onDismiss = { showJsonDialog = false }
        )
    }
}

@Composable
private fun JsonDetailDialog(
    entry: AiProcessingLogEntity,
    onDismiss: () -> Unit
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val scrollState = rememberScrollState()

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(500.dp)
                .background(colors.surface, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.verticalScroll(scrollState)) {
                Text(
                    text = "AI Processing Detail",
                    style = typography.h2,
                    color = colors.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                DetailLine("Provider", entry.providerName ?: "—")
                DetailLine("Model", entry.modelUsed)
                DetailLine("Target", entry.executionTarget ?: "—")
                DetailLine("Task", entry.promptType)
                DetailLine("Latency", "${entry.inferenceMs}ms")
                DetailLine("Success", if (entry.success) "Yes" else "No")
                entry.errorMessage?.let { DetailLine("Error", it) }

                entry.requestJson?.let { json ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Request JSON:", style = typography.bodyMain, color = Color(0xFF4CAF50))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatJson(json),
                        style = typography.metadata.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceVariant, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    )
                }

                entry.responseJson?.let { json ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Response JSON:", style = typography.bodyMain, color = Color(0xFF2196F3))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatJson(json),
                        style = typography.metadata.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceVariant, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    )
                }

                entry.inputText?.let { input ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Input Text:", style = typography.bodyMain, color = Color(0xFFFF9800))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = input,
                        style = typography.metadata,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceVariant, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    )
                }

                entry.outputText?.let { output ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Output Text:", style = typography.bodyMain, color = Color(0xFF9C27B0))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = output,
                        style = typography.metadata,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceVariant, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private fun formatJson(raw: String): String {
    return try {
        val gson = com.google.gson.GsonBuilder().setPrettyPrinting().create()
        val element = com.google.gson.JsonParser.parseString(raw)
        gson.toJson(element)
    } catch (_: Exception) {
        raw
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Row {
        Text("$label: ", style = typography.metadata, color = colors.outline)
        Text(value, style = typography.metadata, color = colors.onSurfaceVariant)
    }
}
