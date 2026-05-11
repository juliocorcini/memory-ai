package com.memoryai.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memoryai.ui.theme.StitchTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.HazeMaterials

enum class CaptureAction { VOICE, TEXT, PHOTO }

@Composable
fun BottomNavBar(
    currentRoute: String?,
    onItemSelected: (Screen) -> Unit,
    onCaptureAction: (CaptureAction) -> Unit = {},
    onExpandedChange: (Boolean) -> Unit = {},
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors
    var expanded by remember { mutableStateOf(false) }

    BackHandler(enabled = expanded) {
        expanded = false
        onExpandedChange(false)
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeEffect(state = hazeState, style = HazeMaterials.regular())
                    .background(colors.scrimDark.copy(alpha = 0.34f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        expanded = false
                        onExpandedChange(false)
                    }
            )
        }

        Box(
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            if (expanded) {
                ExpandedCaptureBar(
                    hazeState = hazeState,
                    onAction = { action ->
                        expanded = false
                        onExpandedChange(false)
                        onCaptureAction(action)
                    }
                )
            } else {
                DefaultNavBar(
                    currentRoute = currentRoute,
                    onItemSelected = onItemSelected,
                    onCenterClick = {
                        expanded = true
                        onExpandedChange(true)
                    },
                    hazeState = hazeState
                )
            }
        }
    }
}

@Composable
private fun DefaultNavBar(
    currentRoute: String?,
    onItemSelected: (Screen) -> Unit,
    onCenterClick: () -> Unit,
    hazeState: HazeState
) {
    val colors = StitchTheme.colors
    val barHeight = 90.dp

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .shadow(
                    elevation = 12.dp,
                    shape = StitchTheme.shapes.bottomNav,
                    ambientColor = Color.Black.copy(alpha = 0.04f),
                    spotColor = Color.Black.copy(alpha = 0.04f)
                )
                .clip(StitchTheme.shapes.bottomNav)
                .hazeEffect(state = hazeState, style = HazeMaterials.thin())
                .background(colors.cardWhite60)
                .border(
                    width = 1.dp,
                    color = colors.borderWhite20,
                    shape = StitchTheme.shapes.bottomNav
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem.entries.forEach { item ->
                if (item == BottomNavItem.CAPTURE) {
                    Box(modifier = Modifier.size(72.dp))
                } else {
                    NavItem(
                        item = item,
                        isSelected = currentRoute == item.screen.route,
                        onClick = { onItemSelected(item.screen) }
                    )
                }
            }
        }

        CenterFab(
            onClick = onCenterClick,
            modifier = Modifier.offset(y = (-48).dp)
        )
    }
}

@Composable
private fun ExpandedCaptureBar(
    hazeState: HazeState,
    onAction: (CaptureAction) -> Unit
) {
    val colors = StitchTheme.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .shadow(
                    elevation = 20.dp,
                    shape = StitchTheme.shapes.expandedNav,
                    ambientColor = Color.Black.copy(alpha = 0.2f),
                    spotColor = Color.Black.copy(alpha = 0.2f)
                )
                .clip(StitchTheme.shapes.expandedNav)
                .hazeEffect(state = hazeState, style = HazeMaterials.thin())
                .background(colors.cardWhite70)
                .border(
                    width = 1.dp,
                    color = colors.borderWhite20,
                    shape = StitchTheme.shapes.expandedNav
                )
                .padding(horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CaptureOptionButton(
                icon = Icons.Filled.CameraAlt,
                label = "Photo",
                onClick = { onAction(CaptureAction.PHOTO) }
            )

            Box(modifier = Modifier.size(80.dp))

            CaptureOptionButton(
                icon = Icons.Filled.Keyboard,
                label = "Text",
                onClick = { onAction(CaptureAction.TEXT) }
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(y = (-32).dp)
                .size(80.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF24389C).copy(alpha = 0.4f),
                    spotColor = Color(0xFF24389C).copy(alpha = 0.4f)
                )
                .clip(CircleShape)
                .background(colors.primary)
                .clickable { onAction(CaptureAction.VOICE) }
        ) {
            Icon(
                imageVector = Icons.Filled.Mic,
                contentDescription = "Voice capture",
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
        }
    }
}

@Composable
private fun CaptureOptionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = StitchTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
private fun NavItem(
    item: BottomNavItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = StitchTheme.colors
    val icon = if (isSelected) item.selectedIcon else item.unselectedIcon
    val tint = if (isSelected) colors.navActive else colors.navInactive
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.10f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "navScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .scale(scale)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier.size(if (isSelected) 26.dp else 24.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.label,
            color = tint,
            fontSize = 10.sp,
            style = StitchTheme.typography.metadata.copy(fontSize = 10.sp)
        )
    }
}

@Composable
private fun CenterFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = StitchTheme.colors

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(72.dp)
            .shadow(
                elevation = 16.dp,
                shape = CircleShape,
                ambientColor = colors.primaryContainer.copy(alpha = 0.3f),
                spotColor = colors.primaryContainer.copy(alpha = 0.3f)
            )
            .clip(CircleShape)
            .background(colors.primaryContainer)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = "Add",
            tint = Color.White,
            modifier = Modifier.size(32.dp)
        )
    }
}
