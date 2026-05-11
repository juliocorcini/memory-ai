package com.memoryai.features.settings.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.memoryai.R
import com.memoryai.core.language.AppLanguages
import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.CloudAudioStrategy
import com.memoryai.ui.components.StitchGlassBox
import com.memoryai.ui.components.StitchSectionLabel
import com.memoryai.ui.theme.StitchTheme

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigatePeople: () -> Unit,
    onNavigateAssistant: () -> Unit,
    onNavigateDigests: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateImport: () -> Unit,
    onNavigateMeeting: () -> Unit,
    onNavigateAiStatus: () -> Unit,
    onNavigateProfile: () -> Unit,
    onNavigatePro: () -> Unit,
    onNavigateTasks: () -> Unit = {},
    onNavigateReminders: () -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    var responseModeExpanded by remember { mutableStateOf(false) }
    var cloudAudioStrategyExpanded by remember { mutableStateOf(false) }
    var cloudProvidersExpanded by remember { mutableStateOf(false) }
    var betaDialogVisible by remember { mutableStateOf(false) }
    var betaName by remember { mutableStateOf("") }
    var betaEmail by remember { mutableStateOf("") }
    var betaConsent by remember { mutableStateOf(false) }
    var permissionRefreshTick by remember { mutableStateOf(0) }
    val refreshMarker = permissionRefreshTick

    LaunchedEffect(uiState.exportUri) {
        if (uiState.exportUri != null) {
            viewModel.shareExport(context)
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearError()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefreshTick++
        viewModel.toggleNotifications(granted)
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionRefreshTick++
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionRefreshTick++
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        permissionRefreshTick++
        val granted = permissions.values.any { it }
        viewModel.toggleLocation(granted)
    }

    val micAllowed = remember(refreshMarker) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    val cameraAllowed = remember(refreshMarker) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }
    val locationAllowed = remember(refreshMarker) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }
    val notificationsAllowed = remember(refreshMarker) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    val userMode = AiProcessingMode.fromKey(uiState.aiProcessingMode)
    val showCloudAudioStrategy =
        userMode == AiProcessingMode.CLOUD_FIRST ||
            (userMode == AiProcessingMode.BALANCED && uiState.cloudFallbackEnabled)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .verticalScroll(rememberScrollState())
    ) {
        SettingsTopBar(
            title = stringResource(R.string.settings_title),
            onBack = onBack
        )

        Column(
            modifier = Modifier.padding(horizontal = StitchTheme.spacing.marginPage),
            verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackLg)
        ) {
            SettingsProfileCard(
                userName = uiState.userName,
                userEmail = uiState.userEmail,
                userPhotoUri = uiState.userPhotoUri,
                onClick = onNavigateProfile
            )

            SettingsGroup(title = "Features") {
                NavigationActionRow(
                    icon = Icons.Filled.Checklist,
                    title = "Action Items",
                    subtitle = "Your tasks from all memories",
                    onClick = onNavigateTasks
                )
                NavigationActionRow(
                    icon = Icons.Filled.Notifications,
                    title = "Reminders",
                    subtitle = "Overdue and upcoming events",
                    onClick = onNavigateReminders
                )
                NavigationActionRow(
                    icon = Icons.Filled.People,
                    title = "People Hub",
                    subtitle = "People mentioned in your memories",
                    onClick = onNavigatePeople
                )
                NavigationActionRow(
                    icon = Icons.Filled.Summarize,
                    title = "Weekly Digest",
                    subtitle = "Auto-generated weekly summaries",
                    onClick = onNavigateDigests
                )
                NavigationActionRow(
                    icon = Icons.Filled.Psychology,
                    title = "Reports",
                    subtitle = "On-demand memory reports",
                    onClick = onNavigateReports
                )
            }

            SettingsGroup(title = "Capture") {
                ToggleActionRow(
                    icon = Icons.Filled.LocationOn,
                    title = "Location",
                    subtitle = "Attach place context to new memories",
                    checked = uiState.locationEnabled && locationAllowed,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasFine) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                                return@ToggleActionRow
                            }
                        }
                        viewModel.toggleLocation(enabled)
                    },
                )
                PermissionStatusRow(
                    icon = Icons.Filled.Mic,
                    title = "Microphone",
                    subtitle = "Voice capture and meeting recording",
                    granted = micAllowed,
                    onRequest = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
                PermissionStatusRow(
                    icon = Icons.Filled.CameraAlt,
                    title = "Camera",
                    subtitle = "Photo memories and visual notes",
                    granted = cameraAllowed,
                    onRequest = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                )
                PermissionStatusRow(
                    icon = Icons.Filled.Notifications,
                    title = "Notifications",
                    subtitle = "Reminders and background processing status",
                    granted = notificationsAllowed,
                    onRequest = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    showDivider = false
                )
            }

            SettingsGroup(title = "AI Model") {
                NavigationActionRow(
                    icon = Icons.Filled.Memory,
                    title = "Model Selection",
                    subtitle = "Manage models · avg AI ${uiState.avgInferenceMs.toInt()} ms",
                    onClick = onNavigateAiStatus
                )
                LanguagePreferenceRow(
                    selectedLanguage = uiState.preferredLanguage,
                    onLanguageSelected = viewModel::setPreferredLanguage
                )
                ExpandableActionRow(
                    icon = Icons.Filled.Tune,
                    title = "Response Mode",
                    subtitle = AiProcessingMode.fromKey(uiState.aiProcessingMode).displayName,
                    expanded = responseModeExpanded,
                    onClick = { responseModeExpanded = !responseModeExpanded },
                )
                if (responseModeExpanded) {
                    AiProcessingModeSelector(
                        currentMode = AiProcessingMode.fromKey(uiState.aiProcessingMode),
                        onModeSelected = {
                            viewModel.setAiProcessingMode(it.key)
                            responseModeExpanded = false
                        }
                    )
                } else {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
                }
                if (showCloudAudioStrategy) {
                    val strategyKey = CloudAudioStrategy.normalize(uiState.cloudAudioStrategy)
                    val strategySubtitle = when (strategyKey) {
                        CloudAudioStrategy.GEMINI_MULTIMODAL ->
                            stringResource(R.string.cloud_audio_strategy_gemini)
                        CloudAudioStrategy.FAST_SPLIT ->
                            stringResource(R.string.cloud_audio_strategy_fast_split)
                        else -> stringResource(R.string.cloud_audio_strategy_auto)
                    }
                    ExpandableActionRow(
                        icon = Icons.Filled.Mic,
                        title = stringResource(R.string.cloud_audio_strategy_title),
                        subtitle = strategySubtitle,
                        expanded = cloudAudioStrategyExpanded,
                        onClick = { cloudAudioStrategyExpanded = !cloudAudioStrategyExpanded },
                    )
                    if (cloudAudioStrategyExpanded) {
                        CloudAudioStrategySelector(
                            currentStrategy = strategyKey,
                            onStrategySelected = {
                                viewModel.setCloudAudioStrategy(it)
                                cloudAudioStrategyExpanded = false
                            }
                        )
                    } else {
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
                    }
                }
                ToggleActionRow(
                    icon = Icons.Filled.Cloud,
                    title = "Cloud Fallback",
                    subtitle = "Use external AI when local processing is slow or unavailable",
                    checked = uiState.cloudFallbackEnabled,
                    onCheckedChange = { viewModel.setCloudFallbackEnabled(it) }
                )
                ExpandableActionRow(
                    icon = Icons.Filled.Cloud,
                    title = "Cloud Providers",
                    subtitle = selectedCloudProviderSummary(uiState.enabledCloudProviders),
                    expanded = cloudProvidersExpanded,
                    onClick = { cloudProvidersExpanded = !cloudProvidersExpanded },
                    showDivider = false
                )
                if (cloudProvidersExpanded) {
                    CloudProviderChecklist(
                        enabledProviders = uiState.enabledCloudProviders,
                        onToggle = { provider, enabled ->
                            viewModel.toggleCloudProvider(provider, enabled)
                        }
                    )
                }
            }

            SettingsGroup(title = "Privacy & Data") {
                NavigationActionRow(
                    icon = Icons.Filled.Groups,
                    title = stringResource(R.string.beta_checkin_settings_title),
                    subtitle = if (uiState.betaTesterName.isNotBlank() && uiState.betaTesterEmail.isNotBlank()) {
                        stringResource(R.string.beta_checkin_settings_registered)
                    } else {
                        stringResource(R.string.beta_checkin_settings_subtitle)
                    },
                    onClick = {
                        betaName = uiState.betaTesterName.ifBlank { uiState.userName.takeIf { it != "Memory AI" }.orEmpty() }
                        betaEmail = uiState.betaTesterEmail.ifBlank { uiState.userEmail }
                        betaConsent = uiState.betaTesterName.isNotBlank() && uiState.betaTesterEmail.isNotBlank()
                        betaDialogVisible = true
                    }
                )
                DisabledActionRow(
                    icon = Icons.Filled.Cloud,
                    title = "Cloud Sync (${uiState.pendingSyncCount} pending)",
                    subtitle = "Coming soon: sync memories across devices",
                )
                if (uiState.exporting) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            color = colors.primaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    NavigationActionRow(
                        icon = Icons.Filled.Code,
                        title = stringResource(R.string.export_json),
                        subtitle = "Export all memory data as JSON",
                        onClick = { viewModel.exportJson(context) }
                    )
                    NavigationActionRow(
                        icon = Icons.Filled.Description,
                        title = stringResource(R.string.export_markdown),
                        subtitle = "Create a readable memory archive",
                        onClick = { viewModel.exportMarkdown(context) }
                    )
                    NavigationActionRow(
                        icon = Icons.Filled.Download,
                        title = stringResource(R.string.export_csv),
                        subtitle = "Export structured rows for spreadsheets",
                        onClick = { viewModel.exportCsv(context) }
                    )
                }
            }

            SettingsGroup(title = "Account") {
                NavigationActionRow(
                    icon = Icons.Filled.Star,
                    title = "Memory AI Pro",
                    subtitle = "Upgrade for premium intelligence and cloud features",
                    onClick = onNavigatePro,
                    showDivider = false
                )
            }

            Text(
                text = stringResource(R.string.settings_version),
                style = typography.metadata,
                color = colors.outline,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(100.dp))
        }
    }

    if (betaDialogVisible) {
        BetaCheckInDialog(
            name = betaName,
            email = betaEmail,
            consentChecked = betaConsent,
            saving = uiState.betaCheckInSaving,
            onNameChange = { betaName = it },
            onEmailChange = { betaEmail = it },
            onConsentChange = { betaConsent = it },
            onDismiss = { betaDialogVisible = false },
            onConfirm = {
                viewModel.saveBetaTester(betaName, betaEmail)
                betaDialogVisible = false
            }
        )
    }
}

