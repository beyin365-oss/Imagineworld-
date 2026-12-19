package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CHARACTER_COLORS
import com.example.model.GameMode
import com.example.model.GameRoom
import com.example.model.HatStyle
import com.example.model.RoomPlayer
import com.example.model.RoomVisibility
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WorldBiome
import com.example.model.safeBiome
import com.example.model.safeHat
import com.example.model.safeMode
import com.example.ui.components.CharacterPreviewBadge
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

@Composable
fun ScreenTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = IceWhite)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = IceWhite)
    }
}

@Composable
fun LobbyScreen(
    roomsState: UiState<List<GameRoom>>,
    selectedBiome: WorldBiome,
    selectedMode: GameMode,
    isBusy: Boolean,
    onBack: () -> Unit,
    onCreateRoom: (String, GameMode, WorldBiome, RoomVisibility, Int, Int) -> Unit,
    onJoinRoom: (GameRoom) -> Unit,
    onJoinByCode: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    var roomCodeInput by remember { mutableStateOf("") }
    var newRoomTitle by remember { mutableStateOf("${selectedBiome.displayName} Match") }
    var showCreateForm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize().background(SkyObsidian).systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            ScreenTopBar("Multiplayer Lobby", onBack)

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Join by Code row
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SurfaceSlate,
                        border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.45f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("JOIN BY CODE", style = MaterialTheme.typography.labelMedium, color = EmeraldBlueprint)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { roomCodeInput = it.uppercase().take(8) },
                                    placeholder = { Text("e.g. IMAG42") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { onJoinByCode(roomCodeInput) },
                                    enabled = !isBusy && roomCodeInput.length >= 4,
                                    modifier = Modifier.height(52.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldBlueprint, contentColor = SkyObsidian),
                                ) {
                                    Text("JOIN", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                // Create Room toggle & inline form
                item {
                    if (!showCreateForm) {
                        Button(
                            onClick = { showCreateForm = true },
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("create_room_toggle"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("CREATE NEW ROOM", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        var createMode by remember { mutableStateOf(selectedMode) }
                        var createBiome by remember { mutableStateOf(selectedBiome) }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = TwilightNavy,
                            border = BorderStroke(1.dp, SolarGold.copy(alpha = 0.6f)),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("HOST A SESSION", style = MaterialTheme.typography.labelMedium, color = SolarGold)
                                OutlinedTextField(
                                    value = newRoomTitle,
                                    onValueChange = { newRoomTitle = it.take(40) },
                                    label = { Text("Room Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(GameMode.entries) { m ->
                                        val sel = m == createMode
                                        Surface(
                                            modifier = Modifier.clickable { createMode = m },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) EmeraldBlueprint.copy(alpha = 0.22f) else SurfaceSlate,
                                            border = BorderStroke(1.dp, if (sel) EmeraldBlueprint else MistBorder),
                                        ) {
                                            Text(m.label, style = MaterialTheme.typography.labelSmall, color = IceWhite, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                                        }
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(WorldBiome.entries) { b ->
                                        val sel = b == createBiome
                                        Surface(
                                            modifier = Modifier.clickable { createBiome = b },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) SolarGold.copy(alpha = 0.22f) else SurfaceSlate,
                                            border = BorderStroke(1.dp, if (sel) SolarGold else MistBorder),
                                        ) {
                                            Text(b.displayName, style = MaterialTheme.typography.labelSmall, color = IceWhite, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { showCreateForm = false }, modifier = Modifier.weight(1f)) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            onCreateRoom(newRoomTitle, createMode, createBiome, RoomVisibility.PUBLIC, 3, 4)
                                            showCreateForm = false
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                                    ) {
                                        Text("Launch Lobby")
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Public Rooms
                item {
                    Text("ACTIVE PUBLIC ROOMS", style = MaterialTheme.typography.labelMedium, color = CoolSilver)
                }

                when (roomsState) {
                    is UiState.Loading, UiState.Idle, is UiState.Streaming -> {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = EmeraldBlueprint)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(roomsState.message, color = CoralFlare, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is UiState.Success -> {
                        val rooms = roomsState.data
                        if (rooms.isEmpty()) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = SurfaceSlate,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(Icons.Filled.Groups, contentDescription = null, tint = EmeraldBlueprint, modifier = Modifier.size(38.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("No public rooms yet", style = MaterialTheme.typography.titleMedium, color = IceWhite)
                                        Text("Create a room above to invite other explorers!", style = MaterialTheme.typography.bodyMedium, color = CoolSilver)
                                    }
                                }
                            }
                        } else {
                            items(rooms, key = { it.id }) { room ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(18.dp),
                                    color = SurfaceSlate,
                                    border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.5f)),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(room.title, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                                            Text(
                                                text = "${safeBiome(room.biome).displayName} • ${safeMode(room.mode).label}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = CoolSilver,
                                            )
                                            Text(
                                                text = "CODE: ${room.roomCode} • ${room.memberUids.size}/${room.maxPlayers} players • ${room.status}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SolarGold,
                                            )
                                        }
                                        Button(
                                            onClick = { onJoinRoom(room) },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBlueprint, contentColor = SkyObsidian),
                                        ) {
                                            Text("Join")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WaitingRoomScreen(
    room: GameRoom,
    players: List<RoomPlayer>,
    currentUid: String,
    onStartMatch: () -> Unit,
    onLeave: () -> Unit,
) {
    BackHandler(onBack = onLeave)
    val isHost = room.hostId == currentUid
    Box(
        modifier = Modifier.fillMaxSize().background(SkyObsidian).systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ScreenTopBar(room.title, onLeave)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = TwilightNavy,
                border = BorderStroke(1.dp, SolarGold.copy(alpha = 0.55f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("ROOM CODE", style = MaterialTheme.typography.labelSmall, color = CoolSilver)
                    Text(room.roomCode, style = MaterialTheme.typography.displayMedium, color = SolarGold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "${safeBiome(room.biome).displayName} • ${safeMode(room.mode).label} • First to ${room.targetTreasures} relics",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceWhite,
                    )
                }
            }

            Text("EXPLORERS IN LOBBY (${players.size}/${room.maxPlayers})", style = MaterialTheme.typography.labelMedium, color = CoolSilver)

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(players, key = { it.userId }) { p ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceSlate,
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CharacterPreviewBadge(p.characterColor, safeHat(p.hatStyle), size = 48.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.displayName, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                                Text(
                                    if (p.userId == room.hostId) "Room Host" else "Ready to explore",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (p.userId == room.hostId) SolarGold else EmeraldBlueprint,
                                )
                            }
                        }
                    }
                }
            }

            if (isHost) {
                Button(
                    onClick = onStartMatch,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("START ADVENTURE", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceSlate,
                ) {
                    Text(
                        "Waiting for host to launch the 3D world...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = CoolSilver,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun WorldSelectScreen(
    profile: UserProfile?,
    selectedBiome: WorldBiome,
    onSelect: (WorldBiome) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val playerLevel = (profile?.level ?: 1L).toInt()
    Box(
        modifier = Modifier.fillMaxSize().background(SkyObsidian).systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            ScreenTopBar("Select 3D World", onBack)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(WorldBiome.entries) { biome ->
                    val unlocked = playerLevel >= biome.unlockLevel || biome.name in (profile?.unlockedBiomes ?: emptyList())
                    val isSelected = biome == selectedBiome
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) SolarGold else MistBorder.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(22.dp),
                            )
                            .clickable(enabled = unlocked) {
                                onSelect(biome)
                                onBack()
                            },
                    ) {
                        Image(
                            painter = painterResource(id = biomeImageRes(biome)),
                            contentDescription = biome.displayName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Box(
                            modifier = Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(Color.Transparent, SkyObsidian.copy(alpha = 0.88f)))
                            )
                        )
                        if (isSelected) {
                            Surface(
                                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                                shape = RoundedCornerShape(999.dp),
                                color = SolarGold,
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = SkyObsidian, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("SELECTED", style = MaterialTheme.typography.labelSmall, color = SkyObsidian)
                                }
                            }
                        } else if (!unlocked) {
                            Surface(
                                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                                shape = RoundedCornerShape(999.dp),
                                color = SkyObsidian.copy(alpha = 0.8f),
                            ) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = CoralFlare, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("LVL ${biome.unlockLevel}", style = MaterialTheme.typography.labelSmall, color = CoralFlare)
                                }
                            }
                        }
                        Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                            Text(biome.displayName, style = MaterialTheme.typography.headlineMedium, color = IceWhite)
                            Text(biome.subtitle, style = MaterialTheme.typography.bodyMedium, color = CoolSilver)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterSelectScreen(
    profile: UserProfile?,
    isBusy: Boolean,
    onSave: (String, String, HatStyle) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "Explorer") }
    var colorHex by remember(profile?.characterColor) { mutableStateOf(profile?.characterColor ?: "#2EC4B6") }
    var hat by remember(profile?.hatStyle) { mutableStateOf(safeHat(profile?.hatStyle)) }
    val level = (profile?.level ?: 1L).toInt()

    Box(
        modifier = Modifier.fillMaxSize().background(SkyObsidian).systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 640.dp)) {
            ScreenTopBar("Explorer Customization", onBack)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item {
                    CharacterPreviewBadge(colorHex = colorHex, hatStyle = hat, size = 136.dp)
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(28) },
                        label = { Text("Explorer Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("OUTFIT COLOR", style = MaterialTheme.typography.labelMedium, color = CoolSilver)
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(CHARACTER_COLORS) { (hex, label) ->
                                val selected = hex.equals(colorHex, ignoreCase = true)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(parseComposeColor(hex))
                                            .border(if (selected) 3.dp else 1.dp, if (selected) IceWhite else Color.Transparent, CircleShape)
                                            .clickable { colorHex = hex },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = SkyObsidian)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = CoolSilver)
                                }
                            }
                        }
                    }
                }
                item {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("HEADGEAR", style = MaterialTheme.typography.labelMedium, color = CoolSilver)
                        HatStyle.entries.forEach { h ->
                            val unlocked = level >= h.unlockLevel || h.name in (profile?.unlockedHats ?: emptyList())
                            val selected = h == hat
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = unlocked) { hat = h },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) EmeraldBlueprint.copy(alpha = 0.2f) else SurfaceSlate,
                                border = BorderStroke(1.dp, if (selected) EmeraldBlueprint else MistBorder.copy(alpha = 0.45f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(h.displayName, style = MaterialTheme.typography.titleMedium, color = if (unlocked) IceWhite else CoolSilver)
                                    if (!unlocked) {
                                        Text("Unlock at LVL ${h.unlockLevel}", style = MaterialTheme.typography.labelSmall, color = CoralFlare)
                                    } else if (selected) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = EmeraldBlueprint)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = { onSave(name, colorHex, hat) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                    ) {
                        Text("SAVE APPEARANCE", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
