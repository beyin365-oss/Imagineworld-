package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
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
import com.example.model.UserProfile
import com.example.model.WorldBiome
import com.example.model.WorldObjectState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

class GameRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val initializedLeaderboardUids = ConcurrentHashMap.newKeySet<String>()
    private val initializedPlayerDocs = ConcurrentHashMap.newKeySet<String>()
    private val initializedWorldObjects = ConcurrentHashMap.newKeySet<String>()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun safeDisplayName(raw: String, maxLen: Int): String =
        raw.trim().take(maxLen).ifBlank { "Explorer" }

    private fun safeDouble(value: Float, min: Double, max: Double, fallback: Double = 0.0): Double {
        val d = value.toDouble()
        return if (d.isFinite()) d.coerceIn(min, max) else fallback
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    // --- Profile & Leaderboard ---

    suspend fun ensureProfileInitialized(displayNameFallback: String?, email: String?): Result<UserProfile> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    syncPublicLeaderboard(existing)
                    return Result.success(existing)
                }
            }
            val safeName = (displayNameFallback ?: email?.substringBefore("@") ?: "Explorer")
                .trim().take(28).ifBlank { "Explorer" }
            val profilePayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "displayName" to safeName,
                "email" to email?.take(150),
                "characterColor" to "#2EC4B6",
                "hatStyle" to HatStyle.EXPLORER.name,
                "xp" to 0L,
                "level" to 1L,
                "treasuresFound" to 0L,
                "matchesPlayed" to 0L,
                "matchesWon" to 0L,
                "inventionsCreated" to 0L,
                "unlockedBiomes" to listOf(WorldBiome.SUNSPIRE.name, WorldBiome.AMBER_CANYON.name),
                "unlockedHats" to listOf(HatStyle.EXPLORER.name, HatStyle.AVIATOR.name),
                "achievements" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            userRef.set(profilePayload).await()
            val fresh = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(userId = uid, displayName = safeName)
            syncPublicLeaderboard(fresh)
            Result.success(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateCustomization(displayName: String, colorHex: String, hat: HatStyle): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanName = displayName.trim().take(30).ifBlank { "Explorer" }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "characterColor" to colorHex,
                    "hatStyle" to hat.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val lbRef = db.collection("leaderboard").document(uid)
            val needsCheck = uid !in initializedLeaderboardUids
            val lbExists = if (needsCheck) lbRef.get().await().exists() else true
            if (lbExists) {
                try {
                    lbRef.update(
                        mapOf(
                            "displayName" to cleanName,
                            "characterColor" to colorHex,
                            "hatStyle" to hat.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    initializedLeaderboardUids.add(uid)
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        initializedLeaderboardUids.remove(uid)
                    } else {
                        throw e
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncPublicLeaderboard(profile: UserProfile) {
        val uid = auth.currentUser?.uid ?: return
        val lbRef = db.collection("leaderboard").document(uid)
        val safeName = safeDisplayName(profile.displayName, 36)
        val updatePayload = mapOf(
            "publicVisible" to true,
            "displayName" to safeName,
            "characterColor" to profile.characterColor,
            "hatStyle" to profile.hatStyle,
            "xp" to profile.xp,
            "level" to profile.level,
            "treasuresFound" to profile.treasuresFound,
            "matchesWon" to profile.matchesWon,
            "inventionsCreated" to profile.inventionsCreated,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val createPayload = updatePayload + mapOf(
            "userId" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        var op = OperationType.WRITE
        try {
            if (uid in initializedLeaderboardUids) {
                op = OperationType.UPDATE
                try {
                    lbRef.update(updatePayload).await()
                    return
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                    initializedLeaderboardUids.remove(uid)
                }
            }
            op = OperationType.GET
            val existing = lbRef.get().await()
            if (existing.exists()) {
                op = OperationType.UPDATE
                lbRef.update(updatePayload).await()
            } else {
                op = OperationType.CREATE
                lbRef.set(createPayload).await()
            }
            initializedLeaderboardUids.add(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, "leaderboard/$uid")
        }
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicVisible", true)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.xp }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Saved AI Inventions Library ---

    fun observeSavedInventions(uid: String): Flow<List<SavedInvention>> = flow {
        val path = "users/$uid/inventions"
        emitAll(
            db.collection("users").document(uid).collection("inventions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedInvention::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveBlueprint(blueprint: InventionBlueprint, currentProfile: UserProfile?): Result<SavedInvention> {
        var docPath = "users/unauthenticated/inventions"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("inventions").document()
            docPath = ref.path
            val partsList = blueprint.parts.take(16).map { it.toMap() }
            val payload = mapOf(
                "userId" to uid,
                "name" to blueprint.name.take(48),
                "prompt" to blueprint.prompt.take(400),
                "category" to blueprint.category.name,
                "feasible" to blueprint.feasible,
                "feasibilityNote" to blueprint.feasibilityNote.take(240),
                "primaryColorHex" to blueprint.primaryColorHex,
                "accentColorHex" to blueprint.accentColorHex,
                "parts" to partsList,
                "speedBonus" to blueprint.speedBonus.toDouble(),
                "liftPower" to blueprint.liftPower.toDouble(),
                "carryCapacity" to blueprint.carryCapacity.toLong(),
                "bridgeSpan" to blueprint.bridgeSpan.toDouble(),
                "pushForce" to blueprint.pushForce.toDouble(),
                "distractRadius" to blueprint.distractRadius.toDouble(),
                "energyCost" to blueprint.energyCost.toLong(),
                "scrapCost" to blueprint.scrapCost.toLong(),
                "durability" to blueprint.durability.toLong(),
                "weight" to blueprint.weight.toDouble(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()

            // Increment invention stats + achievements
            if (currentProfile != null) {
                val newCount = currentProfile.inventionsCreated + 1
                val newAchievements = currentProfile.achievements.toMutableSet()
                newAchievements.add("FIRST_INVENTION")
                if (newCount >= 5) newAchievements.add("MASTER_INVENTOR")
                val newXp = currentProfile.xp + 25L
                val newLevel = 1L + (newXp / 200L)
                val unlockedBiomes = currentProfile.unlockedBiomes.toMutableSet()
                if (newLevel >= 2L) {
                    unlockedBiomes.add(WorldBiome.AURORA_PEAKS.name)
                    newAchievements.add("AURORA_EXPLORER")
                }
                val unlockedHats = currentProfile.unlockedHats.toMutableSet()
                HatStyle.entries.filter { newLevel >= it.unlockLevel }.forEach { unlockedHats.add(it.name) }

                db.collection("users").document(uid).update(
                    mapOf(
                        "inventionsCreated" to newCount,
                        "xp" to newXp,
                        "level" to newLevel,
                        "unlockedBiomes" to unlockedBiomes.toList(),
                        "unlockedHats" to unlockedHats.toList(),
                        "achievements" to newAchievements.toList(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                syncPublicLeaderboard(
                    currentProfile.copy(
                        inventionsCreated = newCount,
                        xp = newXp,
                        level = newLevel,
                    )
                )
            }

            val saved = ref.get().await()
                .toObject(SavedInvention::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: SavedInvention(id = ref.id, userId = uid, name = blueprint.name)
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedInvention(inventionId: String): Result<Unit> {
        var docPath = "users/unauthenticated/inventions/$inventionId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/inventions/$inventionId"
            db.document(docPath).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Match History & Progression ---

    fun observeMatchHistory(uid: String): Flow<List<MatchRecord>> = flow {
        val path = "users/$uid/matches"
        emitAll(
            db.collection("users").document(uid).collection("matches")
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordMatchResult(
        profile: UserProfile,
        roomId: String,
        mode: GameMode,
        biome: WorldBiome,
        placement: Int,
        treasuresCollected: Int,
        inventionsDeployed: Int,
        won: Boolean,
        durationSec: Int,
    ): Result<Long> {
        var docPath = "users/unauthenticated/matches"
        return try {
            val uid = requireUserId()
            val matchRef = db.collection("users").document(uid).collection("matches").document()
            docPath = matchRef.path
            val xpEarned = (if (won) 120L else 45L) +
                (treasuresCollected * 35L) +
                (inventionsDeployed * 15L) +
                (if (mode == GameMode.TEAM_EXPEDITION) 30L else 0L)

            matchRef.set(
                mapOf(
                    "userId" to uid,
                    "roomId" to roomId,
                    "mode" to mode.name,
                    "biome" to biome.name,
                    "placement" to placement.coerceIn(1, 16).toLong(),
                    "treasuresCollected" to treasuresCollected.toLong(),
                    "inventionsDeployed" to inventionsDeployed.toLong(),
                    "xpEarned" to xpEarned,
                    "won" to won,
                    "durationSec" to durationSec.coerceAtLeast(1).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val newXp = profile.xp + xpEarned
            val newLevel = 1L + (newXp / 200L)
            val newTreasures = profile.treasuresFound + treasuresCollected
            val newMatches = profile.matchesPlayed + 1
            val newWins = profile.matchesWon + (if (won) 1 else 0)
            val achievements = profile.achievements.toMutableSet()
            if (newTreasures >= 1) achievements.add("FIRST_TREASURE")
            if (newWins >= 1) achievements.add("FIRST_WIN")
            if (mode == GameMode.TEAM_EXPEDITION) achievements.add("TEAM_PLAYER")
            if (newLevel >= 2L) achievements.add("AURORA_EXPLORER")

            val biomes = profile.unlockedBiomes.toMutableSet()
            if (newLevel >= 2L) biomes.add(WorldBiome.AURORA_PEAKS.name)

            val hats = profile.unlockedHats.toMutableSet()
            HatStyle.entries.filter { newLevel >= it.unlockLevel }.forEach { hats.add(it.name) }

            db.collection("users").document(uid).update(
                mapOf(
                    "xp" to newXp,
                    "level" to newLevel,
                    "treasuresFound" to newTreasures,
                    "matchesPlayed" to newMatches,
                    "matchesWon" to newWins,
                    "unlockedBiomes" to biomes.toList(),
                    "unlockedHats" to hats.toList(),
                    "achievements" to achievements.toList(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            syncPublicLeaderboard(
                profile.copy(
                    xp = newXp,
                    level = newLevel,
                    treasuresFound = newTreasures,
                    matchesWon = newWins,
                )
            )
            Result.success(xpEarned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Real-Time Multiplayer Rooms ---

    fun observePublicRooms(): Flow<List<GameRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", RoomVisibility.PUBLIC.name)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status != RoomStatus.FINISHED.name }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<GameRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snap -> snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        title: String,
        mode: GameMode,
        biome: WorldBiome,
        visibility: RoomVisibility,
        targetTreasures: Int,
        maxPlayers: Int,
        profile: UserProfile,
    ): Result<GameRoom> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document()
            docPath = ref.path
            val roomCode = generateRoomCode()
            val cleanTitle = title.trim().take(44).ifBlank { "${biome.displayName} Hunt" }
            val payload = mapOf(
                "hostId" to uid,
                "roomCode" to roomCode,
                "title" to cleanTitle,
                "mode" to mode.name,
                "biome" to biome.name,
                "visibility" to visibility.name,
                "status" to RoomStatus.WAITING.name,
                "targetTreasures" to targetTreasures.coerceIn(1, 8).toLong(),
                "maxPlayers" to maxPlayers.coerceIn(1, 8).toLong(),
                "memberUids" to listOf(uid),
                "claimedTreasureIds" to emptyList<String>(),
                "teamScore" to 0L,
                "winnerUid" to "",
                "winnerName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            val room = GameRoom(
                id = ref.id,
                hostId = uid,
                roomCode = roomCode,
                title = cleanTitle,
                mode = mode.name,
                biome = biome.name,
                visibility = visibility.name,
                status = RoomStatus.WAITING.name,
                targetTreasures = targetTreasures.coerceIn(1, 8).toLong(),
                maxPlayers = maxPlayers.coerceIn(1, 8).toLong(),
                memberUids = listOf(uid),
            )
            upsertMyPlayerInRoom(room, profile, 0f, 1f, 24f, 0f, "IDLE", "", 100f, 0, forceCreate = true)
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(room: GameRoom, profile: UserProfile): Result<GameRoom> {
        val docPath = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val updatedMembers = if (uid in room.memberUids) room.memberUids else (room.memberUids + uid).distinct()
            if (uid !in room.memberUids) {
                db.collection("rooms").document(room.id).update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            val updatedRoom = room.copy(memberUids = updatedMembers)
            upsertMyPlayerInRoom(updatedRoom, profile, 0f, 1f, 24f, 0f, "IDLE", "", 100f, 0)
            Result.success(updatedRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(code: String, profile: UserProfile): Result<GameRoom> {
        val clean = code.trim().uppercase()
        return try {
            requireUserId()
            val snap = db.collection("rooms")
                .whereEqualTo("visibility", RoomVisibility.PUBLIC.name)
                .whereEqualTo("roomCode", clean)
                .limit(1)
                .get()
                .await()
            val room = snap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull()
                ?: return Result.failure(IllegalArgumentException("No active public room found with code $clean."))
            joinRoom(room, profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "rooms")
            Result.failure(e)
        }
    }

    suspend fun startRoomMatch(roomId: String): Result<Unit> {
        val docPath = "rooms/$roomId"
        return try {
            requireUserId()
            db.document(docPath).update(
                mapOf(
                    "status" to RoomStatus.PLAYING.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimTreasure(
        room: GameRoom,
        treasureId: String,
        newTeamScore: Int,
        finishWinnerName: String? = null,
    ): Result<Unit> {
        val docPath = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            val updatedClaimed = (room.claimedTreasureIds + treasureId).distinct().take(20)
            val updates = if (finishWinnerName != null) {
                mapOf(
                    "status" to RoomStatus.FINISHED.name,
                    "winnerUid" to uid,
                    "winnerName" to finishWinnerName.take(40),
                    "claimedTreasureIds" to updatedClaimed,
                    "teamScore" to newTeamScore.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            } else {
                mapOf(
                    "claimedTreasureIds" to updatedClaimed,
                    "teamScore" to newTeamScore.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            db.document(docPath).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(room: GameRoom): Result<Unit> {
        val docPath = "rooms/${room.id}"
        return try {
            val uid = requireUserId()
            if (room.status != RoomStatus.FINISHED.name && uid in room.memberUids) {
                val remaining = room.memberUids.filterNot { it == uid }
                db.document(docPath).update(
                    mapOf(
                        "memberUids" to remaining,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Real-Time Room Players, Inventions & World Objects ---

    fun observeRoomPlayers(room: GameRoom): Flow<List<RoomPlayer>> = flow {
        val uid = requireUserId()
        val path = "rooms/${room.id}/players"
        val query: Query = if (room.visibility == RoomVisibility.PUBLIC.name) {
            db.collection(path).whereEqualTo("visibility", RoomVisibility.PUBLIC.name)
        } else {
            db.collection(path).whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(RoomPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun upsertMyPlayerInRoom(
        room: GameRoom,
        profile: UserProfile,
        x: Float,
        y: Float,
        z: Float,
        rotationY: Float,
        animState: String,
        activeInventionName: String,
        energy: Float,
        treasuresCount: Int,
        forceCreate: Boolean = false,
    ): Result<Unit> {
        var docPath = "rooms/${room.id}/players/unauthenticated"
        var op = OperationType.WRITE
        return try {
            val uid = requireUserId()
            docPath = "rooms/${room.id}/players/$uid"
            val docRef = db.document(docPath)
            val clampedX = safeDouble(x, -190.0, 190.0, 0.0)
            val clampedY = safeDouble(y, -40.0, 140.0, 1.0)
            val clampedZ = safeDouble(z, -190.0, 190.0, 0.0)
            val rawRot = if (rotationY.isFinite()) rotationY else 0f
            val clampedRot = (((rawRot % 360f) + 360f) % 360f).toDouble()
            val safeMembers = if (uid in room.memberUids) room.memberUids.take(8) else (room.memberUids.take(7) + uid)
            val safeName = safeDisplayName(profile.displayName, 38)
            val safeEnergy = safeDouble(energy, 0.0, 200.0, 100.0)

            val updatePayload = mapOf(
                "displayName" to safeName,
                "characterColor" to profile.characterColor,
                "hatStyle" to profile.hatStyle,
                "x" to clampedX,
                "y" to clampedY,
                "z" to clampedZ,
                "rotationY" to clampedRot,
                "animState" to animState.take(20),
                "activeInventionName" to activeInventionName.take(44),
                "energy" to safeEnergy,
                "treasuresCount" to treasuresCount.toLong().coerceIn(0L, 50L),
                "memberUids" to safeMembers,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val createPayload = updatePayload + mapOf(
                "userId" to uid,
                "roomId" to room.id,
                "slowUntilMs" to 0L,
                "visibility" to room.visibility,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            if (forceCreate) {
                op = OperationType.CREATE
                docRef.set(createPayload).await()
                initializedPlayerDocs.add(docPath)
                return Result.success(Unit)
            }

            if (docPath in initializedPlayerDocs) {
                op = OperationType.UPDATE
                try {
                    docRef.update(updatePayload).await()
                    return Result.success(Unit)
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                    initializedPlayerDocs.remove(docPath)
                }
            }

            op = OperationType.GET
            val snap = docRef.get().await()
            if (snap.exists()) {
                op = OperationType.UPDATE
                docRef.update(updatePayload).await()
            } else {
                op = OperationType.CREATE
                docRef.set(createPayload).await()
            }
            initializedPlayerDocs.add(docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }

    suspend fun slowRivalPlayer(roomId: String, rivalUid: String, slowUntilMs: Long): Result<Unit> {
        val docPath = "rooms/$roomId/players/$rivalUid"
        return try {
            requireUserId()
            db.document(docPath).update(
                mapOf(
                    "slowUntilMs" to slowUntilMs,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeRoomInventions(room: GameRoom): Flow<List<DeployedInvention>> = flow {
        val uid = requireUserId()
        val path = "rooms/${room.id}/inventions"
        val query: Query = if (room.visibility == RoomVisibility.PUBLIC.name) {
            db.collection(path).whereEqualTo("visibility", RoomVisibility.PUBLIC.name)
        } else {
            db.collection(path).whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(DeployedInvention::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun deployInventionToRoom(
        room: GameRoom,
        ownerName: String,
        blueprint: InventionBlueprint,
        x: Float,
        y: Float,
        z: Float,
        rotationY: Float,
    ): Result<DeployedInvention> {
        var docPath = "rooms/${room.id}/inventions"
        return try {
            val uid = requireUserId()
            val ref = db.collection(docPath).document()
            docPath = ref.path
            val payload = mapOf(
                "ownerId" to uid,
                "ownerName" to ownerName.take(38),
                "roomId" to room.id,
                "name" to blueprint.name.take(46),
                "category" to blueprint.category.name,
                "x" to x.toDouble().coerceIn(-190.0, 190.0),
                "y" to y.toDouble().coerceIn(-40.0, 140.0),
                "z" to z.toDouble().coerceIn(-190.0, 190.0),
                "rotationY" to (((rotationY % 360f) + 360f) % 360f).toDouble(),
                "scale" to 1.0,
                "primaryColorHex" to blueprint.primaryColorHex,
                "accentColorHex" to blueprint.accentColorHex,
                "parts" to blueprint.parts.take(16).map { it.toMap() },
                "speedBonus" to blueprint.speedBonus.toDouble(),
                "liftPower" to blueprint.liftPower.toDouble(),
                "carryCapacity" to blueprint.carryCapacity.toLong(),
                "bridgeSpan" to blueprint.bridgeSpan.toDouble(),
                "pushForce" to blueprint.pushForce.toDouble(),
                "distractRadius" to blueprint.distractRadius.toDouble(),
                "energyCost" to blueprint.energyCost.toLong(),
                "durability" to blueprint.durability.toLong(),
                "active" to true,
                "visibility" to room.visibility,
                "memberUids" to room.memberUids.take(8),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            val deployed = DeployedInvention(
                id = ref.id,
                ownerId = uid,
                ownerName = ownerName,
                roomId = room.id,
                name = blueprint.name,
                category = blueprint.category.name,
                x = x.toDouble(),
                y = y.toDouble(),
                z = z.toDouble(),
                rotationY = rotationY.toDouble(),
                primaryColorHex = blueprint.primaryColorHex,
                accentColorHex = blueprint.accentColorHex,
                parts = blueprint.parts.take(16).map { it.toMap() },
                speedBonus = blueprint.speedBonus.toDouble(),
                liftPower = blueprint.liftPower.toDouble(),
                carryCapacity = blueprint.carryCapacity.toLong(),
                bridgeSpan = blueprint.bridgeSpan.toDouble(),
                pushForce = blueprint.pushForce.toDouble(),
                distractRadius = blueprint.distractRadius.toDouble(),
                energyCost = blueprint.energyCost.toLong(),
                durability = blueprint.durability.toLong(),
                active = true,
                visibility = room.visibility,
                memberUids = room.memberUids,
            )
            Result.success(deployed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeWorldObjects(room: GameRoom): Flow<List<WorldObjectState>> = flow {
        val uid = requireUserId()
        val path = "rooms/${room.id}/worldObjects"
        val query: Query = if (room.visibility == RoomVisibility.PUBLIC.name) {
            db.collection(path).whereEqualTo("visibility", RoomVisibility.PUBLIC.name)
        } else {
            db.collection(path).whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(WorldObjectState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun syncWorldObject(
        room: GameRoom,
        objectId: String,
        objectType: String,
        x: Float,
        y: Float,
        z: Float,
        progress: Float,
    ): Result<Unit> {
        val docPath = "rooms/${room.id}/worldObjects/$objectId"
        var op = OperationType.WRITE
        return try {
            val uid = requireUserId()
            val ref = db.document(docPath)
            val safeMembers = if (uid in room.memberUids) room.memberUids.take(8) else (room.memberUids.take(7) + uid)
            val safeType = if (objectType in setOf("BOULDER", "GATE", "CLUE")) objectType else "BOULDER"
            val updatePayload = mapOf(
                "x" to safeDouble(x, -190.0, 190.0, 0.0),
                "y" to safeDouble(y, -40.0, 140.0, 0.0),
                "z" to safeDouble(z, -190.0, 190.0, 0.0),
                "progress" to safeDouble(progress, 0.0, 1.0, 0.0),
                "updatedByUid" to uid,
                "memberUids" to safeMembers,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val createPayload = updatePayload + mapOf(
                "roomId" to room.id,
                "objectType" to safeType,
                "visibility" to room.visibility,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            if (docPath in initializedWorldObjects) {
                op = OperationType.UPDATE
                try {
                    ref.update(updatePayload).await()
                    return Result.success(Unit)
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                    initializedWorldObjects.remove(docPath)
                }
            }

            op = OperationType.GET
            val snap = ref.get().await()
            if (snap.exists()) {
                op = OperationType.UPDATE
                ref.update(updatePayload).await()
            } else {
                op = OperationType.CREATE
                ref.set(createPayload).await()
            }
            initializedWorldObjects.add(docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }
}