@Composable
private fun BetaCheckInDialog(
    name: String,
    email: String,
    consentChecked: Boolean,
    saving: Boolean,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onConsentChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val trimmedName = name.trim()
    val trimmedEmail = email.trim()
    val canSubmit = trimmedName.isNotBlank() &&
        trimmedEmail.contains("@") &&
        consentChecked &&
        !saving

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(text = stringResource(R.string.beta_checkin_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.beta_checkin_dialog_body),
                    style = StitchTheme.typography.bodySecondary,
                    color = StitchTheme.colors.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    enabled = !saving,
                    singleLine = true,
                    label = { Text(stringResource(R.string.beta_checkin_name_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = onEmailChange,
                    enabled = !saving,
                    singleLine = true,
                    label = { Text(stringResource(R.string.beta_checkin_email_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !saving) { onConsentChange(!consentChecked) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = consentChecked,
                        enabled = !saving,
                        onCheckedChange = onConsentChange
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.beta_checkin_consent),
                        style = StitchTheme.typography.metadata,
                        color = StitchTheme.colors.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit,
                onClick = onConfirm
            ) {
                Text(stringResource(R.string.beta_checkin_send))
            }
        },
        dismissButton = {
            TextButton(
                enabled = !saving,
                onClick = onDismiss
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private data class LanguageUiOption(
    val tag: String,
    val label: String
)

@Composable
private fun SettingsTopBar(
    title: String,
    onBack: () -> Unit
) {
    val colors = StitchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 3.dp,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.05f)
            )
            .background(colors.appBarBackground.copy(alpha = 0.82f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = colors.primaryContainer
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = title,
            style = StitchTheme.typography.h1,
            color = colors.primaryContainer
        )
    }
}

@Composable
private fun SettingsProfileCard(
    userName: String,
    userEmail: String,
    userPhotoUri: String,
    onClick: () -> Unit
) {
    val colors = StitchTheme.colors
    StitchGlassBox(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        alpha = 0.50f,
        radius = StitchTheme.shapes.card,
        backgroundColor = colors.surfaceContainer.copy(alpha = 0.50f),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier.padding(StitchTheme.spacing.gutterCard),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (userPhotoUri.isNotBlank()) {
                    AsyncImage(
                        model = userPhotoUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = colors.primaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = userName.ifBlank { stringResource(R.string.profile_default_name) },
                    style = StitchTheme.typography.h2,
                    color = colors.onSurface
                )
                Text(
                    text = userEmail.ifBlank { stringResource(R.string.profile_add_email) },
                    style = StitchTheme.typography.bodySecondary,
                    color = colors.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)) {
        SectionLabel(title)
        StitchGlassBox(
            modifier = Modifier.fillMaxWidth(),
            alpha = 0.50f,
            radius = StitchTheme.shapes.card,
            backgroundColor = StitchTheme.colors.surfaceContainer.copy(alpha = 0.50f),
            shadowElevation = 3.dp
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun NavigationActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = StitchTheme.colors.secondary,
    showDivider: Boolean = true
) {
    val colors = StitchTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(StitchTheme.spacing.gutterCard),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchTheme.typography.bodyMain,
                color = tint.takeIf { it == colors.error } ?: colors.onSurface
            )
            Text(
                text = subtitle,
                style = StitchTheme.typography.metadata,
                color = if (tint == colors.error) colors.error.copy(alpha = 0.7f) else colors.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = tint.copy(alpha = if (tint == colors.error) 0.5f else 1f),
            modifier = Modifier.size(16.dp)
        )
    }
    if (showDivider) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
    }
}

@Composable
private fun ExpandableActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val colors = StitchTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(StitchTheme.spacing.gutterCard),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                style = StitchTheme.typography.metadata,
                color = colors.onSurfaceVariant
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Filled.KeyboardArrowDown
            else Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(if (expanded) 20.dp else 16.dp)
        )
    }
    if (showDivider) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
    }
}

@Composable
private fun DisabledActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val colors = StitchTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(StitchTheme.spacing.gutterCard),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.outline,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = StitchTheme.typography.metadata,
                color = colors.outline
            )
        }
    }
    if (showDivider) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
    }
}

