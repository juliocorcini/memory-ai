package com.memoryai.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubble
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String) {
    data object Feed : Screen("feed")
    data object Search : Screen("search")
    data object Capture : Screen("capture")
    data object Calendar : Screen("calendar")
    data object Settings : Screen("settings")
    data object Profile : Screen("profile")
    data object MemoryDetail : Screen("memory/{memoryId}") {
        fun createRoute(memoryId: String) = "memory/$memoryId"
    }
    data object PeopleHub : Screen("people")
    data object PersonDetail : Screen("person/{personId}") {
        fun createRoute(personId: String) = "person/$personId"
    }
    data object Assistant : Screen("assistant")
    data object Digests : Screen("digests")
    data object Reports : Screen("reports")
    data object BulkImport : Screen("bulk_import")
    data object Meeting : Screen("meeting")
    data object AiStatus : Screen("ai_status")
    data object Pro : Screen("pro")
    data object AiSetup : Screen("ai_setup")
    data object Tasks : Screen("tasks")
    data object Reminders : Screen("reminders")
}

enum class BottomNavItem(
    val screen: Screen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(Screen.Feed, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    SEARCH(Screen.Search, "Explore", Icons.Filled.Search, Icons.Outlined.Search),
    CAPTURE(Screen.Capture, "Capture", Icons.Filled.Mic, Icons.Filled.Mic),
    CALENDAR(Screen.Calendar, "Calendar", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    AI_CHAT(Screen.Assistant, "Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubble);
}
