package com.memoryai.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class StitchColors(
    val primary: Color = Color(0xFF24389C),
    val onPrimary: Color = Color(0xFFFFFFFF),
    val primaryContainer: Color = Color(0xFF3F51B5),
    val onPrimaryContainer: Color = Color(0xFFCACFFF),
    val inversePrimary: Color = Color(0xFFBAC3FF),
    val surface: Color = Color(0xFFFBF8FF),
    val surfaceContainerLowest: Color = Color(0xFFFFFFFF),
    val surfaceContainerLow: Color = Color(0xFFF4F2FC),
    val surfaceContainer: Color = Color(0xFFEFEDF6),
    val surfaceContainerHigh: Color = Color(0xFFE9E7F0),
    val surfaceContainerHighest: Color = Color(0xFFE3E1EA),
    val surfaceVariant: Color = Color(0xFFE3E1EA),
    val onSurface: Color = Color(0xFF1A1B22),
    val onSurfaceVariant: Color = Color(0xFF454652),
    val outline: Color = Color(0xFF757684),
    val outlineVariant: Color = Color(0xFFC5C5D4),
    val secondary: Color = Color(0xFF4A626D),
    val secondaryContainer: Color = Color(0xFFCDE6F4),
    val tertiary: Color = Color(0xFF6C3400),
    val tertiaryContainer: Color = Color(0xFF8F4700),
    val error: Color = Color(0xFFBA1A1A),
    val errorContainer: Color = Color(0xFFFFDAD6),
    val inverseSurface: Color = Color(0xFF2F3037),
    val inverseOnSurface: Color = Color(0xFFF2EFF9),
    val primaryFixed: Color = Color(0xFFDEE0FF),
    val secondaryFixed: Color = Color(0xFFCDE6F4),
    val tertiaryFixed: Color = Color(0xFFFFDCC6),
    val surfaceTint: Color = Color(0xFF4355B9),
    val appBarBackground: Color = Color(0xFFF8F9FA),
    val recessedInput: Color = Color(0xFFF1F3F5),

    // Category bar colors
    val categoryIdea: Color = Color(0xFFF97316),
    val categoryPerson: Color = Color(0xFF14B8A6),
    val categoryShopping: Color = Color(0xFF3B82F6),
    val categoryTask: Color = Color(0xFFF59E0B),
    val categoryEvent: Color = Color(0xFFEC4899),
    val categoryWork: Color = Color(0xFF8F4700),
    val categoryPersonal: Color = Color(0xFFCDE6F4),
    val categoryDocument: Color = Color(0xFF4A626D),
    val categoryHealth: Color = Color(0xFF14B8A6),
    val categoryGeneral: Color = Color(0xFF757684),
    val categoryFinancial: Color = Color(0xFF3B82F6),
    val categoryLearning: Color = Color(0xFFF97316),
    val categoryLocation: Color = Color(0xFF008080),

    val navInactive: Color = Color(0xFF94A3B8),
    val navActive: Color = Color(0xFF3F51B5),
    val primaryFixedDim: Color = Color(0xFFBAC3FF),
    val onSecondaryContainer: Color = Color(0xFF506873),
    val onTertiaryContainer: Color = Color(0xFFFFC7A2),
    val cardWhite80: Color = Color(0xCCFFFFFF),
    val cardWhite70: Color = Color(0xB3FFFFFF),
    val cardWhite60: Color = Color(0x99FFFFFF),
    val cardWhite90: Color = Color(0xE6FFFFFF),
    val scrimDark: Color = Color(0x662F3037),
    val borderWhite50: Color = Color(0x80FFFFFF),
    val borderWhite40: Color = Color(0x66FFFFFF),
    val borderWhite20: Color = Color(0x33FFFFFF)
)

val LocalStitchColors = staticCompositionLocalOf { StitchColors() }
