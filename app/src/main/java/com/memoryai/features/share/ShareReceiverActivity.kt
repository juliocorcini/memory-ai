package com.memoryai.features.share

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memoryai.R
import com.memoryai.ui.theme.MemoryAITheme
import com.memoryai.ui.theme.StitchTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ShareReceiverActivity : ComponentActivity() {

    private val viewModel: ShareReceiverViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (intent?.action != Intent.ACTION_SEND) {
            finish()
            return
        }

        if (intent.type?.startsWith("image/") == true) {
            val imageUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (imageUri == null) {
                finish()
                return
            }
            val sourceApp = resolveShareSource()
            setContent {
                MemoryAITheme {
                    val done by viewModel.saveComplete.collectAsStateWithLifecycle()
                    LaunchedEffect(done) {
                        if (done) finish()
                    }
                    SharePreviewSheet(
                        previewText = "Photo shared from ${sourceApp ?: "another app"}",
                        sourceApp = sourceApp,
                        titleRes = R.string.share_preview_title_photo,
                        saveButtonRes = R.string.action_save_photo_memory,
                        onSave = { viewModel.saveSharedImage(imageUri, sourceApp) },
                        onDismiss = { finish() }
                    )
                }
            }
            return
        }

        if (intent.type?.startsWith("audio/") == true) {
            val audioUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (audioUri == null) {
                finish()
                return
            }
            val sourceApp = resolveShareSource()
            setContent {
                MemoryAITheme {
                    val done by viewModel.saveComplete.collectAsStateWithLifecycle()
                    LaunchedEffect(done) {
                        if (done) finish()
                    }
                    SharePreviewSheet(
                        previewText = "Audio shared from ${sourceApp ?: "another app"}",
                        sourceApp = sourceApp,
                        titleRes = R.string.share_preview_title,
                        saveButtonRes = R.string.action_save_memory,
                        onSave = { viewModel.saveSharedAudio(audioUri, sourceApp) },
                        onDismiss = { finish() }
                    )
                }
            }
            return
        }

        val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (shared.isEmpty()) {
            finish()
            return
        }

        val sourceApp = resolveShareSource()

        setContent {
            MemoryAITheme {
                val done by viewModel.saveComplete.collectAsStateWithLifecycle()
                LaunchedEffect(done) {
                    if (done) {
                        finish()
                    }
                }
                SharePreviewSheet(
                    previewText = shared,
                    sourceApp = sourceApp,
                    titleRes = R.string.share_preview_title,
                    saveButtonRes = R.string.action_save_memory,
                    onSave = { viewModel.saveSharedText(shared, sourceApp) },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun resolveShareSource(): String? {
        val referrerStr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            referrer?.host?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        return referrerStr ?: callingPackage
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharePreviewSheet(
    previewText: String,
    sourceApp: String?,
    titleRes: Int,
    saveButtonRes: Int,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = StitchTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = StitchTheme.shapes.bottomSheet,
        containerColor = colors.surfaceContainerLowest,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier.navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StitchTheme.spacing.marginPage)
                .padding(bottom = StitchTheme.spacing.stackLg)
        ) {
            Text(
                text = stringResource(titleRes),
                style = StitchTheme.typography.h2,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackSm))
            sourceApp?.let { pkg ->
                Text(
                    text = stringResource(R.string.share_source_label, pkg),
                    style = StitchTheme.typography.metadata,
                    color = colors.outline
                )
                Spacer(modifier = Modifier.height(StitchTheme.spacing.stackSm))
            }
            Text(
                text = previewText,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
                shape = StitchTheme.shapes.card,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimary
                )
            ) {
                Text(
                    text = stringResource(saveButtonRes),
                    style = StitchTheme.typography.h2
                )
            }
        }
    }
}
