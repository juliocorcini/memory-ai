package com.memoryai.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.memoryai.ui.theme.StitchTheme

@Composable
fun StitchCheckCircle(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val colors = StitchTheme.colors
    val bgColor by animateColorAsState(
        targetValue = if (checked) colors.primaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "checkBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) Color.Transparent else colors.outlineVariant,
        animationSpec = tween(200),
        label = "checkBorder"
    )
    val iconColor by animateColorAsState(
        targetValue = if (checked) colors.onPrimary else Color.Transparent,
        animationSpec = tween(200),
        label = "checkIcon"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 1.5.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}
