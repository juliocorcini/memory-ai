package com.memoryai.features.feed.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.memoryai.R
import com.memoryai.ui.theme.StitchTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextCaptureSheet(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val textState = remember { mutableStateOf("") }
    val colors = StitchTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = StitchTheme.shapes.bottomSheet,
        containerColor = colors.surfaceContainerLowest,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = modifier.navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StitchTheme.spacing.marginPage)
                .padding(bottom = StitchTheme.spacing.stackLg)
                .imePadding()
        ) {
            Text(
                text = stringResource(R.string.text_capture_title),
                style = StitchTheme.typography.h2,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
            TextField(
                value = textState.value,
                onValueChange = { textState.value = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                textStyle = StitchTheme.typography.displayMemory.copy(
                    fontSize = StitchTheme.typography.displayMemory.fontSize,
                    lineHeight = StitchTheme.typography.bodyMain.lineHeight
                ),
                placeholder = {
                    Text(
                        text = stringResource(R.string.text_capture_placeholder),
                        style = StitchTheme.typography.bodyMain,
                        color = colors.outline
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.recessedInput,
                    unfocusedContainerColor = colors.recessedInput,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    cursorColor = colors.primaryContainer,
                    focusedTextColor = colors.onSurface,
                    unfocusedTextColor = colors.onSurface
                )
            )
            Spacer(modifier = Modifier.height(StitchTheme.spacing.stackMd))
            Button(
                onClick = {
                    val t = textState.value.trim()
                    if (t.isNotEmpty()) {
                        onSave(t)
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = StitchTheme.shapes.card,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    style = StitchTheme.typography.h2
                )
            }
        }
    }
}
