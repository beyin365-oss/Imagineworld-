package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.GameRepository
import com.example.firebase.configureAppCheck
import com.example.model.AppScreen
import com.example.network.observeIsOnline
import com.example.ui.AppViewModel
import com.example.ui.components.AppUpdateBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CharacterSelectScreen
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.InventionWorkshopScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WaitingRoomScreen
import com.example.ui.screens.WorldSelectScreen
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralFlare
import com.example.ui.theme.IceWhite
import com.example.ui.theme.ImagineWorldTheme
import com.example.ui.theme.SkyObsidian
import com.example.update.AppUpdateState
import com.example.update.PlayUpdateManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge and render Compose UI
        enableEdgeToEdge()
        setContent {
            ImagineWorldTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = SkyObsidian) {
                    ImagineWorldRoot()
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun ImagineWorldRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isOnline by remember(context) { observeIsOnline(context) }
        .collectAsStateWithLifecycle(initialValue = true)

    val updateManager = remember(context) { PlayUpdateManager(context) }
    val updateState by updateManager.state.collectAsStateWithLifecycle()
    val updateBannerDismissed by updateManager.bannerDismissed.collectAsStateWithLifecycle()

    val updateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        updateManager.handleActivityResult(result.resultCode)
    }

    LaunchedEffect(updateManager) {
        updateManager.checkForUpdate(
            isManual = false,
            immediateResumeLauncher = updateLauncher,
        )
    }

    DisposableEffect(updateManager, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateManager.resumeIfNeeded(updateLauncher)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            updateManager.release()
        }
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedGameApp(
                    uid = uid,
                    isPlayStoreInstall = updateManager.isPlayStoreInstall,
                    updateState = updateState,
                    onCheckForUpdate = {
                        updateManager.checkForUpdate(
                            isManual = true,
                            immediateResumeLauncher = updateLauncher,
                        )
                    },
                    onStartUpdate = { updateManager.startUpdate(updateLauncher) },
                    onCompleteUpdate = updateManager::completeFlexibleUpdate,
                )
            }
        }

        AnimatedVisibility(
            visible = !isOnline,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp),
        ) {
            Surface(
                color = CoralContainer.copy(alpha = 0.94f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, CoralFlare.copy(alpha = 0.8f)),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("offline_status_banner"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudOff,
                        contentDescription = stringResource(R.string.connectivity_offline_cd),
                        tint = CoralFlare,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.connectivity_offline_banner),
                        style = MaterialTheme.typography.labelMedium,
                        color = IceWhite,
                    )
                }
            }
        }

        val showUpdateBanner = !updateBannerDismissed && (
            updateState is AppUpdateState.UpdateAvailable ||
                updateState is AppUpdateState.Downloading ||
                updateState is AppUpdateState.Downloaded
            )
        AnimatedVisibility(
            visible = showUpdateBanner,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            AppUpdateBanner(
                state = updateState,
                onStartUpdate = { updateManager.startUpdate(updateLauncher) },
                onCompleteUpdate = updateManager::completeFlexibleUpdate,
                onDismiss = updateManager::dismissBanner,
            )
        }
    }
}

