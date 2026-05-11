package com.memoryai.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class StitchSpacing(
    val unit: Dp = 4.dp,
    val stackSm: Dp = 8.dp,
    val stackMd: Dp = 16.dp,
    val stackLg: Dp = 32.dp,
    val gutterCard: Dp = 16.dp,
    val marginPage: Dp = 24.dp,
    val bottomSafeZone: Dp = 120.dp
)

val LocalStitchSpacing = staticCompositionLocalOf { StitchSpacing() }
