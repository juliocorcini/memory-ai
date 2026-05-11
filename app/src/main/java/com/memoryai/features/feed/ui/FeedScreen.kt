package com.memoryai.features.feed.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.ViewTimeline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.memoryai.R
import com.memoryai.core.model.DailyInsight
import com.memoryai.core.model.Memory
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.navigation.Screen
import com.memoryai.ui.components.AiProcessingBadge
import com.memoryai.ui.components.CategoryBadge
import com.memoryai.ui.components.MemoryCard
import com.memoryai.ui.components.MemoryCardAction
import com.memoryai.ui.components.UrgencyIndicator
import com.memoryai.ui.components.memoryDisplayBody
import com.memoryai.ui.components.memoryDisplayText
import com.memoryai.ui.components.memoryDisplayTitle
import com.memoryai.ui.components.memoryShareText
import com.memoryai.ui.theme.StitchTheme
import java.io.File
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: FeedViewModel,
    navController: NavController,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val pullState = rememberPullToRefreshState()
    var showTextSheet by remember { mutableStateOf(false) }
    val colors = StitchTheme.colors
    val context = LocalContext.current
    val shareChooserTitle = stringResource(R.string.share_chooser_title)

    fun handleMemoryAction(memory: Memory, action: MemoryCardAction) {
        when (action) {
            MemoryCardAction.EDIT -> navController.navigate(Screen.MemoryDetail.createRoute(memory.id))
            MemoryCardAction.DELETE -> viewModel.deleteMemory(memory.id)
            MemoryCardAction.REPROCESS -> viewModel.reprocessMemory(memory.id)
            MemoryCardAction.SHARE -> {
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, memory.memoryShareText())
                }
                context.startActivity(android.content.Intent.createChooser(shareIntent, shareChooserTitle))
            }
        }
    }

    val textCaptureTick by com.memoryai.MainActivity.textCaptureSignal.collectAsStateWithLifecycle()
    LaunchedEffect(textCaptureTick) {
        if (textCaptureTick > 0) {
            showTextSheet = true
            com.memoryai.MainActivity.consumeTextCapture()
        }
    }

    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    var capturedPhotoPath by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingPhotoFile?.let { file ->
                capturedPhotoPath = file.absolutePath
            }
        } else {
            pendingPhotoFile = null
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val photoDir = File(context.filesDir, "photos").also { it.mkdirs() }
            val photoFile = File(photoDir, "photo_${System.currentTimeMillis()}.jpg")
            pendingPhotoFile = photoFile
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            cameraLauncher.launch(uri)
        }
    }

    val photoCaptureSignalTick by com.memoryai.MainActivity.photoCaptureSignal.collectAsStateWithLifecycle()
    LaunchedEffect(photoCaptureSignalTick) {
        if (photoCaptureSignalTick > 0) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            com.memoryai.MainActivity.consumePhotoCapture()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refresh() },
            state = pullState,
            modifier = Modifier.fillMaxSize()
        ) {
            when (val state = uiState) {
                FeedUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.primaryContainer)
                    }
                }

                FeedUiState.Empty -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            top = StitchTheme.spacing.stackMd,
                            bottom = StitchTheme.spacing.bottomSafeZone + 88.dp
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item { QuickAccessCarousel(navController = navController) }
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = StitchTheme.spacing.marginPage,
                                        vertical = StitchTheme.spacing.stackLg
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.feed_empty_message),
                                    style = StitchTheme.typography.bodyMain,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is FeedUiState.Content -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            top = StitchTheme.spacing.stackMd,
                            bottom = StitchTheme.spacing.bottomSafeZone + 88.dp
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item { DailyInsightCarousel(insights = state.dailyInsights) }
                        item { QuickAccessCarousel(navController = navController) }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = StitchTheme.spacing.marginPage)
                                    .padding(bottom = StitchTheme.spacing.stackMd),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.feed_recent_flow),
                                    style = StitchTheme.typography.h2,
                                    color = colors.onSurface
                                )
                            }
                        }
                        items(
                            items = state.feedItems,
                            key = { it.id }
                        ) { item ->
                            when (item) {
                                is FeedItem.SingleMemory -> {
                                    val memory = item.memory
                                    MemoryCard(
                                        memory = memory,
                                        modifier = Modifier
                                            .padding(horizontal = StitchTheme.spacing.marginPage)
                                            .padding(bottom = StitchTheme.spacing.gutterCard),
                                        onClick = {
                                            navController.navigate(Screen.MemoryDetail.createRoute(memory.id))
                                        },
                                        onAction = { action -> handleMemoryAction(memory, action) }
                                    )
                                }

                                is FeedItem.MultiNoteGroup -> {
                                    MultiNoteGroupCard(
                                        group = item,
                                        modifier = Modifier
                                            .padding(horizontal = StitchTheme.spacing.marginPage)
                                            .padding(bottom = StitchTheme.spacing.gutterCard),
                                        onParentClick = {
                                            navController.navigate(Screen.MemoryDetail.createRoute(item.parent.id))
                                        },
                                        onChildClick = { child ->
                                            navController.navigate(Screen.MemoryDetail.createRoute(child.id))
                                        },
                                        onParentAction = { action ->
                                            handleMemoryAction(item.parent, action)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTextSheet) {
        TextCaptureSheet(
            onDismiss = { showTextSheet = false },
            onSave = { text ->
                viewModel.saveTextMemory(text)
                showTextSheet = false
            }
        )
    }

    if (capturedPhotoPath != null) {
        PhotoAnnotationSheet(
            photoPath = capturedPhotoPath!!,
            onDismiss = {
                capturedPhotoPath = null
                pendingPhotoFile = null
            },
            onSave = { path, note ->
                viewModel.savePhotoMemory(path, note)
                capturedPhotoPath = null
                pendingPhotoFile = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoAnnotationSheet(
    photoPath: String,
    onDismiss: () -> Unit,
    onSave: (path: String, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var noteText by remember { mutableStateOf("") }
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface
    ) {
        Column(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .padding(horizontal = StitchTheme.spacing.marginPage)
                .padding(bottom = StitchTheme.spacing.bottomSafeZone + 16.dp)
        ) {
            Text(
                text = stringResource(R.string.action_save_photo_memory),
                style = typography.h2,
                color = colors.onSurface
            )
            Spacer(modifier = androidx.compose.ui.Modifier.height(12.dp))
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(File(photoPath))
                    .build(),
                contentDescription = "Captured photo",
                contentScale = ContentScale.Crop,
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(modifier = androidx.compose.ui.Modifier.height(12.dp))
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.photo_annotation_title)) },
                placeholder = { Text(stringResource(R.string.photo_annotation_placeholder)) },
                minLines = 2,
                maxLines = 4
            )
            Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))
            Row(
                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = androidx.compose.ui.Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = { onSave(photoPath, noteText) },
                    modifier = androidx.compose.ui.Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DailyInsightCarousel(
    insights: List<DailyInsight>,
    modifier: Modifier = Modifier
) {
    if (insights.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { insights.size })

    LaunchedEffect(insights.size, pagerState) {
        if (insights.size < 2) return@LaunchedEffect
        while (true) {
            delay(6_000)
            if (!pagerState.isScrollInProgress) {
                val nextPage = (pagerState.currentPage + 1) % insights.size
                pagerState.animateScrollToPage(nextPage)
            }
        }
    }

    Column(modifier = modifier.padding(bottom = StitchTheme.spacing.stackLg)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = StitchTheme.spacing.marginPage),
            pageSpacing = StitchTheme.spacing.gutterCard,
            modifier = Modifier
                .fillMaxWidth()
                .height(174.dp)
        ) { page ->
            DailyInsightCard(
                insight = insights[page],
                modifier = Modifier.fillMaxSize()
            )
        }
        if (insights.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = StitchTheme.spacing.stackSm),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                insights.forEachIndexed { index, _ ->
                    val selected = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = if (selected) 18.dp else 6.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) {
                                    StitchTheme.colors.primaryContainer
                                } else {
                                    StitchTheme.colors.outlineVariant
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyInsightCard(
    insight: DailyInsight,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Box(
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = StitchTheme.shapes.glassPanel,
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.04f)
            )
            .clip(StitchTheme.shapes.glassPanel)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        colors.surfaceContainerLowest.copy(alpha = 0.96f),
                        colors.primaryFixed.copy(alpha = 0.38f),
                        colors.surfaceContainerLow.copy(alpha = 0.86f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.6f),
                shape = StitchTheme.shapes.glassPanel
            )
            .padding(18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.daily_insight_title),
                    style = typography.metadata,
                    color = colors.primaryContainer
                )
            }
            Text(
                text = insight.title,
                style = typography.h2,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = insight.body,
                style = typography.bodySecondary,
                color = colors.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            val actionLabel = insight.actionLabel?.takeIf { it.isNotBlank() }
            if (actionLabel != null) {
                Text(
                    text = actionLabel,
                    style = typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MultiNoteGroupCard(
    group: FeedItem.MultiNoteGroup,
    onParentClick: () -> Unit,
    onChildClick: (Memory) -> Unit,
    onParentAction: (MemoryCardAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val parent = group.parent

    Surface(
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = StitchTheme.shapes.cardXl,
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.04f)
            ),
        shape = StitchTheme.shapes.cardXl,
        color = Color.White.copy(alpha = 0.82f)
    ) {
        Box(
            modifier = Modifier
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.5f),
                    shape = StitchTheme.shapes.cardXl
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(StitchTheme.spacing.gutterCard)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(3.dp)
                        .background(categoryBarColor(parent), RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(StitchTheme.spacing.stackMd))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackMd)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onParentClick),
                            verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(category = parent.category)
                                MultiNotePill(text = stringResource(R.string.memory_card_multi_note))
                                MultiNotePill(
                                    text = pluralStringResource(
                                        R.plurals.feed_multi_note_count,
                                        group.children.size,
                                        group.children.size
                                    )
                                )
                                if (parent.processingStatus !in FEED_TERMINAL_STATUSES) {
                                    AiProcessingBadge()
                                }
                            }
                            Text(
                                text = parent.memoryDisplayTitle(),
                                style = typography.h2,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.feed_view_details),
                                    style = typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryContainer
                                )
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.primaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        MemoryActionMenu(onAction = onParentAction)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)) {
                        group.children.forEachIndexed { index, child ->
                            MultiNoteChildRow(
                                memory = child,
                                isLast = index == group.children.lastIndex,
                                onClick = { onChildClick(child) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiNoteChildRow(
    memory: Memory,
    isLast: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    val title = memory.memoryDisplayTitle()
    val body = memory.memoryDisplayBody()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(22.dp)
                .fillMaxHeight()
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer.copy(alpha = 0.55f))
                    .align(Alignment.TopCenter)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .padding(top = 24.dp)
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(colors.outlineVariant.copy(alpha = 0.7f))
                        .align(Alignment.TopCenter)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(StitchTheme.shapes.medium)
                .background(colors.surfaceContainerLowest.copy(alpha = 0.52f))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
            ) {
                CategoryBadge(category = memory.category)
                UrgencyIndicator(urgency = memory.urgency)
                if (memory.processingStatus !in FEED_TERMINAL_STATUSES) {
                    AiProcessingBadge()
                }
            }
            Text(
                text = title,
                style = typography.bodyMain.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (body.isNotBlank()) {
                Text(
                    text = body,
                    style = typography.bodySecondary,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MultiNotePill(
    text: String,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    Row(
        modifier = modifier
            .clip(StitchTheme.shapes.pill)
            .background(colors.primaryFixed.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = StitchTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
            color = colors.primaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MemoryActionMenu(
    onAction: (MemoryCardAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.memory_actions_menu),
                tint = StitchTheme.colors.onSurfaceVariant
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit)) },
                onClick = {
                    expanded = false
                    onAction(MemoryCardAction.EDIT)
                },
                leadingIcon = {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_reprocess)) },
                onClick = {
                    expanded = false
                    onAction(MemoryCardAction.REPROCESS)
                },
                leadingIcon = {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                onClick = {
                    expanded = false
                    onAction(MemoryCardAction.SHARE)
                },
                leadingIcon = {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = Color(0xFFF44336)) },
                onClick = {
                    expanded = false
                    onAction(MemoryCardAction.DELETE)
                },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = Color(0xFFF44336),
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
        }
    }
}

private val FEED_TERMINAL_STATUSES = setOf(
    ProcessingStatus.DONE,
    ProcessingStatus.FAILED,
    ProcessingStatus.SAVED
)

@Composable
private fun categoryBarColor(memory: Memory): Color {
    val colors = StitchTheme.colors
    return when (memory.category) {
        com.memoryai.core.model.MemoryCategory.TASK -> colors.categoryTask
        com.memoryai.core.model.MemoryCategory.IDEA -> colors.categoryIdea
        com.memoryai.core.model.MemoryCategory.PERSON -> colors.categoryPerson
        com.memoryai.core.model.MemoryCategory.EVENT -> colors.categoryEvent
        com.memoryai.core.model.MemoryCategory.HEALTH -> colors.categoryHealth
        com.memoryai.core.model.MemoryCategory.FINANCIAL -> colors.categoryFinancial
        com.memoryai.core.model.MemoryCategory.SHOPPING -> colors.categoryShopping
        com.memoryai.core.model.MemoryCategory.LOCATION -> colors.categoryLocation
        com.memoryai.core.model.MemoryCategory.LEARNING -> colors.categoryLearning
        com.memoryai.core.model.MemoryCategory.GENERAL -> colors.categoryGeneral
    }
}

@Composable
private fun QuickAccessCarousel(navController: NavController) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography

    Column(modifier = Modifier.padding(bottom = StitchTheme.spacing.stackLg)) {
        Text(
            text = "QUICK ACCESS",
            style = typography.labelCaps,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(
                horizontal = StitchTheme.spacing.marginPage,
                vertical = 0.dp
            ).padding(bottom = 12.dp)
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = StitchTheme.spacing.marginPage),
            horizontalArrangement = Arrangement.spacedBy(StitchTheme.spacing.gutterCard)
        ) {
            QuickAccessItem(
                icon = Icons.Outlined.CheckCircle,
                label = "Tasks",
                bgColor = colors.categoryTask.copy(alpha = 0.15f),
                iconColor = colors.categoryTask,
                onClick = { navController.navigate(Screen.Tasks.route) }
            )
            QuickAccessItem(
                icon = Icons.Outlined.Notifications,
                label = "Reminders",
                bgColor = colors.primaryFixedDim.copy(alpha = 0.15f),
                iconColor = colors.primary,
                onClick = { navController.navigate(Screen.Reminders.route) }
            )
            QuickAccessItem(
                icon = Icons.Outlined.Groups,
                label = "People Hub",
                bgColor = colors.secondaryContainer,
                iconColor = colors.onSecondaryContainer,
                onClick = { navController.navigate(Screen.PeopleHub.route) }
            )
            QuickAccessItem(
                icon = Icons.Outlined.RecordVoiceOver,
                label = "Meeting Mode",
                bgColor = colors.tertiaryContainer.copy(alpha = 0.2f),
                iconColor = colors.tertiary,
                onClick = { navController.navigate(Screen.Meeting.route) }
            )
            QuickAccessItem(
                icon = Icons.Outlined.ViewTimeline,
                label = "Weekly Digest",
                bgColor = colors.primaryContainer.copy(alpha = 0.1f),
                iconColor = colors.primary,
                onClick = { navController.navigate(Screen.Digests.route) }
            )
            QuickAccessItem(
                icon = Icons.Outlined.Analytics,
                label = "Reports",
                bgColor = colors.errorContainer.copy(alpha = 0.4f),
                iconColor = colors.error,
                onClick = { navController.navigate(Screen.Reports.route) }
            )
            QuickAccessItem(
                icon = Icons.Outlined.FileUpload,
                label = "Import Notes",
                bgColor = colors.primaryFixed.copy(alpha = 0.55f),
                iconColor = colors.primaryContainer,
                onClick = { navController.navigate(Screen.BulkImport.route) }
            )
        }
    }
}

@Composable
private fun QuickAccessItem(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    iconColor: Color,
    onClick: () -> Unit
) {
    val colors = StitchTheme.colors
    val typography = StitchTheme.typography
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(120.dp, 110.dp)
            .shadow(
                elevation = 2.dp,
                shape = StitchTheme.shapes.card,
                ambientColor = Color.Black.copy(alpha = 0.02f),
                spotColor = Color.Black.copy(alpha = 0.02f)
            )
            .clip(StitchTheme.shapes.card)
            .background(colors.surfaceContainerLow)
            .border(
                width = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.2f),
                shape = StitchTheme.shapes.card
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = label,
            style = typography.metadata,
            color = colors.onSurface
        )
    }
}