@Composable
private fun ToggleActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val colors = StitchTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(StitchTheme.spacing.gutterCard),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                style = StitchTheme.typography.metadata,
                color = colors.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
    if (showDivider) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onRequest: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val colors = StitchTheme.colors
    val statusColor = if (granted) Color(0xFF2E7D32) else colors.error
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(StitchTheme.spacing.gutterCard),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                style = StitchTheme.typography.metadata,
                color = colors.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier
                .clip(StitchTheme.shapes.pill)
                .background(statusColor.copy(alpha = if (granted) 0.12f else 0.08f))
                .border(
                    width = 1.dp,
                    color = statusColor.copy(alpha = if (granted) 0.16f else 0.22f),
                    shape = StitchTheme.shapes.pill
                )
                .clickable(enabled = !granted, onClick = onRequest)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (granted) "Allowed" else "Allow",
                style = StitchTheme.typography.metadata,
                color = statusColor
            )
        }
    }
    if (showDivider) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
    }
}

@Composable
private fun LanguagePreferenceRow(
    selectedLanguage: String,
    onLanguageSelected: (String) -> Unit
) {
    val colors = StitchTheme.colors
    val options = listOf(
        LanguageUiOption(AppLanguages.AUTO, stringResource(R.string.settings_language_auto)),
        LanguageUiOption(AppLanguages.PORTUGUESE_BRAZIL, stringResource(R.string.settings_language_pt_br)),
        LanguageUiOption(AppLanguages.ENGLISH_US, stringResource(R.string.settings_language_en_us)),
        LanguageUiOption(AppLanguages.SPANISH, stringResource(R.string.settings_language_es_es))
    )
    val selectedTag = AppLanguages.normalizeTag(selectedLanguage)
    val selectedLabel = options.firstOrNull { it.tag == selectedTag }?.label
        ?: stringResource(R.string.settings_language_auto)
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(StitchTheme.spacing.gutterCard),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Translate,
            contentDescription = null,
            tint = colors.primaryContainer,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_language_title),
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface
            )
            Text(
                text = stringResource(R.string.settings_language_subtitle),
                style = StitchTheme.typography.metadata,
                color = colors.onSurfaceVariant
            )
        }
        Box {
            Surface(
                modifier = Modifier.clickable { expanded = true },
                shape = StitchTheme.shapes.pill,
                color = colors.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedLabel,
                        style = StitchTheme.typography.metadata,
                        color = colors.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.settings_language_dropdown_cd),
                        tint = colors.outline,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            expanded = false
                            onLanguageSelected(option.tag)
                        }
                    )
                }
            }
        }
    }
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showDivider: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = StitchTheme.typography.bodyMain,
            color = StitchTheme.colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
    if (showDivider) {
        HorizontalDivider(color = StitchTheme.colors.outlineVariant.copy(alpha = 0.3f))
    }
}

