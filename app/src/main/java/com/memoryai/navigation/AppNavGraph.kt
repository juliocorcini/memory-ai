package com.memoryai.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.memoryai.features.assistant.ui.AssistantScreen
import com.memoryai.features.bulkimport.ui.BulkImportScreen
import com.memoryai.features.calendar.ui.CalendarScreen
import com.memoryai.features.detail.ui.MemoryDetailScreen
import com.memoryai.features.digest.ui.DigestScreen
import com.memoryai.features.feed.ui.FeedScreen
import com.memoryai.features.meeting.ui.MeetingScreen
import com.memoryai.features.people.ui.PeopleHubScreen
import com.memoryai.features.people.ui.PersonDetailScreen
import com.memoryai.features.profile.ui.ProfileScreen
import com.memoryai.features.reports.ui.ReportsScreen
import com.memoryai.features.search.ui.SearchScreen
import com.memoryai.features.aistatus.ui.AiStatusScreen
import com.memoryai.features.onboarding.ui.AiSetupScreen
import com.memoryai.features.pro.ui.ProScreen
import com.memoryai.features.reminders.ui.RemindersScreen
import com.memoryai.features.settings.ui.SettingsScreen
import com.memoryai.features.tasks.ui.TasksScreen

@Composable
fun AppNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    startDestination: String = Screen.Feed.route,
    userPhotoUri: String = "",
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = {
            fadeIn(animationSpec = tween(200)) +
                slideInHorizontally(
                    initialOffsetX = { it / 4 },
                    animationSpec = tween(200)
                )
        },
        exitTransition = {
            fadeOut(animationSpec = tween(150))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(200)) +
                slideInHorizontally(
                    initialOffsetX = { -it / 4 },
                    animationSpec = tween(200)
                )
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(150)) +
                slideOutHorizontally(
                    targetOffsetX = { it / 4 },
                    animationSpec = tween(200)
                )
        }
    ) {
        composable(Screen.Feed.route) {
            FeedScreen(
                viewModel = hiltViewModel(),
                navController = navController
            )
        }
        composable(Screen.Search.route) {
            SearchScreen(
                viewModel = hiltViewModel(),
                navController = navController
            )
        }
        composable(Screen.Calendar.route) {
            CalendarScreen(
                viewModel = hiltViewModel(),
                navController = navController
            )
        }
        composable(Screen.Settings.route) {
            SettingsScreen(
                viewModel = hiltViewModel(),
                onNavigatePeople = { navController.navigate(Screen.PeopleHub.route) },
                onNavigateAssistant = { navController.navigate(Screen.Assistant.route) },
                onNavigateDigests = { navController.navigate(Screen.Digests.route) },
                onNavigateReports = { navController.navigate(Screen.Reports.route) },
                onNavigateImport = { navController.navigate(Screen.BulkImport.route) },
                onNavigateMeeting = { navController.navigate(Screen.Meeting.route) },
                onNavigateAiStatus = { navController.navigate(Screen.AiStatus.route) },
                onNavigateProfile = { navController.navigate(Screen.Profile.route) },
                onNavigatePro = { navController.navigate(Screen.Pro.route) },
                onNavigateTasks = { navController.navigate(Screen.Tasks.route) },
                onNavigateReminders = { navController.navigate(Screen.Reminders.route) },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Profile.route) {
            ProfileScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = Screen.MemoryDetail.route,
            arguments = listOf(navArgument("memoryId") { type = NavType.StringType })
        ) {
            MemoryDetailScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() },
                onNavigateToMemory = { memoryId ->
                    navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                }
            )
        }
        composable(Screen.PeopleHub.route) {
            PeopleHubScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() },
                onPersonClick = { personId ->
                    navController.navigate(Screen.PersonDetail.createRoute(personId))
                }
            )
        }
        composable(
            route = Screen.PersonDetail.route,
            arguments = listOf(navArgument("personId") { type = NavType.StringType })
        ) {
            PersonDetailScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() },
                onMemoryClick = { memoryId ->
                    navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                }
            )
        }
        composable(Screen.Assistant.route) {
            AssistantScreen(
                viewModel = hiltViewModel(),
                userPhotoUri = userPhotoUri,
                showSystemBack = navController.previousBackStackEntry != null,
                onBack = { navController.popBackStack() },
                onSearch = {
                    navController.navigate(Screen.Search.route) {
                        launchSingleTop = true
                    }
                },
                onProfile = {
                    navController.navigate(Screen.Profile.route) {
                        launchSingleTop = true
                    }
                },
                onOpenMemory = { memoryId ->
                    navController.navigate(Screen.MemoryDetail.createRoute(memoryId)) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Screen.Digests.route) {
            DigestScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() },
                onMemoryClick = { memoryId ->
                    navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                }
            )
        }
        composable(Screen.Reports.route) {
            ReportsScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.BulkImport.route) {
            BulkImportScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Meeting.route) {
            MeetingScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.AiStatus.route) {
            AiStatusScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Pro.route) {
            ProScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Tasks.route) {
            TasksScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Reminders.route) {
            RemindersScreen(
                viewModel = hiltViewModel(),
                onBack = { navController.popBackStack() },
                onOpenMemory = { memoryId ->
                    navController.navigate(Screen.MemoryDetail.createRoute(memoryId))
                }
            )
        }
        composable(Screen.AiSetup.route) {
            AiSetupScreen(
                viewModel = hiltViewModel(),
                onContinue = {
                    navController.navigate(Screen.Feed.route) {
                        popUpTo(Screen.AiSetup.route) { inclusive = true }
                    }
                },
                onSkip = {
                    navController.navigate(Screen.Feed.route) {
                        popUpTo(Screen.AiSetup.route) { inclusive = true }
                    }
                }
            )
        }
    }
}
