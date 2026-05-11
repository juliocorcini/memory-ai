package com.memoryai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.memoryai.core.model.Urgency
import com.memoryai.ui.theme.MemoryAITheme
import com.memoryai.ui.theme.StitchTheme

@Composable
fun UrgencyIndicator(
    urgency: Urgency,
    modifier: Modifier = Modifier
) {
    if (urgency == Urgency.NONE) return
    val colors = StitchTheme.colors
    val color: Color = when (urgency) {
        Urgency.HIGH -> colors.error
        Urgency.MEDIUM -> Color(0xFFF59E0B)
        Urgency.LOW -> Color(0xFF3B82F6)
        Urgency.NONE -> Color.Transparent
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Preview(showBackground = true)
@Composable
private fun UrgencyIndicatorPreview() {
    MemoryAITheme {
        UrgencyIndicator(Urgency.HIGH)
    }
}
