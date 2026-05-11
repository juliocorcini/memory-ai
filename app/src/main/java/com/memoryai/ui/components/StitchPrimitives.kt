package com.memoryai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.memoryai.R
import com.memoryai.ui.theme.StitchTheme

@Composable
fun StitchBackHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = StitchTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = StitchTheme.spacing.stackSm)
            .padding(top = StitchTheme.spacing.stackSm, bottom = StitchTheme.spacing.stackSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = colors.primaryContainer
            )
        }
        Text(
            text = title,
            style = StitchTheme.typography.h1,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
fun StitchScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val colors = StitchTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StitchTheme.spacing.stackSm)
    ) {
        Text(
            text = title,
            style = StitchTheme.typography.displayMemory,
            color = colors.onSurface
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = StitchTheme.typography.bodySecondary,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StitchSectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = StitchTheme.typography.labelCaps,
        color = StitchTheme.colors.outline,
        modifier = modifier
    )
}

@Composable
fun StitchGlassBox(
    modifier: Modifier = Modifier,
    alpha: Float = 0.80f,
    radius: RoundedCornerShape? = null,
    backgroundColor: Color = Color.White.copy(alpha = alpha),
    shadowElevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = radius ?: StitchTheme.shapes.cardXl
    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.04f)
            )
            .clip(shape)
            .background(backgroundColor)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.5f),
                shape = shape
            ),
        content = content
    )
}

@Composable
fun StitchListActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    iconTint: Color = StitchTheme.colors.primaryContainer,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = StitchTheme.colors
    val clickableModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickableModifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(StitchTheme.spacing.stackMd))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = StitchTheme.typography.bodyMain,
                color = colors.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = StitchTheme.typography.metadata,
                    color = colors.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}
