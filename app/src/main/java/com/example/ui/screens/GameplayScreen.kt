package com.example.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.engine.GameSimulation
import com.example.engine.HudSnapshot
import com.example.engine.MarkerKind
import com.example.engine.NearbyAction
import com.example.engine.WorldGlView
import com.example.model.GameMode
import com.example.model.GameRoom
import com.example.model.InventionBlueprint
import com.example.model.InventionCategory
import com.example.model.RoomPlayer
import com.example.model.SavedInvention
import com.example.model.UiState
import com.example.ui.MatchResultSummary
import com.example.ui.components.RadarMinimap
import com.example.ui.components.VirtualJoystick
import com.example.ui.components.parseComposeColor
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.CoralFlare
import com.example.ui.theme.EmeraldBlueprint
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBorder
import com.example.ui.theme.SkyObsidian
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TwilightNavy
import kotlin.math.roundToInt

@Composable
fun GameplayScreen(
    simulation: GameSimulation,
    room: GameRoom?,
    roomPlayers: List<RoomPlayer>,
    isMuted: Boolean,
    showWorkshopOverlay: Boolean,
    forgeState: UiState<InventionBlueprint>,
    savedInventionsState: UiState<List<SavedInvention>>,
    matchResult: MatchResultSummary?,
    onToggleMute: () -> Unit,
    onOpenWorkshop: (Boolean) -> Unit,
    onForgeInvention: (String) -> Unit,
    onSaveBlueprint: (InventionBlueprint) -> Unit,
    onPreviewInWorld: (InventionBlueprint) -> Unit,
    onConfirmPlacement: () -> Unit,
    onCancelPlacementToPanel: () -> Unit,
    onDeployBlueprint: (InventionBlueprint) -> Unit,
    onNetworkSyncTick: () -> Unit,
    onExitToHub: () -> Unit,
) {
    var hud by remember(simulation) { mutableStateOf(HudSnapshot(targetTreasures = simulation.targetTreasures, isCreative = simulation.isCreative)) }
    var isPaused by remember { mutableStateOf(false) }
    var showMapDrawer by remember { mutableStateOf(false) }
    var dragMovesPlacement by remember { mutableStateOf(true) }
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current

    // Hardware keyboard state
    val pressedKeys = remember { mutableSetOf<Int>() }
    fun syncKeysToSim() {
        var kx = 0f
        var ky = 0f
        if (KeyEvent.KEYCODE_A in pressedKeys || KeyEvent.KEYCODE_DPAD_LEFT in pressedKeys) kx -= 1f
        if (KeyEvent.KEYCODE_D in pressedKeys || KeyEvent.KEYCODE_DPAD_RIGHT in pressedKeys) kx += 1f
        if (KeyEvent.KEYCODE_W in pressedKeys || KeyEvent.KEYCODE_DPAD_UP in pressedKeys) ky += 1f
        if (KeyEvent.KEYCODE_S in pressedKeys || KeyEvent.KEYCODE_DPAD_DOWN in pressedKeys) ky -= 1f
        simulation.moveInputX = kx
        simulation.moveInputY = ky
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    BackHandler {
        when {
            hud.placementActive -> onCancelPlacementToPanel()
            showWorkshopOverlay -> onOpenWorkshop(false)
            showMapDrawer -> showMapDrawer = false
            isPaused -> isPaused = false
            else -> isPaused = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SkyObsidian)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { ev ->
                val native = ev.nativeKeyEvent
                val code = native.keyCode
                if (native.action == KeyEvent.ACTION_DOWN) {
                    pressedKeys.add(code)
                    syncKeysToSim()
                    if (code == KeyEvent.KEYCODE_SPACE) simulation.jumpPressed = true
                    if (code == KeyEvent.KEYCODE_E) simulation.triggerPrimaryAction()
                    if (code == KeyEvent.KEYCODE_F) onOpenWorkshop(!showWorkshopOverlay)
                    if (code == KeyEvent.KEYCODE_R && hud.placementActive) simulation.rotatePlacement(45f)
                    if (code == KeyEvent.KEYCODE_C) simulation.toggleCruise()
                    true
                } else if (native.action == KeyEvent.ACTION_UP) {
                    pressedKeys.remove(code)
                    syncKeysToSim()
                    true
                } else false
            },
    ) {
        val screenWPx = with(density) { maxWidth.toPx() }
        val screenHPx = with(density) { maxHeight.toPx() }
        val isWide = maxWidth >= 620.dp

        // FULL-BLEED CONTINUOUS 3D OPENGL WORLD (never pauses or unloads while inventing!)
        WorldGlView(
            simulation = simulation,
            onHudUpdate = { hud = it },
            onNetworkSyncTick = onNetworkSyncTick,
            dragMovesPlacement = dragMovesPlacement,
            modifier = Modifier.fillMaxSize(),
        )

        // World-Projected Floating Nameplates, Treasures & Clues
        hud.markers.forEach { marker ->
            val xPx = (marker.screenX * screenWPx).roundToInt()
            val yPx = (marker.screenY * screenHPx).roundToInt()
            Box(
                modifier = Modifier.offset { IntOffset(xPx - 56, yPx - 24) },
            ) {
                when (marker.kind) {
                    MarkerKind.REMOTE_PLAYER -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SkyObsidian.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, parseComposeColor(marker.colorHex)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(marker.label, style = MaterialTheme.typography.labelSmall, color = IceWhite)
                                LinearProgressIndicator(
                                    progress = { marker.energyRatio },
                                    modifier = Modifier.width(42.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                                    color = EmeraldBlueprint,
                                    trackColor = SurfaceSlate,
                                )
                            }
                        }
                    }
                    MarkerKind.TREASURE -> {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SolarGold.copy(alpha = 0.92f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = SkyObsidian, modifier = Modifier.size(12.dp))
                                Text(marker.subLabel, style = MaterialTheme.typography.labelSmall, color = SkyObsidian, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    MarkerKind.CLUE -> {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EmeraldBlueprint.copy(alpha = 0.9f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(Icons.Filled.Explore, contentDescription = null, tint = SkyObsidian, modifier = Modifier.size(11.dp))
                                Text("CLUE ${marker.subLabel}", style = MaterialTheme.typography.labelSmall, color = SkyObsidian)
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }

        // TOP HUD BAR (stays live & crisp even during inventing & placement!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SkyObsidian.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.55f)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = SolarGold, modifier = Modifier.size(16.dp))
                                val scoreVal = if (simulation.mode == GameMode.TEAM_EXPEDITION) hud.teamTreasures else hud.treasuresCollected
                                Text(
                                    text = if (hud.isCreative) "$scoreVal Relics" else "$scoreVal / ${hud.targetTreasures}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SolarGold,
                                )
                            }
                            Text(
                                text = if (hud.isCreative) "∞ SCRAP" else "${hud.scrap} SCRAP",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBlueprint,
                            )
                            Text(
                                text = "${hud.elapsedSec / 60}:${(hud.elapsedSec % 60).toString().padStart(2, '0')}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoolSilver,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (hud.energy / hud.maxEnergy).coerceIn(0f, 1f) },
                            modifier = Modifier.width(164.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = if (hud.isSlowed) CoralFlare else EmeraldBlueprint,
                            trackColor = SurfaceSlate,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = CircleShape, color = SkyObsidian.copy(alpha = 0.72f)) {
                        IconButton(onClick = { showMapDrawer = true }) {
                            Icon(Icons.Filled.Map, contentDescription = "Objectives & Map", tint = EmeraldBlueprint)
                        }
                    }
                    Surface(shape = CircleShape, color = SkyObsidian.copy(alpha = 0.72f)) {
                        IconButton(onClick = onToggleMute) {
                            Icon(
                                if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = "Toggle audio",
                                tint = CoolSilver,
                            )
                        }
                    }
                    Surface(shape = CircleShape, color = SkyObsidian.copy(alpha = 0.72f)) {
                        IconButton(onClick = { isPaused = true }) {
                            Icon(Icons.Filled.Pause, contentDescription = "Pause game", tint = IceWhite)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                RadarMinimap(
                    world = simulation.world,
                    playerX = hud.playerX,
                    playerZ = hud.playerZ,
                    playerYaw = hud.playerYaw,
                    claimedIds = simulation.localClaimedTreasures + simulation.remoteClaimedTreasures,
                    remotePlayers = roomPlayers,
                    localUid = simulation.localUid,
                    modifier = Modifier.size(74.dp).clickable { showMapDrawer = true },
                )
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (room != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SkyObsidian.copy(alpha = 0.68f),
                            border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = "ROOM ${room.roomCode} • ${roomPlayers.size.coerceAtLeast(1)} LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = IceWhite,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (hud.isCruising) {
                        Surface(
                            modifier = Modifier.clickable { simulation.stopCruise() },
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldBlueprint.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, EmeraldBlueprint),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.DirectionsRun, contentDescription = null, tint = EmeraldBlueprint, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "AUTO-RUN ${hud.speedMps.toInt()} m/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldBlueprint,
                                )
                            }
                        }
                    }
                    if (hud.ridingName.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SolarGold.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, SolarGold),
                        ) {
                            Text(
                                text = "PILOTING: ${hud.ridingName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = hud.activeToast.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SkyObsidian.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, SolarGold.copy(alpha = 0.8f)),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text(
                        text = hud.activeToast,
                        style = MaterialTheme.typography.labelLarge,
                        color = SolarGold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    )
                }
            }
        }

        // STANDARD BOTTOM CONTROLS (hidden only when the docked invention panel or placement bar occupies the bottom)
        if (!showWorkshopOverlay && !hud.placementActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                VirtualJoystick(
                    onMove = { ix, iy ->
                        simulation.moveInputX = ix
                        simulation.moveInputY = iy
                    }
                )

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hud.nearbyActionType != NearbyAction.NONE && hud.nearbyPrompt.isNotBlank()) {
                        Button(
                            onClick = { simulation.triggerPrimaryAction() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                            modifier = Modifier.height(48.dp).testTag("context_action_button"),
                        ) {
                            Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(hud.nearbyPrompt, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (hud.ridingCategory == InventionCategory.FLYER) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(SkyObsidian.copy(alpha = 0.72f))
                                    .border(1.5.dp, CoralFlare, CircleShape)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                simulation.descendHeld = true
                                                tryAwaitRelease()
                                                simulation.descendHeld = false
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = "Descend", tint = CoralFlare)
                            }
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(SkyObsidian.copy(alpha = 0.72f))
                                    .border(1.5.dp, EmeraldBlueprint, CircleShape)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onPress = {
                                                simulation.ascendHeld = true
                                                tryAwaitRelease()
                                                simulation.ascendHeld = false
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Fly Up", tint = EmeraldBlueprint)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier
                                .height(54.dp)
                                .clickable { onOpenWorkshop(true) }
                                .testTag("hud_workshop_button"),
                            shape = RoundedCornerShape(18.dp),
                            color = EmeraldBlueprint,
                            shadowElevation = 6.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SkyObsidian, modifier = Modifier.size(20.dp))
                                Text("INVENT", style = MaterialTheme.typography.labelLarge, color = SkyObsidian)
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(62.dp)
                                .clickable { simulation.jumpPressed = true }
                                .testTag("hud_jump_button"),
                            shape = CircleShape,
                            color = SolarGold,
                            shadowElevation = 6.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("JUMP", style = MaterialTheme.typography.labelLarge, color = SkyObsidian)
                            }
                        }
                    }
                }
            }
        }

        // INTEGRATED NON-BLOCKING IN-WORLD AI INVENTION PANEL
        AnimatedVisibility(
            visible = showWorkshopOverlay && !hud.placementActive,
            enter = if (isWide) slideInHorizontally { it } + fadeIn() else slideInVertically { it } + fadeIn(),
            exit = if (isWide) slideOutHorizontally { it } + fadeOut() else slideOutVertically { it } + fadeOut(),
            modifier = if (isWide) {
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .width(360.dp)
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            },
        ) {
            InWorldInventionPanel(
                forgeState = forgeState,
                savedInventionsState = savedInventionsState,
                availableScrap = if (hud.isCreative) 999 else hud.scrap,
                isCreative = hud.isCreative,
                isCruising = hud.isCruising,
                onToggleCruise = { simulation.toggleCruise() },
                onForge = onForgeInvention,
                onPreviewInWorld = onPreviewInWorld,
                onQuickDeploy = onDeployBlueprint,
                onSave = onSaveBlueprint,
                onClose = { onOpenWorkshop(false) },
            )
        }

        // DIRECT 3D HOLOGRAPHIC PLACEMENT BAR
        val activePlacement = simulation.placementPreview
        AnimatedVisibility(
            visible = hud.placementActive && activePlacement != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 540.dp)
                .fillMaxWidth(),
        ) {
            InWorldPlacementBar(
                blueprintName = activePlacement?.blueprint?.name ?: "Invention",
                statusText = hud.placementStatus,
                valid = hud.placementValid,
                distance = hud.placementDistance,
                rotationDeg = hud.placementRotation,
                dragMovesPlacement = dragMovesPlacement,
                onToggleDragMode = { dragMovesPlacement = !dragMovesPlacement },
                onRotateLeft = { simulation.rotatePlacement(-45f) },
                onRotateRight = { simulation.rotatePlacement(45f) },
                onDistanceChange = { simulation.setPlacementDistance(it) },
                onConfirmDeploy = onConfirmPlacement,
                onBackToWorkshop = onCancelPlacementToPanel,
            )
        }

        // Objectives & Standings Overlay
        if (showMapDrawer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SkyObsidian.copy(alpha = 0.8f))
                    .clickable { showMapDrawer = false },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.padding(20.dp).widthIn(max = 460.dp).fillMaxWidth().clickable(enabled = false) {},
                    shape = RoundedCornerShape(24.dp),
                    color = TwilightNavy,
                    border = BorderStroke(1.dp, EmeraldBlueprint.copy(alpha = 0.6f)),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Objectives & Live Standings", style = MaterialTheme.typography.headlineMedium, color = IceWhite)
                            IconButton(onClick = { showMapDrawer = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close", tint = IceWhite)
                            }
                        }
                        Text("TREASURE CLUES (${hud.cluesFound}/${hud.totalClues})", style = MaterialTheme.typography.labelSmall, color = EmeraldBlueprint)
                        simulation.world.treasures.forEach { t ->
                            val claimed = simulation.isTreasureClaimed(t.id)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = (if (claimed) "✓ " else "★ ") + t.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (claimed) EmeraldBlueprint else IceWhite,
                                )
                                Text(
                                    text = if (claimed) "Claimed" else t.requiresHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (claimed) EmeraldBlueprint else SolarGold,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("LIVE PLAYERS", style = MaterialTheme.typography.labelSmall, color = CoolSilver)
                        roomPlayers.sortedByDescending { it.treasuresCount }.forEach { rp ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(rp.displayName, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
                                Text("${rp.treasuresCount} relics", style = MaterialTheme.typography.labelSmall, color = SolarGold)
                            }
                        }
                    }
                }
            }
        }

        // Pause Menu Overlay
        if (isPaused) {
            Box(
                modifier = Modifier.fillMaxSize().background(SkyObsidian.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.padding(24.dp).widthIn(max = 360.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = TwilightNavy,
                    border = BorderStroke(1.dp, MistBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Paused", style = MaterialTheme.typography.displayMedium, color = IceWhite)
                        Text("WASD move • Space jump • E interact • F live workshop • C auto-run • R rotate ghost", style = MaterialTheme.typography.bodyMedium, color = CoolSilver)
                        Button(
                            onClick = { isPaused = false },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Resume Game")
                        }
                        OutlinedButton(
                            onClick = {
                                isPaused = false
                                onOpenWorkshop(true)
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Open Live Workshop")
                        }
                        OutlinedButton(
                            onClick = onExitToHub,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Text("Return to Hub", color = CoralFlare)
                        }
                    }
                }
            }
        }

        // VICTORY / DEFEAT RESULTS SCREEN
        if (matchResult != null) {
            Box(
                modifier = Modifier.fillMaxSize().background(SkyObsidian.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.padding(24.dp).widthIn(max = 420.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = TwilightNavy,
                    border = BorderStroke(2.dp, if (matchResult.won) SolarGold else CoralFlare),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = if (matchResult.won) SolarGold else CoralFlare,
                            modifier = Modifier.size(56.dp),
                        )
                        Text(
                            text = if (matchResult.won) "VICTORY!" else "EXPEDITION COMPLETE",
                            style = MaterialTheme.typography.displayMedium,
                            color = if (matchResult.won) SolarGold else IceWhite,
                        )
                        Text(
                            text = "Winner: ${matchResult.winnerName} • #${matchResult.placement} Place",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldBlueprint,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            ResultStat("RELICS", "${matchResult.treasuresCollected}", SolarGold)
                            ResultStat("INVENTIONS", "${matchResult.inventionsDeployed}", EmeraldBlueprint)
                            ResultStat("XP GAINED", "+${matchResult.xpEarned}", Color(0xFF56E3D5))
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = onExitToHub,
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("victory_return_hub"),
                            colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                        ) {
                            Text("BACK TO ADVENTURE HUB", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = CoolSilver)
    }
}
