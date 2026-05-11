package com.memoryai

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Observer
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.work.WorkInfo
import com.memoryai.core.ai.ModelDownloader
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.worker.DownloadModelsWorker
import com.memoryai.core.worker.DownloadWorkManager
import com.memoryai.features.capture.ui.CaptureActivity
import com.memoryai.navigation.AppNavGraph
import com.memoryai.navigation.BottomNavBar
import com.memoryai.navigation.BottomNavItem
import com.memoryai.navigation.CaptureAction
import com.memoryai.navigation.Screen
import com.memoryai.ui.LocalHazeState
import com.memoryai.ui.components.StitchAppBar
import com.memoryai.ui.theme.MemoryAITheme
import com.memoryai.ui.theme.StitchTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var modelDownloader: ModelDownloader
    @Inject lateinit var downloadWorkManager: DownloadWorkManager
    @Inject lateinit var userPreferences: UserPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val needsSetup = !hasRequiredModels()

        setContent {
            MemoryAITheme {
                MainApp(
                    startOnSetup = needsSetup,
                    downloadWorkManager = downloadWorkManager,
                    userPreferences = userPreferences
                )
            }
        }
        handleIntent(intent)
    }

    private fun hasRequiredModels(): Boolean {
        val prefs = try {
            kotlinx.coroutines.runBlocking {
                userPreferences.settings.first()
            }
        } catch (_: Exception) { null }

        val mode = prefs?.aiProcessingMode ?: "balanced"
        if (mode == "cloud_first") return true
        if (mode == "balanced" && (prefs?.cloudFallbackEnabled != false)) return true

        val gemma = ModelDownloader.GEMMA_MODELS.find { it.recommended }
            ?: ModelDownloader.GEMMA_MODELS.firstOrNull()
        val whisper = ModelDownloader.WHISPER_MODELS.find { it.recommended }
            ?: ModelDownloader.WHISPER_MODELS.firstOrNull()
        val gemmaOk = gemma == null || modelDownloader.isModelDownloaded(gemma)
        val whisperOk = whisper == null || modelDownloader.isModelDownloaded(whisper)
        return gemmaOk && whisperOk
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            ACTION_TEXT_CAPTURE -> {
                intent.action = null
                _textCaptureSignal.value += 1
            }
            ACTION_VOICE_CAPTURE -> {
                intent.action = null
                startActivity(Intent(this, CaptureActivity::class.java))
            }
            ACTION_PHOTO_CAPTURE -> {
                intent.action = null
                _photoCaptureSignal.value += 1
            }
            ACTION_OPEN_ASSISTANT -> {
                intent.action = null
                _assistantSignal.value += 1
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri?.scheme == "memoryai" && uri.host == "memory") {
                    val memoryId = uri.pathSegments.firstOrNull()
                    if (memoryId != null) {
                        pendingDeepLink = memoryId
                        _deepLinkSignal.value += 1
                        intent.action = null
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_TEXT_CAPTURE = "com.memoryai.ACTION_TEXT_CAPTURE"
        const val ACTION_VOICE_CAPTURE = "com.memoryai.ACTION_VOICE_CAPTURE"
        const val ACTION_PHOTO_CAPTURE = "com.memoryai.ACTION_PHOTO_CAPTURE"
        const val ACTION_OPEN_ASSISTANT = "com.memoryai.ACTION_OPEN_ASSISTANT"

        private val _deepLinkSignal = MutableStateFlow(0)
        val deepLinkSignal: StateFlow<Int> = _deepLinkSignal.asStateFlow()

        private val _textCaptureSignal = MutableStateFlow(0)
        val textCaptureSignal: StateFlow<Int> = _textCaptureSignal.asStateFlow()

        private val _photoCaptureSignal = MutableStateFlow(0)
        val photoCaptureSignal: StateFlow<Int> = _photoCaptureSignal.asStateFlow()

        private val _assistantSignal = MutableStateFlow(0)
        val assistantSignal: StateFlow<Int> = _assistantSignal.asStateFlow()

        fun triggerTextCapture() { _textCaptureSignal.value += 1 }
        fun triggerPhotoCapture() { _photoCaptureSignal.value += 1 }
        fun consumeTextCapture() { _textCaptureSignal.value = 0 }
        fun consumePhotoCapture() { _photoCaptureSignal.value = 0 }

        var pendingDeepLink: String? = null
            private set

        fun consumeDeepLink(): String? {
            val link = pendingDeepLink
            pendingDeepLink = null
            return link
        }
    }
}

@Composable
fun MainApp(
    startOnSetup: Boolean = false,
    downloadWorkManager: DownloadWorkManager? = null,
    userPreferences: UserPreferences? = null
) {
    val context = LocalContext.current
    val startDest = if (startOnSetup) Screen.AiSetup.route else Screen.Feed.route
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val deepLinkTick by MainActivity.deepLinkSignal.collectAsStateWithLifecycle()
    LaunchedEffect(deepLinkTick) {
        val id = MainActivity.consumeDeepLink() ?: return@LaunchedEffect
        navController.navigate(Screen.MemoryDetail.createRoute(id)) {
            launchSingleTop = true
        }
    }

    val assistantTick by MainActivity.assistantSignal.collectAsStateWithLifecycle()
    LaunchedEffect(assistantTick) {
        if (assistantTick > 0) {
            navController.navigate(Screen.Assistant.route) {
                launchSingleTop = true
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                restoreState = true
            }
        }
    }

    val bottomBarRoutes = BottomNavItem.entries.map { it.screen.route }
    val isKeyboardVisible = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 0.dp
    val showBottomBar = currentRoute in bottomBarRoutes && !isKeyboardVisible
    // Assistant supplies its own Stitch header (avatar + title + search).
    val showAppBar = currentRoute in bottomBarRoutes && currentRoute != Screen.Assistant.route
    val userSettings by userPreferences?.settings?.collectAsStateWithLifecycle(initialValue = null)
        ?: remember { mutableStateOf(null) }
    var isCaptureBarExpanded by remember { mutableStateOf(false) }
    val hazeState = rememberHazeState()
    LaunchedEffect(showBottomBar) {
        if (!showBottomBar) isCaptureBarExpanded = false
    }

    var downloadInfos by remember { mutableStateOf<List<WorkInfo>>(emptyList()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(downloadWorkManager, lifecycleOwner) {
        val liveData = downloadWorkManager?.observeAllDownloads()
        val observer = Observer<List<WorkInfo>> { infos -> downloadInfos = infos }
        liveData?.observe(lifecycleOwner, observer)
        onDispose { liveData?.removeObserver(observer) }
    }

    val isAnyDownloading = downloadInfos.any {
        it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
    }

    val downloadProgress = if (isAnyDownloading) {
        val running = downloadInfos.filter { it.state == WorkInfo.State.RUNNING }
        if (running.isNotEmpty()) {
            running.map { it.progress.getInt(DownloadModelsWorker.KEY_PROGRESS_PERCENT, 0) }
                .average().toFloat() / 100f
        } else 0.1f
    } else 0f

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(StitchTheme.colors.surface)
                .statusBarsPadding(),
            containerColor = StitchTheme.colors.surface,
            topBar = {
                if (showAppBar) {
                    StitchAppBar(
                        userPhotoUri = userSettings?.userPhotoUri.orEmpty(),
                        onLeadingClick = {
                            navController.navigate(Screen.Profile.route) {
                                launchSingleTop = true
                            }
                        },
                        trailingIcon = Icons.Outlined.Settings,
                        onTrailingClick = {
                            navController.navigate(Screen.Settings.route) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
            },
            bottomBar = {}
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                AppNavGraph(
                    navController = navController,
                    modifier = Modifier
                        .padding(innerPadding)
                        .hazeSource(state = hazeState),
                    startDestination = startDest,
                    userPhotoUri = userSettings?.userPhotoUri.orEmpty()
                )

                if (showBottomBar) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (isAnyDownloading) {
                            val animatedProgress by animateFloatAsState(
                                targetValue = downloadProgress,
                                animationSpec = tween(500, easing = LinearEasing),
                                label = "dl-progress"
                            )
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 112.dp),
                                color = StitchTheme.colors.primary,
                                trackColor = StitchTheme.colors.surfaceContainerHigh
                            )
                        }
                        BottomNavBar(
                            currentRoute = currentRoute,
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding(),
                            onItemSelected = { screen ->
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onCaptureAction = { action ->
                                when (action) {
                                    CaptureAction.VOICE -> {
                                        context.startActivity(
                                            Intent(context, CaptureActivity::class.java)
                                        )
                                    }
                                    CaptureAction.TEXT -> {
                                        MainActivity.triggerTextCapture()
                                    }
                                    CaptureAction.PHOTO -> {
                                        MainActivity.triggerPhotoCapture()
                                    }
                                }
                            },
                            onExpandedChange = { isCaptureBarExpanded = it },
                            hazeState = hazeState
                        )
                    }
                }
            }
        }
    }
}