@Composable
private fun SectionLabel(text: String) {
    StitchSectionLabel(
        text = text,
        modifier = Modifier.padding(top = StitchTheme.spacing.stackSm)
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    showDivider: Boolean = true
) {
    val colors = StitchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primaryContainer,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = StitchTheme.typography.bodyMain, color = colors.onSurface)
            Text(text = subtitle, style = StitchTheme.typography.metadata, color = colors.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = colors.outline,
            modifier = Modifier.size(16.dp)
        )
    }
    if (showDivider) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
    }
}

@Composable
private fun CloudAudioStrategySelector(
    currentStrategy: String,
    onStrategySelected: (String) -> Unit
) {
    val colors = StitchTheme.colors
    Text(
        text = stringResource(R.string.cloud_audio_strategy_description),
        style = StitchTheme.typography.metadata,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(
            horizontal = StitchTheme.spacing.gutterCard,
            vertical = 8.dp
        )
    )
    CloudAudioStrategyOption(
        title = stringResource(R.string.cloud_audio_strategy_auto),
        description = stringResource(R.string.cloud_audio_strategy_auto_description),
        selected = currentStrategy == CloudAudioStrategy.AUTO,
        onSelect = { onStrategySelected(CloudAudioStrategy.AUTO) }
    )
    CloudAudioStrategyOption(
        title = stringResource(R.string.cloud_audio_strategy_gemini),
        description = stringResource(R.string.cloud_audio_strategy_gemini_description),
        selected = currentStrategy == CloudAudioStrategy.GEMINI_MULTIMODAL,
        onSelect = { onStrategySelected(CloudAudioStrategy.GEMINI_MULTIMODAL) }
    )
    CloudAudioStrategyOption(
        title = stringResource(R.string.cloud_audio_strategy_fast_split),
        description = stringResource(R.string.cloud_audio_strategy_fast_split_description),
        selected = currentStrategy == CloudAudioStrategy.FAST_SPLIT,
        onSelect = { onStrategySelected(CloudAudioStrategy.FAST_SPLIT) }
    )
}

