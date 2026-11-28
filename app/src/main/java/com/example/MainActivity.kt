package com.example

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.ai.configureAppCheck
import com.example.core.auth.BetaAccessRepository
import com.example.core.auth.BetaAccessStatus
import com.example.core.auth.BetaAccessStatusScreen
import com.example.core.auth.BetaAccessViewModel
import com.example.core.auth.BetaAuthScreen
import com.example.core.auth.attemptAutoSignIn
import com.example.core.auth.authStateFlow
import com.example.core.auth.signOutBetaSession
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LiquidLightBackground
import com.example.core.designsystem.LocalMcTheme
import com.example.core.designsystem.MainCharacterTheme
import com.example.core.designsystem.McIcons
import com.example.core.designsystem.MonoTabularFontFamily
import com.example.core.system.DeXModeDetector
import com.example.data.local.ReminderEntity
import com.example.feature.ai.AiAssistantScreen
import com.example.feature.archive.ArchiveProgressScreen
import com.example.feature.challenges.ChallengesScreen
import com.example.feature.finance.FinanceScreen
import com.example.feature.focus.FocusScreen
import com.example.feature.focus.StopReason
import com.example.feature.home.HomeScreen
import com.example.feature.ideas.IdeaVaultScreen
import com.example.feature.knowledge.KnowledgeBaseScreen
import com.example.feature.library.LibraryWishlistScreen
import com.example.feature.music.MiniPlayerBar
import com.example.feature.music.MusicScreen
import com.example.feature.profile.ProfileSettingsScreen
import com.example.feature.projects.ProjectsScreen
import com.example.feature.reminders.RemindersScreen
import com.example.feature.whatif.WhatIfScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.time.LocalDate

