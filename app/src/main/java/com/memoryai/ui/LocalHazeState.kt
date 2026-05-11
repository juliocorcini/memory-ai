package com.memoryai.ui

import androidx.compose.runtime.compositionLocalOf
import dev.chrisbanes.haze.HazeState

/** Shared with [androidx.compose.ui.Modifier.hazeSource] on the nav host for glass surfaces. */
val LocalHazeState = compositionLocalOf<HazeState?> { null }