@Composable
private fun CloudAudioStrategyOption(
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val colors = StitchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(
                horizontal = StitchTheme.spacing.gutterCard,
                vertical = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface
            )
            Text(
                text = description,
                style = StitchTheme.typography.metadata,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiProcessingModeSelector(
    currentMode: AiProcessingMode,
    onModeSelected: (AiProcessingMode) -> Unit
) {
    val colors = StitchTheme.colors
    AiProcessingMode.entries.forEach { mode ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onModeSelected(mode) }
                .padding(
                    horizontal = StitchTheme.spacing.gutterCard,
                    vertical = 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = currentMode == mode,
                onClick = { onModeSelected(mode) }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.displayName,
                    style = StitchTheme.typography.bodyMain,
                    color = colors.onSurface
                )
                Text(
                    text = when (mode) {
                        AiProcessingMode.BALANCED -> "Best speed + privacy balance"
                        AiProcessingMode.LOCAL_ONLY -> "Everything on device. Slower."
                        AiProcessingMode.CLOUD_FIRST -> "Fastest. Sends content to providers."
                        AiProcessingMode.ASK_SENSITIVE -> "Asks before sending sensitive content."
                    },
                    style = StitchTheme.typography.metadata,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

private val CLOUD_PROVIDERS = listOf(
    "gemini" to "Google Gemini",
    "groq" to "Groq",
    "cerebras" to "Cerebras",
    "cloudflare" to "Cloudflare Workers AI",
    "mistral" to "Mistral",
    "openrouter" to "OpenRouter",
)

private fun selectedCloudProviderSummary(enabledProviders: Set<String>): String {
    if (enabledProviders.isEmpty()) return "No cloud providers selected"
    val labelsByKey = CLOUD_PROVIDERS.toMap()
    val labels = enabledProviders.mapNotNull { labelsByKey[it] }
    return if (labels.isEmpty()) "${enabledProviders.size} selected"
    else labels.take(2).joinToString(", ") +
        if (labels.size > 2) " +${labels.size - 2}" else ""
}

@Composable
private fun CloudProviderChecklist(
    enabledProviders: Set<String>,
    onToggle: (String, Boolean) -> Unit
) {
    val colors = StitchTheme.colors
    Text(
        text = "Cloud Providers",
        style = StitchTheme.typography.bodyMain,
        color = colors.onSurface,
        modifier = Modifier.padding(
            horizontal = StitchTheme.spacing.gutterCard,
            vertical = 8.dp
        )
    )
    CLOUD_PROVIDERS.forEach { (key, label) ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle(key, key !in enabledProviders) }
                .padding(
                    horizontal = StitchTheme.spacing.gutterCard,
                    vertical = 2.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = key in enabledProviders,
                onCheckedChange = { onToggle(key, it) }
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = StitchTheme.typography.metadata,
                color = colors.onSurface
            )
        }
    }
}

@Composable
private fun ExportRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    showDivider: Boolean = true
) {
    val colors = StitchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primaryContainer,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = title, style = StitchTheme.typography.bodyMain, color = colors.onSurface)
    }
    if (showDivider) {
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.3f))
    }
}
