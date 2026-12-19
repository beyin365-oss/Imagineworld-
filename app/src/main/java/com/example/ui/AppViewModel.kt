package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.InventionAiService
import com.example.data.GameRepository
import com.example.engine.GameSimulation
import com.example.engine.SoundEngine
import com.example.model.AppScreen
import com.example.model.DeployedInvention
import com.example.model.GameMode
import com.example.model.GameRoom
import com.example.model.HatStyle
import com.example.model.InventionBlueprint
import com.example.model.LeaderboardEntry
import com.example.model.MatchRecord
import com.example.model.RoomPlayer
import com.example.model.RoomStatus
import com.example.model.RoomVisibility
import com.example.model.SavedInvention
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WorldBiome
import com.example.model.WorldObjectState
import com.example.model.safeBiome
import com.example.model.safeHat
import com.example.model.safeMode
import com.example.model.safeRoomStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MatchResultSummary(
    val won: Boolean,
    val winnerName: String,
    val placement: Int,
    val treasuresCollected: Int,
    val inventionsDeployed: Int,
    val durationSec: Int,
    val xpEarned: Long,
    val mode: GameMode,
    val biome: WorldBiome,
)

class AppViewModel(
    private val uid: String,
    private val repository: GameRepository,
    private val aiService: InventionAiService = InventionAiService(),
) : ViewModel() {

    val soundEngine = SoundEngine()

    private val _screen = MutableStateFlow(AppScreen.HUB)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()
    private val screenStack = ArrayDeque<AppScreen>()

    private val _selectedBiome = MutableStateFlow(WorldBiome.SUNSPIRE)
    val selectedBiome: StateFlow<WorldBiome> = _selectedBiome.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.TREASURE_HUNT)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    val savedInventionsState: StateFlow<UiState<List<SavedInvention>>> =
        repository.observeSavedInventions(uid)
            .map<List<SavedInvention>, UiState<List<SavedInvention>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(UiState.Error((fe ?: error).message ?: "Failed to load saved inventions"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val matchHistoryState: StateFlow<UiState<List<MatchRecord>>> =
        repository.observeMatchHistory(uid)
            .map<List<MatchRecord>, UiState<List<MatchRecord>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(UiState.Error((fe ?: error).message ?: "Failed to load match history"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard()
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(UiState.Error((fe ?: error).message ?: "Failed to load leaderboard"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val publicRoomsState: StateFlow<UiState<List<GameRoom>>> =
        repository.observePublicRooms()
            .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(UiState.Error((fe ?: error).message ?: "Failed to load multiplayer rooms"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    // Active multiplayer room state
    private val _activeRoom = MutableStateFlow<GameRoom?>(null)
    val activeRoom: StateFlow<GameRoom?> = _activeRoom.asStateFlow()

    private val _roomPlayers = MutableStateFlow<List<RoomPlayer>>(emptyList())
    val roomPlayers: StateFlow<List<RoomPlayer>> = _roomPlayers.asStateFlow()

    private val _roomInventions = MutableStateFlow<List<DeployedInvention>>(emptyList())
    val roomInventions: StateFlow<List<DeployedInvention>> = _roomInventions.asStateFlow()

    private val _roomWorldObjects = MutableStateFlow<List<WorldObjectState>>(emptyList())
    val roomWorldObjects: StateFlow<List<WorldObjectState>> = _roomWorldObjects.asStateFlow()

    // Active 3D simulation & match summary
    private val _simulation = MutableStateFlow<GameSimulation?>(null)
    val simulation: StateFlow<GameSimulation?> = _simulation.asStateFlow()

    private val _showWorkshopOverlay = MutableStateFlow(false)
    val showWorkshopOverlay: StateFlow<Boolean> = _showWorkshopOverlay.asStateFlow()

    private val _matchResult = MutableStateFlow<MatchResultSummary?>(null)
    val matchResult: StateFlow<MatchResultSummary?> = _matchResult.asStateFlow()

    // AI Invention Workshop state
    private val _forgeState = MutableStateFlow<UiState<InventionBlueprint>>(UiState.Idle)
    val forgeState: StateFlow<UiState<InventionBlueprint>> = _forgeState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var roomJobs: List<Job> = emptyList()
    private var matchRecordedForRoomId: String? = null
    private var lastPositionSyncMs = 0L

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            repository.ensureProfileInitialized(user?.displayName, user?.email)
                .onSuccess { _profile.value = it }
                .onFailure { _bannerMessage.value = it.message }
        }
        viewModelScope.launch {
            repository.observeProfile(uid)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.e("AppViewModel", "Profile stream error", fe ?: error)
                }
                .collect { p ->
                    if (p != null) _profile.value = p
                }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        soundEngine.muted = next
    }

    fun navigateTo(dest: AppScreen) {
        if (_screen.value != dest) {
            screenStack.addLast(_screen.value)
            _screen.value = dest
        }
    }

    fun navigateBack() {
        when {
            _showWorkshopOverlay.value -> _showWorkshopOverlay.value = false
            _screen.value == AppScreen.GAMEPLAY -> exitGameplayToHub()
            _screen.value == AppScreen.WAITING_ROOM -> leaveActiveRoom()
            screenStack.isNotEmpty() -> _screen.value = screenStack.removeLast()
            else -> _screen.value = AppScreen.HUB
        }
    }

    fun selectBiome(biome: WorldBiome) {
        _selectedBiome.value = biome
    }

    fun selectMode(mode: GameMode) {
        _selectedMode.value = mode
    }

    fun openWorkshopOverlay(open: Boolean) {
        _showWorkshopOverlay.value = open
        _simulation.value?.onInventionPanelOpened(open)
    }

    fun previewBlueprintInWorld(blueprint: InventionBlueprint) {
        val sim = _simulation.value ?: run {
            _bannerMessage.value = "Enter a world first to preview inventions!"
            return
        }
        _showWorkshopOverlay.value = false
        sim.isInventionPanelOpen = false
        sim.startPlacement(blueprint)
    }

    fun cancelPlacementAndReopenPanel() {
        val sim = _simulation.value ?: return
        sim.cancelPlacement()
        _showWorkshopOverlay.value = true
        sim.onInventionPanelOpened(true)
    }

    fun confirmPlacementDeploy() {
        val sim = _simulation.value ?: return
        val preview = sim.placementPreview ?: return
        if (!preview.valid) {
            _bannerMessage.value = preview.statusText
            return
        }
        deployBlueprintAt(preview.blueprint, preview.x, preview.y, preview.z, preview.rotationY)
    }

    fun updateCharacter(displayName: String, colorHex: String, hat: HatStyle) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateCustomization(displayName, colorHex, hat)
                .onSuccess { _bannerMessage.value = "Explorer appearance saved!" }
                .onFailure { _bannerMessage.value = it.message ?: "Could not save profile." }
            _isBusy.value = false
        }
    }

    // --- Quick Play & Multiplayer Room Actions ---

    fun startQuickPlay() {
        val p = _profile.value ?: return
        val mode = _selectedMode.value
        val biome = _selectedBiome.value
        viewModelScope.launch {
            _isBusy.value = true
            val title = when (mode) {
                GameMode.CREATIVE -> "${p.displayName}'s Sandbox"
                GameMode.CHALLENGE -> "${biome.displayName} Trial"
                GameMode.TEAM_EXPEDITION -> "${biome.displayName} Squad"
                GameMode.TREASURE_HUNT -> "${biome.displayName} Hunt"
            }
            val target = when (mode) {
                GameMode.CREATIVE -> 5
                GameMode.CHALLENGE -> 3
                GameMode.TEAM_EXPEDITION -> 4
                GameMode.TREASURE_HUNT -> 3
            }
            repository.createRoom(
                title = title,
                mode = mode,
                biome = biome,
                visibility = RoomVisibility.PUBLIC,
                targetTreasures = target,
                maxPlayers = 4,
                profile = p,
            ).onSuccess { room ->
                attachRoomObservers(room)
                repository.startRoomMatch(room.id).onSuccess {
                    val playing = room.copy(status = RoomStatus.PLAYING.name)
                    _activeRoom.value = playing
                    launchSimulationForRoom(playing)
                }
            }.onFailure {
                _bannerMessage.value = it.message ?: "Failed to create room."
            }
            _isBusy.value = false
        }
    }

    fun createLobbyRoom(title: String, mode: GameMode, biome: WorldBiome, visibility: RoomVisibility, targetTreasures: Int, maxPlayers: Int) {
        val p = _profile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.createRoom(title, mode, biome, visibility, targetTreasures, maxPlayers, p)
                .onSuccess { room ->
                    attachRoomObservers(room)
                    _screen.value = AppScreen.WAITING_ROOM
                }
                .onFailure { _bannerMessage.value = it.message ?: "Failed to create room." }
            _isBusy.value = false
        }
    }

    fun joinLobbyRoom(room: GameRoom) {
        val p = _profile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.joinRoom(room, p)
                .onSuccess { joined ->
                    attachRoomObservers(joined)
                    if (safeRoomStatus(joined.status) == RoomStatus.PLAYING) {
                        launchSimulationForRoom(joined)
                    } else {
                        _screen.value = AppScreen.WAITING_ROOM
                    }
                }
                .onFailure { _bannerMessage.value = it.message ?: "Could not join room." }
            _isBusy.value = false
        }
    }

    fun joinByRoomCode(code: String) {
        val p = _profile.value ?: return
        if (code.trim().length < 4) {
            _bannerMessage.value = "Enter a valid room code."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.joinRoomByCode(code, p)
                .onSuccess { joined ->
                    attachRoomObservers(joined)
                    if (safeRoomStatus(joined.status) == RoomStatus.PLAYING) {
                        launchSimulationForRoom(joined)
                    } else {
                        _screen.value = AppScreen.WAITING_ROOM
                    }
                }
                .onFailure { _bannerMessage.value = it.message ?: "Room code not found." }
            _isBusy.value = false
        }
    }

    fun hostStartMatch() {
        val room = _activeRoom.value ?: return
        if (room.hostId != uid) return
        viewModelScope.launch {
            repository.startRoomMatch(room.id)
                .onFailure { _bannerMessage.value = it.message ?: "Failed to start match." }
        }
    }

    fun leaveActiveRoom() {
        val room = _activeRoom.value
        roomJobs.forEach { it.cancel() }
        roomJobs = emptyList()
        _activeRoom.value = null
        _roomPlayers.value = emptyList()
        _roomInventions.value = emptyList()
        _roomWorldObjects.value = emptyList()
        _simulation.value = null
        _matchResult.value = null
        if (room != null) {
            viewModelScope.launch { repository.leaveRoom(room) }
        }
        _screen.value = AppScreen.HUB
    }

    fun exitGameplayToHub() {
        _showWorkshopOverlay.value = false
        leaveActiveRoom()
    }

    private fun attachRoomObservers(room: GameRoom) {
        roomJobs.forEach { it.cancel() }
        _activeRoom.value = room
        matchRecordedForRoomId = null
        _matchResult.value = null

        val roomJob = viewModelScope.launch {
            repository.observeRoom(room.id)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.e("AppViewModel", "Room stream error", fe ?: error)
                }
                .collect { updated ->
                    if (updated != null) {
                        _activeRoom.value = updated
                        val sim = _simulation.value
                        sim?.applyRemoteClaimedTreasures(updated.claimedTreasureIds)
                        if (safeRoomStatus(updated.status) == RoomStatus.PLAYING && _screen.value == AppScreen.WAITING_ROOM) {
                            launchSimulationForRoom(updated)
                        }
                        if (safeRoomStatus(updated.status) == RoomStatus.FINISHED && matchRecordedForRoomId != updated.id) {
                            handleRoomFinished(updated)
                        }
                    }
                }
        }

        val playersJob = viewModelScope.launch {
            repository.observeRoomPlayers(room)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.e("AppViewModel", "Players stream error", fe ?: error)
                }
                .collect { players ->
                    _roomPlayers.value = players
                    _simulation.value?.let { sim ->
                        sim.remotePlayers = players
                        players.firstOrNull { it.userId == uid }?.let { me ->
                            if (me.slowUntilMs > sim.slowUntilMs) {
                                sim.slowUntilMs = me.slowUntilMs
                                sim.showToast("Slowed by rival decoy pulse!")
                            }
                        }
                    }
                }
        }

        val invJob = viewModelScope.launch {
            repository.observeRoomInventions(room)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.e("AppViewModel", "Inventions stream error", fe ?: error)
                }
                .collect { list ->
                    _roomInventions.value = list
                    _simulation.value?.let { sim ->
                        val localMountedId = sim.mountedInvention?.id
                        sim.deployedInventions = list.map { remote ->
                            if (remote.id == localMountedId) {
                                sim.deployedInventions.firstOrNull { it.id == localMountedId } ?: remote
                            } else remote
                        }
                    }
                }
        }

        val worldObjJob = viewModelScope.launch {
            repository.observeWorldObjects(room)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.e("AppViewModel", "WorldObjects stream error", fe ?: error)
                }
                .collect { objs ->
                    _roomWorldObjects.value = objs
                    _simulation.value?.applyRemoteWorldObjects(objs)
                }
        }

        roomJobs = listOf(roomJob, playersJob, invJob, worldObjJob)
    }

    private fun launchSimulationForRoom(room: GameRoom) {
        val p = _profile.value ?: UserProfile(userId = uid)
        val sim = GameSimulation(
            biome = safeBiome(room.biome),
            mode = safeMode(room.mode),
            targetTreasures = room.targetTreasures.toInt().coerceAtLeast(1),
            localUid = uid,
            localDisplayName = p.displayName,
            localColorHex = p.characterColor,
            localHat = safeHat(p.hatStyle),
            soundEngine = soundEngine,
        )
        sim.remotePlayers = _roomPlayers.value
        sim.deployedInventions = _roomInventions.value
        sim.applyRemoteClaimedTreasures(room.claimedTreasureIds)
        sim.applyRemoteWorldObjects(_roomWorldObjects.value)

        sim.onTreasureClaimed = { treasureId, localCount, teamCount ->
            val currentRoom = _activeRoom.value
            if (currentRoom != null) {
                val mode = safeMode(currentRoom.mode)
                val reachedGoal = when (mode) {
                    GameMode.CREATIVE -> false
                    GameMode.TEAM_EXPEDITION -> teamCount >= currentRoom.targetTreasures.toInt()
                    else -> localCount >= currentRoom.targetTreasures.toInt()
                }
                viewModelScope.launch {
                    repository.claimTreasure(
                        room = currentRoom,
                        treasureId = treasureId,
                        newTeamScore = teamCount,
                        finishWinnerName = if (reachedGoal) p.displayName else null,
                    )
                }
            }
        }

        sim.onBoulderUpdated = { boulderId, x, y, z, progress ->
            val currentRoom = _activeRoom.value
            if (currentRoom != null) {
                viewModelScope.launch {
                    repository.syncWorldObject(currentRoom, boulderId, "BOULDER", x, y, z, progress)
                }
            }
        }

        sim.onRivalSlowed = { rivalUid, slowUntilMs ->
            val currentRoom = _activeRoom.value
            if (currentRoom != null) {
                viewModelScope.launch {
                    repository.slowRivalPlayer(currentRoom.id, rivalUid, slowUntilMs)
                }
            }
        }

        _simulation.value = sim
        _screen.value = AppScreen.GAMEPLAY
    }

    fun syncPlayerTick() {
        val sim = _simulation.value ?: return
        val room = _activeRoom.value ?: return
        val p = _profile.value ?: return
        val now = System.currentTimeMillis()
        if (now - lastPositionSyncMs < 260L) return
        lastPositionSyncMs = now
        viewModelScope.launch {
            repository.upsertMyPlayerInRoom(
                room = room,
                profile = p,
                x = sim.px,
                y = sim.py,
                z = sim.pz,
                rotationY = sim.yawDeg,
                animState = sim.animState,
                activeInventionName = sim.mountedInvention?.name.orEmpty(),
                energy = sim.energy,
                treasuresCount = sim.localTreasuresClaimed,
            )
        }
    }

    private fun handleRoomFinished(room: GameRoom) {
        matchRecordedForRoomId = room.id
        val sim = _simulation.value
        sim?.matchFinished = true
        val mode = safeMode(room.mode)
        val biome = safeBiome(room.biome)
        val won = room.winnerUid == uid || mode == GameMode.TEAM_EXPEDITION
        if (won) soundEngine.playVictory()

        val ranked = _roomPlayers.value.sortedByDescending { it.treasuresCount }
        val placement = (ranked.indexOfFirst { it.userId == uid } + 1).takeIf { it > 0 } ?: 1
        val treasures = sim?.localTreasuresClaimed ?: 0
        val inventions = sim?.inventionsDeployedCount ?: 0
        val duration = sim?.elapsedSecFloat?.toInt() ?: 1

        val p = _profile.value
        viewModelScope.launch {
            val xp = if (p != null) {
                repository.recordMatchResult(
                    profile = p,
                    roomId = room.id,
                    mode = mode,
                    biome = biome,
                    placement = placement,
                    treasuresCollected = treasures,
                    inventionsDeployed = inventions,
                    won = won,
                    durationSec = duration,
                ).getOrDefault(60L)
            } else 60L

            _matchResult.value = MatchResultSummary(
                won = won,
                winnerName = room.winnerName.ifBlank { p?.displayName ?: "Explorer" },
                placement = placement,
                treasuresCollected = treasures,
                inventionsDeployed = inventions,
                durationSec = duration,
                xpEarned = xp,
                mode = mode,
                biome = biome,
            )
        }
    }

    // --- AI Invention Workshop ---

    fun forgeInvention(prompt: String) {
        if (prompt.isBlank()) {
            _forgeState.value = UiState.Error("Describe what you want to invent first!")
            return
        }
        viewModelScope.launch {
            _forgeState.value = UiState.Loading
            val res = aiService.generateBlueprint(prompt) { partial ->
                _forgeState.value = UiState.Streaming("Synthesizing 3D parts (${partial.length} bytes)...")
            }
            res.onSuccess { bp ->
                soundEngine.playForge()
                _forgeState.value = UiState.Success(bp)
            }.onFailure { err ->
                _forgeState.value = UiState.Error(err.localizedMessage ?: "Failed to forge invention.")
            }
        }
    }

    fun resetForge() {
        _forgeState.value = UiState.Idle
    }

    fun saveBlueprintToLibrary(blueprint: InventionBlueprint) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveBlueprint(blueprint, _profile.value)
                .onSuccess { _bannerMessage.value = "Saved ${blueprint.name} to Blueprints!" }
                .onFailure { _bannerMessage.value = it.message ?: "Failed to save blueprint." }
            _isBusy.value = false
        }
    }

    fun deleteBlueprint(id: String) {
        viewModelScope.launch {
            repository.deleteSavedInvention(id)
                .onFailure { _bannerMessage.value = it.message ?: "Could not delete blueprint." }
        }
    }

    fun deployBlueprintInGame(blueprint: InventionBlueprint) {
        val sim = _simulation.value ?: run {
            _bannerMessage.value = "Enter a world first to deploy inventions!"
            return
        }
        val (tx, ty, tz) = sim.computeDeployCoords(blueprint)
        deployBlueprintAt(blueprint, tx, ty, tz, sim.yawDeg)
    }

    private fun deployBlueprintAt(
        blueprint: InventionBlueprint,
        tx: Float,
        ty: Float,
        tz: Float,
        rotationY: Float,
    ) {
        val sim = _simulation.value ?: return
        val room = _activeRoom.value ?: return
        val p = _profile.value ?: return
        if (!sim.isCreative && sim.scrap < blueprint.scrapCost.coerceAtMost(40)) {
            _bannerMessage.value = "Not enough Scrap! Explore clues or treasures to earn more."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.deployInventionToRoom(
                room = room,
                ownerName = p.displayName,
                blueprint = blueprint,
                x = tx,
                y = ty,
                z = tz,
                rotationY = rotationY,
            ).onSuccess { deployed ->
                sim.registerDeployedInvention(deployed)
                _showWorkshopOverlay.value = false
                sim.isInventionPanelOpen = false
            }.onFailure {
                _bannerMessage.value = it.message ?: "Could not deploy invention."
            }
            _isBusy.value = false
        }
    }
}
