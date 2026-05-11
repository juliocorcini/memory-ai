package com.memoryai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

@Immutable
data class StitchShapes(
    val small: RoundedCornerShape = RoundedCornerShape(4.dp),
    val medium: RoundedCornerShape = RoundedCornerShape(8.dp),
    val card: RoundedCornerShape = RoundedCornerShape(12.dp),
    val cardXl: RoundedCornerShape = RoundedCornerShape(20.dp),
    val panel: RoundedCornerShape = RoundedCornerShape(16.dp),
    val glassPanel: RoundedCornerShape = RoundedCornerShape(24.dp),
    val pill: RoundedCornerShape = RoundedCornerShape(9999.dp),
    val bottomSheet: RoundedCornerShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    val bottomNav: RoundedCornerShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    val expandedNav: RoundedCornerShape = RoundedCornerShape(32.dp)
)

val LocalStitchShapes = staticCompositionLocalOf { StitchShapes() }