private data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(application as MainCharacterApp)
    }

    private var pendingDeepRoute by mutableStateOf<String?>(null)
    private var dexOverrideFromConfig by mutableStateOf(false)
    private var dexKeyHandler: ((KeyEvent) -> Boolean)? = null

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)
        dexOverrideFromConfig = DeXModeDetector.isSamsungDeXActive(this)

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val isWideScreen = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
            val context = LocalContext.current
            val configuration = LocalConfiguration.current
            val isAutoDeXDetected = remember(configuration, dexOverrideFromConfig) {
                dexOverrideFromConfig || DeXModeDetector.isDeXConfiguration(configuration, context)
            }

            val atmosphere by viewModel.atmosphere.collectAsStateWithLifecycle()
            val isDeXMode = isAutoDeXDetected || atmosphere.forceDeXMode
            val focusSettings by viewModel.focusSettings.collectAsStateWithLifecycle()
            val focusState by viewModel.focusManager.state.collectAsStateWithLifecycle()
            val playerState by viewModel.musicController.state.collectAsStateWithLifecycle()

            var isMusicRoute by remember { mutableStateOf(false) }
            var isGraphOpen by remember { mutableStateOf(false) }

            val effectiveAtmosphere = if (focusState.isActive) {
                atmosphere.copy(amoledBlackEnabled = atmosphere.focusAmoledBlack)
            } else {
                atmosphere
            }

            MainCharacterTheme(atmosphere = effectiveAtmosphere) {
                LiquidLightBackground(
                    atmosphere = atmosphere,
                    isFocusMode = focusState.isActive,
                    focusGradientBrightness = focusSettings.gradientBrightness,
                    focusFlashBoostPercent = focusSettings.focusFlashBoostPercent,
                    isMusicMode = isMusicRoute && !focusState.isActive,
                    isGraphScreen = isGraphOpen,
                    isPlayingMusic = playerState.isPlaying,
                    musicVolume = playerState.volume
                ) {
                    BetaAccessGate(
                        viewModel = viewModel,
                        isWideScreen = isWideScreen,
                        isDeXMode = isDeXMode,
                        isAutoDeXDetected = isAutoDeXDetected,
                        isFocusActive = focusState.isActive,
                        pendingDeepRoute = pendingDeepRoute,
                        onConsumeDeepRoute = { pendingDeepRoute = null },
                        onRouteChanged = { isMusicRoute = (it == "music") },
                        onGraphVisibilityChanged = { isGraphOpen = it },
                        onRegisterKeyHandler = { handler -> dexKeyHandler = handler },
                        playerState = playerState
                    )
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (dexKeyHandler?.invoke(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        dexOverrideFromConfig = DeXModeDetector.isSamsungDeXActive(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            dexOverrideFromConfig = DeXModeDetector.isSamsungDeXActive(this)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dexOverrideFromConfig = DeXModeDetector.isDeXConfiguration(newConfig, this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        viewModel.focusManager.onHostLeavingForeground()
    }

    override fun onStop() {
        super.onStop()
        viewModel.focusManager.onHostLeavingForeground()
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_ROUTE) ?: return
        pendingDeepRoute = route
    }

    companion object {
        const val EXTRA_ROUTE = "extra_route"
    }
}

@Composable
private fun BetaAccessGate(
    viewModel: MainViewModel,
    isWideScreen: Boolean,
    isDeXMode: Boolean,
    isAutoDeXDetected: Boolean,
    isFocusActive: Boolean,
    pendingDeepRoute: String?,
    onConsumeDeepRoute: () -> Unit,
    onRouteChanged: (String) -> Unit,
    onGraphVisibilityChanged: (Boolean) -> Unit,
    onRegisterKeyHandler: (((KeyEvent) -> Boolean)?) -> Unit,
    playerState: com.example.data.music.MusicPlayerState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authStateFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authStateFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    var autoSignInSettled by remember { mutableStateOf(Firebase.auth.currentUser != null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { autoSignInSettled = true },
                onUnauthenticated = { autoSignInSettled = true },
                scope = scope
            )
        } else {
            autoSignInSettled = true
        }
    }

    val user = currentUser
    if (user == null) {
        LaunchedEffect(isFocusActive) {
            onRegisterKeyHandler(null)
            if (isFocusActive) {
                viewModel.focusManager.stopFocus(StopReason.USER_STOP)
            }
        }
        if (!autoSignInSettled) {
            BetaAccessStatusScreen(
                status = BetaAccessStatus.Checking(uid = "", email = null),
                onRetryCheck = {},
                onSignOut = { autoSignInSettled = true }
            )
        } else {
            BetaAuthScreen(
                onAuthSuccess = { autoSignInSettled = true }
            )
        }
        return
    }

    key(user.uid) {
        val betaViewModel: BetaAccessViewModel = viewModel(
            key = "beta_access_${user.uid}",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                    BetaAccessViewModel(
                        repository = BetaAccessRepository(app),
                        currentUserId = user.uid,
                        userEmail = user.email
                    )
                }
            }
        )

        val lifecycleOwner = LocalLifecycleOwner.current
        val latestBetaViewModel by rememberUpdatedState(betaViewModel)
        DisposableEffect(lifecycleOwner, user.uid) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_START) {
                    latestBetaViewModel.recheckNow(showLoading = false)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        val betaStatus by betaViewModel.status.collectAsStateWithLifecycle()

        LaunchedEffect(betaStatus, isFocusActive) {
            if (betaStatus !is BetaAccessStatus.Granted) {
                onRegisterKeyHandler(null)
                if (isFocusActive) {
                    viewModel.focusManager.stopFocus(StopReason.USER_STOP)
                }
            }
        }

        if (betaStatus is BetaAccessStatus.Granted) {
            MainCommandCenterHost(
                viewModel = viewModel,
                isWideScreen = isWideScreen,
                isDeXMode = isDeXMode,
                isAutoDeXDetected = isAutoDeXDetected,
                isFocusActive = isFocusActive,
                pendingDeepRoute = pendingDeepRoute,
                onConsumeDeepRoute = onConsumeDeepRoute,
                onRouteChanged = onRouteChanged,
                onGraphVisibilityChanged = onGraphVisibilityChanged,
                onRegisterKeyHandler = onRegisterKeyHandler,
                playerState = playerState
            )
        } else {
            BetaAccessStatusScreen(
                status = betaStatus,
                onRetryCheck = { betaViewModel.recheckNow(showLoading = true) },
                onSignOut = {
                    autoSignInSettled = true
                    signOutBetaSession(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainCommandCenterHost(
    viewModel: MainViewModel,
    isWideScreen: Boolean,
    isDeXMode: Boolean,
    isAutoDeXDetected: Boolean,
    isFocusActive: Boolean,
    pendingDeepRoute: String?,
    onConsumeDeepRoute: () -> Unit,
    onRouteChanged: (String) -> Unit,
    onGraphVisibilityChanged: (Boolean) -> Unit,
    onRegisterKeyHandler: (((KeyEvent) -> Boolean)?) -> Unit,
    playerState: com.example.data.music.MusicPlayerState
) {
    val tokens = LocalMcTheme.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "home"
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(currentRoute) {
        onRouteChanged(currentRoute)
        if (currentRoute != "knowledge") {
            onGraphVisibilityChanged(false)
        }
    }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val atmosphere by viewModel.atmosphere.collectAsStateWithLifecycle()
    val focusSettings by viewModel.focusSettings.collectAsStateWithLifecycle()
    val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
    val focusStats by viewModel.focusStats.collectAsStateWithLifecycle()
    val focusState by viewModel.focusManager.state.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val milestones by viewModel.milestones.collectAsStateWithLifecycle()
    val actions by viewModel.actions.collectAsStateWithLifecycle()
    val projectNotes by viewModel.projectNotes.collectAsStateWithLifecycle()
    val projectExpenses by viewModel.projectExpenses.collectAsStateWithLifecycle()
    val ideas by viewModel.ideas.collectAsStateWithLifecycle()
    val ideaCategories by viewModel.ideaCategories.collectAsStateWithLifecycle()
    val weightEntries by viewModel.weightEntries.collectAsStateWithLifecycle()
    val knowledgeGraph by viewModel.knowledgeGraph.collectAsStateWithLifecycle()
    val books by viewModel.books.collectAsStateWithLifecycle()
    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    val challenges by viewModel.challenges.collectAsStateWithLifecycle()
    val challengeDays by viewModel.challengeDays.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val customExpenseCats by viewModel.customExpenseCategories.collectAsStateWithLifecycle()
    val whatIfScenarios by viewModel.whatIfScenarios.collectAsStateWithLifecycle()
    val whatIfBranches by viewModel.whatIfBranches.collectAsStateWithLifecycle()
    val archiveTimeline by viewModel.archiveTimeline.collectAsStateWithLifecycle()
    val musicLibrary by viewModel.musicLibraryState.collectAsStateWithLifecycle()
    val hideHomeBalance by viewModel.hideHomeBalance.collectAsStateWithLifecycle()
    val aiProvider by viewModel.aiProvider.collectAsStateWithLifecycle()
    val openAiApiKey by viewModel.openAiApiKey.collectAsStateWithLifecycle()
    val openAiModel by viewModel.openAiModel.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiGenerationState by viewModel.aiGenerationState.collectAsStateWithLifecycle()
    val appUpdateUrl by viewModel.appUpdateUrl.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var showMoreSheet by remember { mutableStateOf(false) }
    var showFocusConfirmDialog by remember { mutableStateOf(false) }
    var showDeXHotkeysDialog by remember { mutableStateOf(false) }
    var notifiedDeXActive by remember { mutableStateOf(false) }
    var miniPlayerDismissed by remember { mutableStateOf(false) }
    var wasPlaying by remember { mutableStateOf(false) }

    val hostContext = LocalContext.current

    LaunchedEffect(isDeXMode) {
        if (isDeXMode && !notifiedDeXActive) {
            notifiedDeXActive = true
            snackbarHostState.showSnackbar("For DeX Special активен · Горячие клавиши (F1)")
        } else if (!isDeXMode) {
            notifiedDeXActive = false
        }
    }

    LaunchedEffect(playerState.isPlaying) {
        if (playerState.isPlaying && !wasPlaying) {
            miniPlayerDismissed = false
        }
        wasPlaying = playerState.isPlaying
    }

    LaunchedEffect(Unit) {
        viewModel.focusManager.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(pendingDeepRoute) {
        when (pendingDeepRoute) {
            null -> Unit
            "enter_focus" -> {
                showFocusConfirmDialog = true
                onConsumeDeepRoute()
            }
            else -> {
                navController.navigate(pendingDeepRoute) {
                    launchSingleTop = true
                }
                onConsumeDeepRoute()
            }
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        when {
            route == "enter_focus" -> showFocusConfirmDialog = true
            route == "what_if" && !atmosphere.whatIfEnabled -> Unit
            else -> {
                navController.navigate(route) {
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    LaunchedEffect(atmosphere.whatIfEnabled, currentRoute) {
        if (!atmosphere.whatIfEnabled && currentRoute == "what_if") {
            if (!navController.popBackStack()) {
                navController.navigate("home") { launchSingleTop = true }
            }
        }
    }

    // Intercept hardware keyboard shortcuts at Activity dispatchKeyEvent level (works without Compose node focus & across RU/EN layouts)
    val latestKeyDispatcher by rememberUpdatedState<(KeyEvent) -> Boolean> { ev ->
        if (ev.action != KeyEvent.ACTION_DOWN || ev.repeatCount != 0) return@rememberUpdatedState false
        val imm = hostContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val isTypingInField = imm?.isAcceptingText == true
        val ctrl = ev.isCtrlPressed
        val code = ev.keyCode

        when {
            code == KeyEvent.KEYCODE_F1 || (code == KeyEvent.KEYCODE_SLASH && ctrl) -> {
                showDeXHotkeysDialog = !showDeXHotkeysDialog
                true
            }
            code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || (code == KeyEvent.KEYCODE_SPACE && ctrl) -> {
                viewModel.musicController.togglePlayPause()
                true
            }
            code == KeyEvent.KEYCODE_SPACE && !isTypingInField && !ev.isAltPressed && !ev.isMetaPressed -> {
                viewModel.musicController.togglePlayPause()
                true
            }
            code == KeyEvent.KEYCODE_MEDIA_NEXT || (code == KeyEvent.KEYCODE_DPAD_RIGHT && ctrl) -> {
                viewModel.musicController.next()
                true
            }
            code == KeyEvent.KEYCODE_MEDIA_PREVIOUS || (code == KeyEvent.KEYCODE_DPAD_LEFT && ctrl) -> {
                viewModel.musicController.previous()
                true
            }
            code == KeyEvent.KEYCODE_DPAD_UP && ctrl -> {
                viewModel.musicController.setVolume((playerState.volume + 0.1f).coerceIn(0f, 1f))
                true
            }
            code == KeyEvent.KEYCODE_DPAD_DOWN && ctrl -> {
                viewModel.musicController.setVolume((playerState.volume - 0.1f).coerceIn(0f, 1f))
                true
            }
            (code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) && ctrl -> {
                if (isFocusActive) viewModel.focusManager.stopFocus(StopReason.USER_STOP)
                else viewModel.enterFocusMode()
                true
            }
            code == KeyEvent.KEYCODE_ESCAPE -> {
                when {
                    showDeXHotkeysDialog -> {
                        showDeXHotkeysDialog = false
                        true
                    }
                    showFocusConfirmDialog -> {
                        showFocusConfirmDialog = false
                        true
                    }
                    showMoreSheet -> {
                        showMoreSheet = false
                        true
                    }
                    isFocusActive -> {
                        viewModel.focusManager.stopFocus(StopReason.USER_STOP)
                        true
                    }
                    currentRoute == "music" -> {
                        if (!navController.popBackStack()) navigateTo("home")
                        true
                    }
                    else -> false
                }
            }
            isFocusActive -> false
            (code == KeyEvent.KEYCODE_1 || code == KeyEvent.KEYCODE_NUMPAD_1) && ctrl -> { navigateTo("home"); true }
            (code == KeyEvent.KEYCODE_2 || code == KeyEvent.KEYCODE_NUMPAD_2) && ctrl -> { navigateTo("enter_focus"); true }
            (code == KeyEvent.KEYCODE_3 || code == KeyEvent.KEYCODE_NUMPAD_3) && ctrl -> { navigateTo("projects"); true }
            (code == KeyEvent.KEYCODE_4 || code == KeyEvent.KEYCODE_NUMPAD_4) && ctrl -> { navigateTo("challenges"); true }
            (code == KeyEvent.KEYCODE_5 || code == KeyEvent.KEYCODE_NUMPAD_5 || code == KeyEvent.KEYCODE_M) && ctrl -> {
                if (currentRoute == "music") {
                    if (!navController.popBackStack()) navigateTo("home")
                } else {
                    navigateTo("music")
                }
                true
            }
            (code == KeyEvent.KEYCODE_6 || code == KeyEvent.KEYCODE_NUMPAD_6) && ctrl -> { navigateTo("ideas"); true }
            (code == KeyEvent.KEYCODE_7 || code == KeyEvent.KEYCODE_NUMPAD_7 || code == KeyEvent.KEYCODE_K || code == KeyEvent.KEYCODE_F) && ctrl -> {
                navigateTo("knowledge")
                true
            }
            (code == KeyEvent.KEYCODE_8 || code == KeyEvent.KEYCODE_NUMPAD_8) && ctrl -> { navigateTo("profile"); true }
            (code == KeyEvent.KEYCODE_9 || code == KeyEvent.KEYCODE_NUMPAD_9) && ctrl && atmosphere.whatIfEnabled -> {
                navigateTo("what_if")
                true
            }
            (code == KeyEvent.KEYCODE_0 || code == KeyEvent.KEYCODE_NUMPAD_0) && ctrl -> {
                navigateTo("assistant")
                true
            }
            else -> false
        }
    }

    DisposableEffect(Unit) {
        val wrapper: (KeyEvent) -> Boolean = { ev -> latestKeyDispatcher(ev) }
        onRegisterKeyHandler(wrapper)
        onDispose { onRegisterKeyHandler(null) }
    }

    Crossfade(
        targetState = isFocusActive,
        animationSpec = tween(durationMillis = 750),
        label = "focus_screen_transition"
    ) { focusActive ->
        if (focusActive) {
            FocusScreen(
                focusState = focusState,
                playerState = playerState,
                musicLibrary = musicLibrary,
                musicController = viewModel.musicController,
                onStopFocus = { reason -> viewModel.focusManager.stopFocus(reason) },
                onPlayPlaylist = { plId, uri -> viewModel.playPlaylist(plId, uri) },
                onPlayAll = { idx -> viewModel.playAllTracks(idx) }
            )
        } else {

    // Bottom bar keeps ONLY: Дом, Фокус, Проекты, Вызовы, Все разделы (Профиль moved into Все разделы)
    val phoneTabs = remember {
        listOf(
            NavDestination("home", "Дом", McIcons.Home),
            NavDestination("enter_focus", "Фокус", McIcons.Focus),
            NavDestination("projects", "Проекты", McIcons.Projects),
            NavDestination("challenges", "Вызовы", McIcons.Challenges)
        )
    }

    val allSections = remember(atmosphere.whatIfEnabled) {
        buildList {
            add(NavDestination("home", "Дом", McIcons.Home))
            add(NavDestination("assistant", "ИИ-помощник", McIcons.Assistant))
            add(NavDestination("reminders", "Напоминания", McIcons.Reminders))
            add(NavDestination("finance", "Финансы", McIcons.Finance))
            add(NavDestination("projects", "Проекты", McIcons.Projects))
            add(NavDestination("ideas", "My Timeline", McIcons.Idea))
            add(NavDestination("knowledge", "База знаний", McIcons.Knowledge))
            add(NavDestination("library", "Library & Wishlist", McIcons.Library))
            add(NavDestination("challenges", "Вызовы", McIcons.Challenges))
            if (atmosphere.whatIfEnabled) {
                add(NavDestination("what_if", "What If", McIcons.WhatIf))
            }
            add(NavDestination("music", "Музыка", McIcons.Music))
            add(NavDestination("progress", "Progress", McIcons.Progress))
            add(NavDestination("archive", "Archive", McIcons.Archive))
            add(NavDestination("profile", "Профиль", McIcons.Profile))
        }
    }

    val showMiniPlayer = !miniPlayerDismissed && (playerState.isPlaying || playerState.queueCount > 0)

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AnimatedVisibility(
                visible = !isWideScreen && currentRoute != "music",
                enter = fadeIn(tween(200)) + expandVertically(tween(240)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(220))
            ) {
                Surface(
                    color = tokens.glassSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    NavigationBar(
                        containerColor = Color.Transparent,
                        windowInsets = WindowInsets(0)
                    ) {
                            phoneTabs.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.label,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = tokens.accent,
                                        selectedTextColor = tokens.accent,
                                        indicatorColor = tokens.accent.copy(alpha = 0.16f),
                                        unselectedIconColor = tokens.textSecondary,
                                        unselectedTextColor = tokens.textSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                            NavigationBarItem(
                                selected = showMoreSheet,
                                onClick = { showMoreSheet = true },
                                icon = {
                                    Icon(
                                        imageVector = McIcons.More,
                                        contentDescription = "Все разделы",
                                        modifier = Modifier.size(21.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Все разделы",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tokens.accent,
                                    selectedTextColor = tokens.accent,
                                    indicatorColor = tokens.accent.copy(alpha = 0.16f),
                                    unselectedIconColor = tokens.textSecondary,
                                    unselectedTextColor = tokens.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_more")
                            )
                        }
                    }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isWideScreen && currentRoute != "music") {
                Surface(
                    color = tokens.glassSurfaceElevated,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    modifier = Modifier.fillMaxHeight()
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        item {
                            NavigationRail(
                                containerColor = Color.Transparent,
                                windowInsets = WindowInsets(0)
                            ) {
                                NavigationRailItem(
                                    selected = false,
                                    onClick = { showFocusConfirmDialog = true },
                                    icon = { Icon(McIcons.Focus, contentDescription = "Войти в фокус") },
                                    label = { Text("Фокус") },
                                    colors = NavigationRailItemDefaults.colors(
                                        unselectedIconColor = tokens.accent,
                                        unselectedTextColor = tokens.accent
                                    )
                                )
                                allSections.forEach { sec ->
                                    NavigationRailItem(
                                        selected = currentRoute == sec.route,
                                        onClick = { navigateTo(sec.route) },
                                        icon = { Icon(sec.icon, contentDescription = sec.label) },
                                        label = { Text(sec.label, maxLines = 1) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = tokens.accent,
                                            selectedTextColor = tokens.accent,
                                            indicatorColor = tokens.accent.copy(alpha = 0.16f),
                                            unselectedIconColor = tokens.textSecondary,
                                            unselectedTextColor = tokens.textSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1080.dp)
                ) {
                    AnimatedVisibility(
                        visible = showMiniPlayer && currentRoute != "music",
                        enter = fadeIn(tween(200)) + expandVertically(tween(220)),
                        exit = fadeOut(tween(160)) + shrinkVertically(tween(200))
                    ) {
                        MiniPlayerBar(
                            playerState = playerState,
                            onTogglePlayPause = { viewModel.musicController.togglePlayPause() },
                            onNext = { viewModel.musicController.next() },
                            onOpenMusic = { navigateTo("music") },
                            onDismiss = { miniPlayerDismissed = true },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    if (isDeXMode && currentRoute != "music") {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = tokens.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.50f)),
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showDeXHotkeysDialog = true }
                                .testTag("dex_special_topbar_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DesktopWindows,
                                    contentDescription = "For DeX Special",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "For DeX Special",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = tokens.accent
                                )
                                Text(
                                    text = "· Клавиши (F1)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.textSecondary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Keyboard,
                                    contentDescription = null,
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        modifier = Modifier.weight(1f)
                    ) {
                        composable("home") {
                            HomeScreen(
                                profile = profile,
                                focusSettings = focusSettings,
                                focusStats = focusStats,
                                projects = projects,
                                reminders = reminders,
                                transactions = transactions,
                                hideBalance = hideHomeBalance,
                                isWideScreen = isWideScreen,
                                onEnterFocus = { showFocusConfirmDialog = true },
                                onNavigate = navigateTo,
                                onUpsertReminder = { viewModel.upsertReminder(it) },
                                onToggleReminderDone = { viewModel.toggleReminderDone(it) },
                                onToggleHideBalance = { viewModel.toggleHideHomeBalance() },
                                onShowMessage = { viewModel.showBanner(it) },
                                daysRemainingText = { viewModel.daysRemainingText(it) }
                            )
                        }
                        composable("projects") {
                            ProjectsScreen(
                                projects = projects,
                                milestones = milestones,
                                actions = actions,
                                notes = projectNotes,
                                expenses = projectExpenses,
                                daysRemainingText = { viewModel.daysRemainingText(it) },
                                onUpsertProject = { viewModel.upsertProject(it) },
                                onDeleteProject = { viewModel.deleteProject(it) },
                                onUpsertMilestone = { viewModel.upsertMilestone(it) },
                                onDeleteMilestone = { viewModel.deleteMilestone(it) },
                                onUpsertAction = { viewModel.upsertAction(it) },
                                onDeleteAction = { viewModel.deleteAction(it) },
                                onUpsertNote = { viewModel.upsertProjectNote(it) },
                                onDeleteNote = { viewModel.deleteProjectNote(it) },
                                onUpsertExpense = { viewModel.upsertProjectExpense(it) },
                                onDeleteExpense = { viewModel.deleteProjectExpense(it) }
                            )
                        }
                        composable("ideas") {
                            IdeaVaultScreen(
                                ideas = ideas,
                                customCategories = ideaCategories,
                                telegramChannel = profile.telegramChannel,
                                onUpsertIdea = { viewModel.upsertIdea(it) },
                                onDeleteIdea = { viewModel.deleteIdea(it) },
                                onUpsertCategory = { viewModel.upsertIdeaCategory(it) },
                                onRenameCategory = { cat, newName -> viewModel.renameIdeaCategory(cat, newName) },
                                onDeleteCategory = { viewModel.deleteIdeaCategory(it) },
                                onUpdateTelegramChannel = { ch -> viewModel.updateProfile(profile.copy(telegramChannel = ch)) }
                            )
                        }
                        composable("knowledge") {
                            KnowledgeBaseScreen(
                                graph = knowledgeGraph,
                                onUpsertNote = { viewModel.upsertKnowledgeNote(it) },
                                onDeleteNote = { viewModel.deleteKnowledgeNote(it) },
                                graphTouchFlashesEnabled = atmosphere.graphTouchFlashesEnabled,
                                onToggleGraphTouchFlashes = { enabled ->
                                    viewModel.updateAtmosphere(atmosphere.copy(graphTouchFlashesEnabled = enabled))
                                },
                                graphSpacePhysicsEnabled = atmosphere.graphSpacePhysicsEnabled,
                                onToggleGraphSpacePhysics = { enabled ->
                                    viewModel.updateAtmosphere(atmosphere.copy(graphSpacePhysicsEnabled = enabled))
                                },
                                onGraphVisibilityChanged = onGraphVisibilityChanged
                            )
                        }
                        composable("library") {
                            LibraryWishlistScreen(
                                books = books,
                                wishlist = wishlist,
                                onUpsertBook = { viewModel.upsertBook(it) },
                                onDeleteBook = { viewModel.deleteBook(it) },
                                onUpsertWishlist = { viewModel.upsertWishlist(it) },
                                onDeleteWishlist = { viewModel.deleteWishlist(it) }
                            )
                        }
                        composable("challenges") {
                            ChallengesScreen(
                                challenges = challenges,
                                challengeDays = challengeDays,
                                streakOf = { viewModel.challengeStreak(it) },
                                playerState = playerState,
                                musicLibrary = musicLibrary,
                                musicController = viewModel.musicController,
                                onPlayPlaylist = { id, uri -> viewModel.playPlaylist(id, uri) },
                                onPlayAll = { idx -> viewModel.playAllTracks(idx) },
                                onUpsertChallenge = { viewModel.upsertChallenge(it) },
                                onDeleteChallenge = { viewModel.deleteChallenge(it) },
                                onToggleDay = { chId, day, done -> viewModel.toggleChallengeDay(chId, day, done) }
                            )
                        }
                        composable("reminders") {
                            RemindersScreen(
                                reminders = reminders,
                                onUpsertReminder = { viewModel.upsertReminder(it) },
                                onToggleReminderDone = { viewModel.toggleReminderDone(it) },
                                onDeleteReminder = { viewModel.deleteReminder(it) }
                            )
                        }
                        composable("finance") {
                            FinanceScreen(
                                transactions = transactions,
                                customCategories = customExpenseCats,
                                hideBalance = hideHomeBalance,
                                onToggleHideBalance = { viewModel.toggleHideHomeBalance() },
                                onUpsertTransaction = { viewModel.upsertTransaction(it) },
                                onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                onAddCustomCategory = { viewModel.addCustomExpenseCategory(it) }
                            )
                        }
                        composable("assistant") {
                            val contextSnapshot = remember(
                                profile, focusSettings, focusStats, projects, milestones, actions,
                                reminders, transactions, challenges, challengeDays, weightEntries,
                                ideas, knowledgeGraph, books, wishlist, whatIfScenarios
                            ) {
                                viewModel.buildAiContextSnapshot()
                            }
                            AiAssistantScreen(
                                provider = aiProvider,
                                openAiApiKey = openAiApiKey,
                                openAiModel = openAiModel,
                                contextSnapshot = contextSnapshot,
                                messages = aiMessages,
                                generationState = aiGenerationState,
                                onSendPrompt = { viewModel.sendAiMessage(it) },
                                onSelectProvider = { viewModel.setAiProvider(it) },
                                onSaveOpenAiConfig = { key, model -> viewModel.setOpenAiConfig(key, model) },
                                onClearChat = { viewModel.clearAiChat() },
                                onCreateReminderFromText = { title ->
                                    viewModel.upsertReminder(
                                        ReminderEntity(
                                            title = title,
                                            dueEpochDay = LocalDate.now().toEpochDay(),
                                            priority = 1
                                        )
                                    )
                                },
                                onShowMessage = { viewModel.showBanner(it) }
                            )
                        }
                        composable("music") {
                            MusicScreen(
                                library = musicLibrary,
                                playerState = playerState,
                                musicController = viewModel.musicController,
                                onRefreshScan = { viewModel.scanMusicLibrary() },
                                onAddSafFolder = { viewModel.addSafMusicFolder(it) },
                                onPermissionResult = { viewModel.refreshMusicScanStatus(forceRescan = true) },
                                onHideTrack = { viewModel.hideAudioTrack(it) },
                                onUnhideTrack = { viewModel.unhideAudioTrack(it) },
                                onUnhideAllTracks = { viewModel.unhideAllAudioTracks() },
                                onPlayAll = { idx -> viewModel.playAllTracks(idx) },
                                onPlayPlaylist = { id, uri -> viewModel.playPlaylist(id, uri) },
                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                onAddTrackToPlaylist = { plId, uri -> viewModel.addTrackToPlaylist(plId, uri) },
                                onRemovePlaylistTrack = { id -> viewModel.removeTrackFromPlaylist(id) },
                                onMovePlaylistTrack = { plId, from, to -> viewModel.movePlaylistTrack(plId, from, to) },
                                onClose = {
                                    if (!navController.popBackStack()) {
                                        navController.navigate("home") {
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            )
                        }
                        composable("progress") {
                            ArchiveProgressScreen(
                                initialTab = 0,
                                stats = focusStats,
                                timeline = archiveTimeline
                            )
                        }
                        composable("archive") {
                            ArchiveProgressScreen(
                                initialTab = 1,
                                stats = focusStats,
                                timeline = archiveTimeline
                            )
                        }
                        composable("profile") {
                            ProfileSettingsScreen(
                                initialTab = 0,
                                profile = profile,
                                weightEntries = weightEntries,
                                atmosphere = atmosphere,
                                focusSettings = focusSettings,
                                notificationSettings = notificationSettings,
                                aiProvider = aiProvider,
                                openAiApiKey = openAiApiKey,
                                openAiModel = openAiModel,
                                appUpdateUrl = appUpdateUrl,
                                onSaveAppUpdateUrl = { viewModel.setAppUpdateUrl(it) },
                                onUpdateProfile = { viewModel.updateProfile(it) },
                                onUpsertWeightEntry = { viewModel.upsertWeightEntry(it) },
                                onDeleteWeightEntry = { viewModel.deleteWeightEntry(it) },
                                onUpdateAtmosphere = { viewModel.updateAtmosphere(it) },
                                onUpdateFocusSettings = { viewModel.updateFocusSettings(it) },
                                onUpdateNotifications = { viewModel.updateNotifications(it) },
                                onSetAiProvider = { viewModel.setAiProvider(it) },
                                onSaveOpenAiConfig = { k, m -> viewModel.setOpenAiConfig(k, m) },
                                onExportBackup = { viewModel.exportBackup(it) },
                                onImportBackup = { viewModel.importBackup(it) },
                                onShowMessage = { viewModel.showBanner(it) }
                            )
                        }
                        composable("what_if") {
                            val currentNetRub = remember(transactions) {
                                transactions
                                    .filter { it.currency == "RUB" }
                                    .sumOf { if (it.isIncome) it.amount else -it.amount }
                            }
                            WhatIfScreen(
                                scenarios = whatIfScenarios,
                                branches = whatIfBranches,
                                currentNetRubBalance = currentNetRub,
                                onUpsertScenario = { scenario, onCreated ->
                                    viewModel.upsertWhatIfScenario(scenario, onCreated)
                                },
                                onDeleteScenario = { viewModel.deleteWhatIfScenario(it) },
                                onUpsertBranch = { viewModel.upsertWhatIfBranch(it) },
                                onDeleteBranch = { viewModel.deleteWhatIfBranch(it) },
                                onToggleBranch = { viewModel.toggleWhatIfBranch(it) }
                            )
                        }
                    }
                }
            }
        }
    }
        }
    }

    if (showFocusConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showFocusConfirmDialog = false },
            title = { Text("Войти в режим фокуса?") },
            text = {
                Text(
                    "Экран переключится в чистый AMOLED-режим с секундомером и мини-плеером. Цель на день: ${focusSettings.dailyGoalMinutes} мин."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFocusConfirmDialog = false
                        viewModel.enterFocusMode()
                    }
                ) { Text("Начать фокус") }
            },
            dismissButton = {
                TextButton(onClick = { showFocusConfirmDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = tokens.glassSurfaceElevated
        ) {
            val extraRoutes = remember(atmosphere.whatIfEnabled) {
                buildList {
                    add(NavDestination("assistant", "ИИ-помощник", McIcons.Assistant))
                    add(NavDestination("reminders", "Напоминания", McIcons.Reminders))
                    add(NavDestination("finance", "Финансы", McIcons.Finance))
                    add(NavDestination("profile", "Профиль и настройки", McIcons.Profile))
                    add(NavDestination("ideas", "My Timeline", McIcons.Idea))
                    add(NavDestination("knowledge", "База знаний", McIcons.Knowledge))
                    add(NavDestination("library", "Library & Wishlist", McIcons.Library))
                    if (atmosphere.whatIfEnabled) {
                        add(NavDestination("what_if", "What If", McIcons.WhatIf))
                    }
                    add(NavDestination("music", "Музыка", McIcons.Music))
                    add(NavDestination("progress", "Progress", McIcons.Progress))
                    add(NavDestination("archive", "Archive", McIcons.Archive))
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("Все разделы", style = MaterialTheme.typography.titleLarge, color = tokens.textPrimary)
                }
                items(extraRoutes, key = { it.route }) { dest ->
                    GlassCard(
                        onClick = {
                            showMoreSheet = false
                            navigateTo(dest.route)
                        },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(dest.icon, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(22.dp))
                            Text(dest.label, style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                        }
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showDeXHotkeysDialog) {
        AlertDialog(
            onDismissRequest = { showDeXHotkeysDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.DesktopWindows, contentDescription = null, tint = tokens.accent)
                    Text("For DeX Special · Горячие клавиши")
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DeXModeDetector.shortcuts, key = { it.keys }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = tokens.accent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = item.keys,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoTabularFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tokens.accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDeXHotkeysDialog = false }) { Text("Закрыть") }
            }
        )
    }
}