@Composable
private fun AuthenticatedGameApp(
    uid: String,
    isPlayStoreInstall: Boolean,
    updateState: AppUpdateState,
    onCheckForUpdate: () -> Unit,
    onStartUpdate: () -> Unit,
    onCompleteUpdate: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: AppViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                AppViewModel(
                    uid = uid,
                    repository = GameRepository(context.applicationContext),
                )
            }
        }
    )

    val screen by vm.screen.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val selectedBiome by vm.selectedBiome.collectAsStateWithLifecycle()
    val selectedMode by vm.selectedMode.collectAsStateWithLifecycle()
    val isMuted by vm.isMuted.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
    val savedInventionsState by vm.savedInventionsState.collectAsStateWithLifecycle()
    val matchHistoryState by vm.matchHistoryState.collectAsStateWithLifecycle()
    val leaderboardState by vm.leaderboardState.collectAsStateWithLifecycle()
    val publicRoomsState by vm.publicRoomsState.collectAsStateWithLifecycle()
    val activeRoom by vm.activeRoom.collectAsStateWithLifecycle()
    val roomPlayers by vm.roomPlayers.collectAsStateWithLifecycle()
    val simulation by vm.simulation.collectAsStateWithLifecycle()
    val showWorkshopOverlay by vm.showWorkshopOverlay.collectAsStateWithLifecycle()
    val forgeState by vm.forgeState.collectAsStateWithLifecycle()
    val matchResult by vm.matchResult.collectAsStateWithLifecycle()

    // Keep screen awake and use transient immersive bars during active 3D gameplay
    val isGameplayActive = screen == AppScreen.GAMEPLAY
    DisposableEffect(isGameplayActive, view) {
        val window = context.findActivity()?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (isGameplayActive) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val disposeWindow = context.findActivity()?.window
            if (disposeWindow != null && isGameplayActive) {
                disposeWindow.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                WindowCompat.getInsetsController(disposeWindow, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    Scaffold(
        containerColor = SkyObsidian,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.navigationBarsPadding())
        },
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            when (screen) {
                AppScreen.HUB -> HomeHubScreen(
                    profile = profile,
                    selectedBiome = selectedBiome,
                    selectedMode = selectedMode,
                    isMuted = isMuted,
                    isBusy = isBusy,
                    onPlayNow = vm::startQuickPlay,
                    onSelectMode = vm::selectMode,
                    onNavigate = vm::navigateTo,
                    onToggleMute = vm::toggleMute,
                )
                AppScreen.LOBBY -> LobbyScreen(
                    roomsState = publicRoomsState,
                    selectedBiome = selectedBiome,
                    selectedMode = selectedMode,
                    isBusy = isBusy,
                    onBack = vm::navigateBack,
                    onCreateRoom = vm::createLobbyRoom,
                    onJoinRoom = vm::joinLobbyRoom,
                    onJoinByCode = vm::joinByRoomCode,
                )
                AppScreen.WAITING_ROOM -> {
                    val room = activeRoom
                    if (room != null) {
                        WaitingRoomScreen(
                            room = room,
                            players = roomPlayers,
                            currentUid = uid,
                            onStartMatch = vm::hostStartMatch,
                            onLeave = vm::leaveActiveRoom,
                        )
                    } else {
                        LaunchedEffect(Unit) { vm.navigateTo(AppScreen.HUB) }
                    }
                }
                AppScreen.WORLD_SELECT -> WorldSelectScreen(
                    profile = profile,
                    selectedBiome = selectedBiome,
                    onSelect = vm::selectBiome,
                    onBack = vm::navigateBack,
                )
                AppScreen.CHARACTER -> CharacterSelectScreen(
                    profile = profile,
                    isBusy = isBusy,
                    onSave = vm::updateCharacter,
                    onBack = vm::navigateBack,
                )
                AppScreen.WORKSHOP -> InventionWorkshopScreen(
                    forgeState = forgeState,
                    savedInventionsState = savedInventionsState,
                    canDeployInWorld = simulation != null,
                    availableScrap = simulation?.scrap,
                    onForge = vm::forgeInvention,
                    onSave = vm::saveBlueprintToLibrary,
                    onDeploy = vm::deployBlueprintInGame,
                    onDeleteSaved = vm::deleteBlueprint,
                    onBack = vm::navigateBack,
                )
                AppScreen.GAMEPLAY -> {
                    val sim = simulation
                    if (sim != null) {
                        GameplayScreen(
                            simulation = sim,
                            room = activeRoom,
                            roomPlayers = roomPlayers,
                            isMuted = isMuted,
                            showWorkshopOverlay = showWorkshopOverlay,
                            forgeState = forgeState,
                            savedInventionsState = savedInventionsState,
                            matchResult = matchResult,
                            onToggleMute = vm::toggleMute,
                            onOpenWorkshop = vm::openWorkshopOverlay,
                            onForgeInvention = vm::forgeInvention,
                            onSaveBlueprint = vm::saveBlueprintToLibrary,
                            onPreviewInWorld = vm::previewBlueprintInWorld,
                            onConfirmPlacement = vm::confirmPlacementDeploy,
                            onCancelPlacementToPanel = vm::cancelPlacementAndReopenPanel,
                            onDeployBlueprint = vm::deployBlueprintInGame,
                            onNetworkSyncTick = vm::syncPlayerTick,
                            onExitToHub = vm::exitGameplayToHub,
                        )
                    } else {
                        LaunchedEffect(Unit) { vm.navigateTo(AppScreen.HUB) }
                    }
                }
                AppScreen.LEADERBOARD -> LeaderboardScreen(
                    leaderboardState = leaderboardState,
                    currentUid = uid,
                    onBack = vm::navigateBack,
                )
                AppScreen.PROFILE -> ProfileScreen(
                    profile = profile,
                    matchHistoryState = matchHistoryState,
                    isPlayStoreInstall = isPlayStoreInstall,
                    updateState = updateState,
                    onCheckForUpdate = onCheckForUpdate,
                    onStartUpdate = onStartUpdate,
                    onCompleteUpdate = onCompleteUpdate,
                    onSignOut = {
                        signOutUser(credentialManager, scope)
                    },
                    onBack = vm::navigateBack,
                )
            }
        }
    }
}
