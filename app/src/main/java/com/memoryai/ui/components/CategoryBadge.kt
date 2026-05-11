package com.memoryai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memoryai.R
import java.util.Locale
import com.memoryai.core.model.MemoryCategory
import com.memoryai.ui.theme.MemoryAITheme
import com.memoryai.ui.theme.StitchColors
import com.memoryai.ui.theme.StitchTheme

@Composable
fun CategoryBadge(
    category: MemoryCategory,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    val labelColor = categoryLabelColor(category, colors)
    val icon = categoryIcon(category)
    Row(
        modifier = modifier
            .background(
                color = labelColor.copy(alpha = 0.1f),
                shape = RoundedCornerShape(9999.dp)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = categoryLabel(category).uppercase(Locale.getDefault()),
            style = StitchTheme.typography.labelCaps.copy(
                fontSize = 10.sp,
                letterSpacing = 0.08.sp
            ),
            color = labelColor
        )
    }
}

@Composable
@ReadOnlyComposable
private fun categoryLabel(category: MemoryCategory): String = when (category) {
    MemoryCategory.TASK -> stringResource(R.string.category_task)
    MemoryCategory.IDEA -> stringResource(R.string.category_idea)
    MemoryCategory.PERSON -> stringResource(R.string.category_person)
    MemoryCategory.EVENT -> stringResource(R.string.category_event)
    MemoryCategory.HEALTH -> stringResource(R.string.category_health)
    MemoryCategory.FINANCIAL -> stringResource(R.string.category_financial)
    MemoryCategory.SHOPPING -> stringResource(R.string.category_shopping)
    MemoryCategory.LOCATION -> stringResource(R.string.category_location)
    MemoryCategory.LEARNING -> stringResource(R.string.category_learning)
    MemoryCategory.GENERAL -> stringResource(R.string.category_general)
}

@ReadOnlyComposable
private fun categoryLabelColor(category: MemoryCategory, colors: StitchColors): Color =
    when (category) {
        MemoryCategory.TASK -> colors.categoryTask
        MemoryCategory.IDEA -> colors.categoryIdea
        MemoryCategory.PERSON -> colors.categoryPerson
        MemoryCategory.EVENT -> colors.categoryEvent
        MemoryCategory.HEALTH -> colors.categoryHealth
        MemoryCategory.FINANCIAL -> colors.categoryFinancial
        MemoryCategory.SHOPPING -> colors.categoryShopping
        MemoryCategory.LOCATION -> colors.categoryLocation
        MemoryCategory.LEARNING -> colors.categoryLearning
        MemoryCategory.GENERAL -> colors.categoryGeneral
    }

private fun categoryIcon(category: MemoryCategory): ImageVector = when (category) {
    MemoryCategory.TASK -> Icons.Outlined.TaskAlt
    MemoryCategory.IDEA -> Icons.Outlined.Lightbulb
    MemoryCategory.PERSON -> Icons.Outlined.Person
    MemoryCategory.EVENT -> Icons.Outlined.Event
    MemoryCategory.HEALTH -> Icons.Outlined.Label
    MemoryCategory.FINANCIAL -> Icons.Outlined.AttachMoney
    MemoryCategory.SHOPPING -> Icons.Outlined.ShoppingCart
    MemoryCategory.LOCATION -> Icons.Outlined.LocationOn
    MemoryCategory.LEARNING -> Icons.Outlined.School
    MemoryCategory.GENERAL -> Icons.Outlined.Label
}

@Preview(showBackground = true)
@Composable
private fun CategoryBadgePreview() {
    MemoryAITheme {
        CategoryBadge(MemoryCategory.TASK)
    }
}
