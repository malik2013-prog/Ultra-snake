package com.example.ui

import android.os.Build
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.assets.AssetPack
import com.example.assets.SnakeSkin
import com.example.assets.TrailStyle
import com.example.engine.Direction
import com.example.engine.GameMode
import com.example.firebase.AdminDeviceManager
import com.example.firebase.authStateFlow
import com.example.firebase.hasGoogleServicesConfig
import com.example.firebase.safeFirebaseAuth
import com.example.firebase.signOutGoogle
import com.example.multiplayer.MultiplayerPlayer
import com.example.multiplayer.MultiplayerRepository
import com.example.multiplayer.MultiplayerViewModel
import com.example.multiplayer.RoomStatus
import com.example.viewport.InsetsPx
import com.example.viewport.ViewportFitter
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun GameScreen(viewModel: GameViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val densityObj = LocalDensity.current
    val density = densityObj.density
    val layoutDirection = LocalLayoutDirection.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val assetPack = remember(context) { AssetPack(context.applicationContext) }

    // Safe Firebase Auth lookup — never crashes single-player launch if FirebaseApp is missing/uninitialized
    val firebaseAuth = remember(context) { safeFirebaseAuth(context.applicationContext) }
    val authFlow = remember(firebaseAuth) { firebaseAuth?.authStateFlow() ?: flowOf<FirebaseUser?>(null) }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = firebaseAuth?.currentUser)

    var showMultiplayer by remember { mutableStateOf(false) }
    var mpRivals by remember { mutableStateOf<List<MultiplayerPlayer>>(emptyList()) }
    var matchFinishReported by remember { mutableStateOf(false) }

    // Lifecycle audio/auto-pause binding
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppPaused()
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            assetPack.clear()
        }
    }

    // Protect active gameplay from accidental system Back gestures
    BackHandler(
        enabled = uiState.phase == ScreenPhase.PLAYING ||
            uiState.showSkinsSheet ||
            uiState.showSettingsSheet ||
            showMultiplayer
    ) {
        when {
            uiState.showSkinsSheet -> viewModel.setSkinsSheetOpen(false)
            uiState.showSettingsSheet -> viewModel.setSettingsSheetOpen(false)
            showMultiplayer -> showMultiplayer = false
            uiState.phase == ScreenPhase.PLAYING -> viewModel.pauseRun()
        }
    }

    // 60/120 FPS Choreographer-driven frame loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat()
                    viewModel.onFrameTick(dt)
                }
                lastNanos = frameNanos
            }
        }
    }

    // Vanishing ghost gesture state
    var gestureVisual by remember { mutableStateOf(GestureVisualState()) }

    // Smooth fade-out of the ghost gesture indicator after finger lift
    LaunchedEffect(gestureVisual.active, gestureVisual.alpha) {
        if (!gestureVisual.active && gestureVisual.alpha > 0.01f) {
            delay(16L)
            gestureVisual = gestureVisual.copy(alpha = (gestureVisual.alpha - 0.08f).coerceAtLeast(0f))
        }
    }

    // Gather DisplayCutout + System Bars + hardware RoundedCorner radius
    val safeDrawing = WindowInsets.safeDrawing
    val cutoutInsets = WindowInsets.displayCutout
    val statusInsets = WindowInsets.statusBars
    val navInsets = WindowInsets.navigationBars
    val cornerRadiusPx = remember(view) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val r = view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0
            val rb = view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0
            maxOf(r, rb).toFloat()
        } else {
            0f
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        if (screenW <= 0f || screenH <= 0f) return@BoxWithConstraints

        val insetsPx = InsetsPx(
            left = maxOf(
                safeDrawing.getLeft(densityObj, layoutDirection),
                cutoutInsets.getLeft(densityObj, layoutDirection)
            ).toFloat(),
            top = maxOf(
                safeDrawing.getTop(densityObj),
                cutoutInsets.getTop(densityObj),
                statusInsets.getTop(densityObj)
            ).toFloat(),
            right = maxOf(
                safeDrawing.getRight(densityObj, layoutDirection),
                cutoutInsets.getRight(densityObj, layoutDirection)
            ).toFloat(),
            bottom = maxOf(
                safeDrawing.getBottom(densityObj),
                navInsets.getBottom(densityObj)
            ).toFloat(),
            cornerRadiusPx = cornerRadiusPx
        )

        val (gridCols, gridRows) = remember(screenW, screenH) {
            ViewportFitter.recommendGridSize(screenW, screenH, baseCols = 16)
        }

        LaunchedEffect(gridCols, gridRows) {
            viewModel.onViewportGridMeasured(gridCols, gridRows)
        }

        val viewport = remember(screenW, screenH, density, gridCols, gridRows, insetsPx, uiState.settings.fitMode) {
            ViewportFitter.compute(
                screenWidthPx = screenW,
                screenHeightPx = screenH,
                density = density,
                gridCols = gridCols,
                gridRows = gridRows,
                insets = insetsPx,
                fitMode = uiState.settings.fitMode,
                topHudReserveDp = 78f,
                bottomReserveDp = 22f,
                outerMarginDp = 10f,
                snapToWholePixels = true
            )
        }

        val swipeThresholdPx = (uiState.settings.swipeThresholdDp * density).coerceAtLeast(18f)
        val pauseEdgeZonePx = insetsPx.effectiveTop + 100f * density
        val skin = remember(uiState.settings.selectedSkinId) { SnakeSkin.byId(uiState.settings.selectedSkinId) }
        val trail = remember(uiState.settings.selectedTrailId) { TrailStyle.byId(uiState.settings.selectedTrailId) }

        // Full-screen pure touch layer (no D-pad / no arrow buttons!)
        GameCanvas(
            snapshot = uiState.snapshot,
            viewport = viewport,
            assetPack = assetPack,
            skin = skin,
            trail = trail,
            gestureVisual = gestureVisual.copy(dashEnergy = uiState.snapshot.dashEnergy),
            showGhost = uiState.settings.showGhost,
            rivalPlayers = if (uiState.isMultiplayerMatch) mpRivals else emptyList(),
            festiveMode = uiState.settings.festiveMode,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(uiState.phase, swipeThresholdPx, pauseEdgeZonePx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                        if (uiState.phase == ScreenPhase.PAUSED) {
                            return@awaitEachGesture
                        }
                        if (uiState.phase != ScreenPhase.PLAYING) {
                            return@awaitEachGesture
                        }

                        var anchorX = down.position.x
                        var anchorY = down.position.y
                        val startX = anchorX
                        val startY = anchorY
                        var swiped = false
                        var holdDashActive = false
                        var triggeredTwoFingerDash = false

                        gestureVisual = GestureVisualState(
                            active = true,
                            anchorX = anchorX,
                            anchorY = anchorY,
                            alpha = 0.85f,
                            isHoldDashing = false,
                            dashEnergy = uiState.snapshot.dashEnergy
                        )

                        // Schedule hold-to-dash activation if user holds finger steady
                        val holdJob = scope.launch {
                            delay(210L)
                            if (!swiped) {
                                holdDashActive = true
                                viewModel.onDashHeld(true)
                                gestureVisual = gestureVisual.copy(isHoldDashing = true, alpha = 0.95f)
                            }
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val pressedPointers = event.changes.filter { it.pressed }

                                // 2-finger tap gesture triggers instant short Dash burst!
                                if (pressedPointers.size >= 2 && !triggeredTwoFingerDash) {
                                    triggeredTwoFingerDash = true
                                    viewModel.onQuickDashGesture()
                                    gestureVisual = gestureVisual.copy(isHoldDashing = true, alpha = 1f)
                                }

                                if (pressedPointers.isEmpty()) break

                                val current = pressedPointers.first().position
                                val dx = current.x - anchorX
                                val dy = current.y - anchorY
                                val dist = hypot(dx, dy)

                                // Top-edge downward swipe -> Pause
                                if (!swiped && startY <= pauseEdgeZonePx && (current.y - startY) > 64f * density && abs(current.x - startX) < 56f * density) {
                                    holdJob.cancel()
                                    viewModel.onDashHeld(false)
                                    viewModel.pauseRun()
                                    break
                                }

                                if (dist >= swipeThresholdPx) {
                                    swiped = true
                                    val dir = if (abs(dx) >= abs(dy)) {
                                        if (dx > 0f) Direction.RIGHT else Direction.LEFT
                                    } else {
                                        if (dy > 0f) Direction.DOWN else Direction.UP
                                    }
                                    viewModel.onSwipeDirection(dir)
                                    // Re-anchor smoothly for continuous rapid zig-zag swipes!
                                    anchorX = current.x
                                    anchorY = current.y
                                    gestureVisual = GestureVisualState(
                                        active = true,
                                        anchorX = anchorX,
                                        anchorY = anchorY,
                                        vectorX = 0f,
                                        vectorY = 0f,
                                        lastDirection = dir,
                                        alpha = 0.95f,
                                        isHoldDashing = holdDashActive,
                                        dashEnergy = uiState.snapshot.dashEnergy
                                    )
                                } else {
                                    gestureVisual = gestureVisual.copy(
                                        active = true,
                                        vectorX = dx,
                                        vectorY = dy,
                                        alpha = 0.85f,
                                        isHoldDashing = holdDashActive,
                                        dashEnergy = uiState.snapshot.dashEnergy
                                    )
                                }
                            }
                        } finally {
                            holdJob.cancel()
                            if (holdDashActive) {
                                viewModel.onDashHeld(false)
                            }
                            gestureVisual = gestureVisual.copy(active = false, isHoldDashing = false)
                        }
                    }
                }
        )

        // Screen-phase overlays
        when (uiState.phase) {
            ScreenPhase.TITLE -> {
                TitleOverlay(
                    selectedMode = uiState.settings.selectedMode,
                    progress = uiState.progress,
                    muted = uiState.settings.sfxMuted && uiState.settings.ambientMuted,
                    onSelectMode = viewModel::selectMode,
                    onPlay = { viewModel.startRun(uiState.settings.selectedMode) },
                    onOpenSkins = { viewModel.setSkinsSheetOpen(true) },
                    onOpenSettings = { viewModel.setSettingsSheetOpen(true) },
                    onToggleMute = viewModel::toggleMuteAll,
                    onOpenMultiplayer = { showMultiplayer = true },
                    onOuroborosEasterEgg = viewModel::onTitleOuroborosTriggered,
                    festiveMode = uiState.settings.festiveMode,
                    onFirework = viewModel::onTitleFireworkTriggered
                )
            }
            ScreenPhase.PLAYING -> {
                MinimalGameHud(
                    snapshot = uiState.snapshot,
                    bestScore = uiState.progress.bestFor(uiState.snapshot.mode),
                    muted = uiState.settings.sfxMuted && uiState.settings.ambientMuted,
                    onPause = viewModel::pauseRun,
                    onToggleMute = viewModel::toggleMuteAll
                )
            }
            ScreenPhase.PAUSED -> {
                MinimalGameHud(
                    snapshot = uiState.snapshot,
                    bestScore = uiState.progress.bestFor(uiState.snapshot.mode),
                    muted = uiState.settings.sfxMuted && uiState.settings.ambientMuted,
                    onPause = viewModel::resumeRun,
                    onToggleMute = viewModel::toggleMuteAll
                )
                PauseOverlay(
                    onResume = viewModel::resumeRun,
                    onRestart = { viewModel.startRun(uiState.snapshot.mode) },
                    onMenu = viewModel::returnToTitle
                )
            }
            ScreenPhase.GAME_OVER -> {
                uiState.runSummary?.let { summary ->
                    val wasMp = uiState.isMultiplayerMatch
                    GameOverOverlay(
                        summary = summary,
                        onInstantRestart = { viewModel.startRun(summary.mode) },
                        onMenu = {
                            viewModel.returnToTitle()
                            if (wasMp) showMultiplayer = true
                        },
                        onOpenSkins = { viewModel.setSkinsSheetOpen(true) }
                    )
                }
            }
        }

        // Auth-gated Firebase Google-account Multiplayer overlay & live match sync
        if (showMultiplayer || uiState.isMultiplayerMatch) {
            val signedInUser = currentUser
            val firestoreDb = remember(firebaseAuth) {
                if (firebaseAuth == null) null
                else runCatching {
                    FirebaseFirestore.getInstance(
                        context.applicationContext.getString(R.string.firestore_database_id)
                    )
                }.getOrNull()
            }
            val credentialManager = remember(context) {
                runCatching { CredentialManager.create(context) }.getOrNull()
            }

            if (firebaseAuth == null || firestoreDb == null || signedInUser == null) {
                LaunchedEffect(firebaseAuth, firestoreDb, signedInUser) {
                    mpRivals = emptyList()
                    if (uiState.isMultiplayerMatch) {
                        viewModel.returnToTitle()
                    }
                }
                if (showMultiplayer) {
                    val hasCfg = remember(context) { hasGoogleServicesConfig(context) }
                    val unavailableMsg = when {
                        firebaseAuth == null && !hasCfg ->
                            "В этой сборке отсутствует app/google-services.json. Добавьте файл в репозиторий (или секрет GOOGLE_SERVICES_JSON_BASE64 в GitHub) и пересоберите APK."
                        firebaseAuth == null ->
                            "Онлайн-мультиплеер недоступен: Firebase не удалось инициализировать на этом устройстве."
                        firestoreDb == null ->
                            "Онлайн-мультиплеер недоступен: не удалось подключиться к базе Firestore."
                        else -> null
                    }
                    MultiplayerAuthScreen(
                        onAuthSuccess = {},
                        onDismiss = { showMultiplayer = false },
                        isFirebaseAvailable = firebaseAuth != null && firestoreDb != null,
                        unavailableMessage = unavailableMsg
                    )
                }
            } else {
                key(signedInUser.uid) {
                    val uid = signedInUser.uid
                    val displayName = signedInUser.displayName?.takeIf { it.isNotBlank() } ?: "Игрок"
                    val mpVm: MultiplayerViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                MultiplayerViewModel(
                                    repository = MultiplayerRepository(firestoreDb, firebaseAuth),
                                    currentUserId = uid,
                                    initialDisplayName = displayName
                                )
                            }
                        }
                    )

                    val profileState by mpVm.profileState.collectAsStateWithLifecycle()
                    val roomsState by mpVm.myRoomsState.collectAsStateWithLifecycle()
                    val activeRoom by mpVm.activeRoom.collectAsStateWithLifecycle()
                    val isBusy by mpVm.isBusy.collectAsStateWithLifecycle()
                    val statusMessage by mpVm.statusMessage.collectAsStateWithLifecycle()
                    val errorMessage by mpVm.errorMessage.collectAsStateWithLifecycle()
                    val pendingAdminEvent by mpVm.pendingAdminEvent.collectAsStateWithLifecycle()

                    DisposableEffect(Unit) {
                        onDispose {
                            mpRivals = emptyList()
                        }
                    }

                    // Sync rival markers into GameCanvas
                    LaunchedEffect(activeRoom, uid, uiState.isMultiplayerMatch) {
                        mpRivals = if (uiState.isMultiplayerMatch) {
                            activeRoom?.sortedPlayers?.filter { it.uid != uid }.orEmpty()
                        } else {
                            emptyList()
                        }
                    }

                    // Auto-start local game when host launches room match
                    LaunchedEffect(activeRoom?.status, activeRoom?.mode, showMultiplayer, uiState.isMultiplayerMatch) {
                        val room = activeRoom
                        if (room != null &&
                            room.status == RoomStatus.PLAYING &&
                            showMultiplayer &&
                            !uiState.isMultiplayerMatch
                        ) {
                            matchFinishReported = false
                            viewModel.startMultiplayerRun(GameMode.byId(room.mode))
                            showMultiplayer = false
                        }
                    }

                    // Broadcast live DEBUG-only admin events into active gameplay
                    LaunchedEffect(pendingAdminEvent, uiState.isMultiplayerMatch, uiState.phase) {
                        val pending = pendingAdminEvent ?: return@LaunchedEffect
                        if (uiState.isMultiplayerMatch && uiState.phase == ScreenPhase.PLAYING) {
                            viewModel.applyMultiplayerAdminEvent(pending.second.name, pending.second.titleRu)
                            mpVm.consumePendingAdminEvent(pending.first)
                        }
                    }

                    // Periodic player state sync during active multiplayer run
                    LaunchedEffect(uiState.isMultiplayerMatch, uiState.phase, activeRoom?.roomCode) {
                        if (uiState.isMultiplayerMatch &&
                            uiState.phase == ScreenPhase.PLAYING &&
                            activeRoom != null
                        ) {
                            matchFinishReported = false
                            while (isActive) {
                                val s = viewModel.uiState.value
                                val head = s.snapshot.body.firstOrNull()
                                mpVm.syncMyMatchState(
                                    score = s.snapshot.score,
                                    length = s.snapshot.body.size.coerceAtLeast(1),
                                    alive = !s.snapshot.isGameOver,
                                    headX = head?.x ?: 0,
                                    headY = head?.y ?: 0,
                                    dir = s.snapshot.direction.name,
                                    skinId = s.settings.selectedSkinId
                                )
                                delay(450L)
                            }
                        }
                    }

                    // Report final score & winner when local player finishes a multiplayer run
                    LaunchedEffect(uiState.isMultiplayerMatch, uiState.phase, activeRoom?.roomCode) {
                        val room = activeRoom
                        if (uiState.isMultiplayerMatch &&
                            uiState.phase == ScreenPhase.GAME_OVER &&
                            room != null &&
                            !matchFinishReported
                        ) {
                            matchFinishReported = true
                            val s = viewModel.uiState.value
                            val head = s.snapshot.body.firstOrNull()
                            val myScore = s.snapshot.score
                            mpVm.syncMyMatchState(
                                score = myScore,
                                length = s.snapshot.body.size.coerceAtLeast(1),
                                alive = false,
                                headX = head?.x ?: 0,
                                headY = head?.y ?: 0,
                                dir = s.snapshot.direction.name,
                                skinId = s.settings.selectedSkinId
                            )
                            val topRival = room.players.values
                                .filter { it.uid != uid }
                                .maxByOrNull { it.score }
                            val winnerUid = if (topRival != null && topRival.score > myScore.toLong()) {
                                topRival.uid
                            } else {
                                uid
                            }
                            mpVm.finishMatch(winnerUid, myScore)
                        }
                    }

                    if (showMultiplayer) {
                        MultiplayerLobbyOverlay(
                            currentUserId = uid,
                            userDisplayName = displayName,
                            selectedMode = uiState.settings.selectedMode,
                            selectedSkinId = uiState.settings.selectedSkinId,
                            profileState = profileState,
                            roomsState = roomsState,
                            activeRoom = activeRoom,
                            isBusy = isBusy,
                            statusMessage = statusMessage,
                            errorMessage = errorMessage,
                            onCreateRoom = { mode -> mpVm.createRoom(mode, uiState.settings.selectedSkinId) },
                            onJoinRoom = { code -> mpVm.joinRoom(code, uiState.settings.selectedSkinId) },
                            onOpenRoom = mpVm::attachToRoom,
                            onLeaveRoom = mpVm::leaveRoomView,
                            onStartMatch = mpVm::startMatch,
                            onRematch = { mpVm.requestRematch(uiState.settings.selectedSkinId) },
                            onDeleteRoom = mpVm::deleteRoom,
                            onTriggerAdminEvent = mpVm::triggerAdminEvent,
                            onBindDevice = {
                                val hash = AdminDeviceManager.bindCurrentDeviceLocally(context)
                                mpVm.bindDeviceHash(hash)
                            },
                            onUnbindDevice = {
                                AdminDeviceManager.unbindLocally(context)
                                mpVm.bindDeviceHash("")
                            },
                            onSignOut = {
                                mpVm.leaveRoomView()
                                mpRivals = emptyList()
                                signOutGoogle(credentialManager, scope, firebaseAuth) {
                                    if (uiState.isMultiplayerMatch) viewModel.returnToTitle()
                                }
                            },
                            onClose = { showMultiplayer = false }
                        )
                    } else {
                        val currentRoom = activeRoom
                        if (uiState.isMultiplayerMatch &&
                            uiState.phase == ScreenPhase.PLAYING &&
                            currentRoom != null
                        ) {
                            MultiplayerInGameHud(
                                room = currentRoom,
                                currentUserId = uid,
                                onTriggerAdminEvent = mpVm::triggerAdminEvent
                            )
                        }
                    }
                }
            }
        }

        // Modal sheets
        if (uiState.showSkinsSheet) {
            SkinsSheet(
                progress = uiState.progress,
                selectedSkinId = uiState.settings.selectedSkinId,
                selectedTrailId = uiState.settings.selectedTrailId,
                festiveMode = uiState.settings.festiveMode,
                onSelectSkin = viewModel::selectSkin,
                onSelectTrail = viewModel::selectTrail,
                onDismiss = { viewModel.setSkinsSheetOpen(false) }
            )
        }
        if (uiState.showSettingsSheet) {
            SettingsSheet(
                settings = uiState.settings,
                onSwipeThresholdChange = viewModel::updateSwipeThreshold,
                onFitModeChange = viewModel::updateFitMode,
                onToggleSfx = viewModel::toggleSfx,
                onToggleAmbient = viewModel::toggleAmbient,
                onToggleHaptics = viewModel::toggleHaptics,
                onToggleGhost = viewModel::toggleGhost,
                onToggleFestive = viewModel::toggleFestiveMode,
                onDismiss = { viewModel.setSettingsSheetOpen(false) }
            )
        }
    }
}
