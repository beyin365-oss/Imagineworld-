package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppScreen {
    HUB,
    LOBBY,
    WAITING_ROOM,
    WORLD_SELECT,
    CHARACTER,
    GAMEPLAY,
    WORKSHOP,
    LEADERBOARD,
    PROFILE,
}

enum class GameMode(val label: String, val subtitle: String) {
    TREASURE_HUNT("Treasure Hunt", "Race rivals to claim hidden relics first"),
    TEAM_EXPEDITION("Team Expedition", "Unite inventions to unlock shared vaults"),
    CREATIVE("Creative Sandbox", "Unlimited scrap & energy to test wild builds"),
    CHALLENGE("Challenge Trials", "Beat timed obstacle courses with clever gear"),
}

enum class WorldBiome(
    val displayName: String,
    val subtitle: String,
    val unlockLevel: Int,
    val accentHex: String,
) {
    SUNSPIRE("Sunspire Valley", "Emerald ruins, winding river & temple chasm", 1, "#2EC4B6"),
    AMBER_CANYON("Amber Canyon", "Sandstone mesas, deep gaps & boulder vaults", 1, "#F5A623"),
    AURORA_PEAKS("Aurora Peaks", "Twilight glaciers, crystal spires & high ledges", 2, "#8B5CF6"),
}

enum class InventionCategory(val displayName: String, val roleHint: String) {
    FLYER("Flyer", "Fly across canyons & reach elevated relics"),
    VEHICLE("Vehicle", "Boost speed across terrain & shallow water"),
    BRIDGE("Bridge", "Deploy a solid deck rivals & allies can cross"),
    ROBOT("Robot", "Autonomous scout that widens treasure pickup"),
    PUSHER("Pusher", "Shove heavy boulders guarding locked vaults"),
    DISTRACTOR("Distractor", "Sonic decoy pulse that slows rival hunters"),
}

enum class HatStyle(val displayName: String, val unlockLevel: Int) {
    EXPLORER("Explorer Cap", 1),
    AVIATOR("Aviator Goggles", 1),
    HELMET("Inventor Helmet", 2),
    VISOR("Robo Visor", 3),
    CROWN("Crystal Crown", 4),
}

enum class PartShape {
    BOX,
    CYLINDER,
    CONE,
    SPHERE,
    ROTOR,
    WHEEL,
    WING,
    DECK,
}

enum class PartAnim {
    NONE,
    SPIN_Y,
    SPIN_X,
    BOB,
    PULSE,
    LEG_SWING,
}

enum class RoomStatus { WAITING, PLAYING, FINISHED }
enum class RoomVisibility { PUBLIC, PRIVATE }

@Keep
data class InventionPart(
    val shape: String = PartShape.BOX.name,
    val ox: Float = 0f,
    val oy: Float = 0.4f,
    val oz: Float = 0f,
    val sx: Float = 1f,
    val sy: Float = 0.5f,
    val sz: Float = 1f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val colorHex: String = "#F5A623",
    val anim: String = PartAnim.NONE.name,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "shape" to shape,
        "ox" to ox.toDouble(),
        "oy" to oy.toDouble(),
        "oz" to oz.toDouble(),
        "sx" to sx.toDouble(),
        "sy" to sy.toDouble(),
        "sz" to sz.toDouble(),
        "rotX" to rotX.toDouble(),
        "rotY" to rotY.toDouble(),
        "rotZ" to rotZ.toDouble(),
        "colorHex" to colorHex,
        "anim" to anim,
    )

    companion object {
        fun fromMap(map: Map<*, *>): InventionPart {
            val shapeRaw = map["shape"] as? String ?: PartShape.BOX.name
            val animRaw = map["anim"] as? String ?: PartAnim.NONE.name
            val safeShape = enumValues<PartShape>().firstOrNull { it.name == shapeRaw }?.name ?: PartShape.BOX.name
            val safeAnim = enumValues<PartAnim>().firstOrNull { it.name == animRaw }?.name ?: PartAnim.NONE.name
            return InventionPart(
                shape = safeShape,
                ox = (map["ox"] as? Number)?.toFloat() ?: 0f,
                oy = (map["oy"] as? Number)?.toFloat() ?: 0.4f,
                oz = (map["oz"] as? Number)?.toFloat() ?: 0f,
                sx = ((map["sx"] as? Number)?.toFloat() ?: 1f).coerceIn(0.15f, 12f),
                sy = ((map["sy"] as? Number)?.toFloat() ?: 0.5f).coerceIn(0.1f, 6f),
                sz = ((map["sz"] as? Number)?.toFloat() ?: 1f).coerceIn(0.15f, 18f),
                rotX = (map["rotX"] as? Number)?.toFloat() ?: 0f,
                rotY = (map["rotY"] as? Number)?.toFloat() ?: 0f,
                rotZ = (map["rotZ"] as? Number)?.toFloat() ?: 0f,
                colorHex = sanitizeHex(map["colorHex"] as? String, "#F5A623"),
                anim = safeAnim,
            )
        }
    }
}

fun sanitizeHex(raw: String?, fallback: String): String {
    if (raw == null) return fallback
    val trimmed = raw.trim()
    return if (Regex("^#[0-9a-fA-F]{6}$").matches(trimmed)) trimmed.uppercase() else fallback
}

fun safeCategory(raw: String?): InventionCategory =
    enumValues<InventionCategory>().firstOrNull { it.name == raw?.uppercase() } ?: InventionCategory.VEHICLE

fun safeMode(raw: String?): GameMode =
    enumValues<GameMode>().firstOrNull { it.name == raw?.uppercase() } ?: GameMode.TREASURE_HUNT

fun safeBiome(raw: String?): WorldBiome =
    enumValues<WorldBiome>().firstOrNull { it.name == raw?.uppercase() } ?: WorldBiome.SUNSPIRE

fun safeHat(raw: String?): HatStyle =
    enumValues<HatStyle>().firstOrNull { it.name == raw?.uppercase() } ?: HatStyle.EXPLORER

fun safeRoomStatus(raw: String?): RoomStatus =
    enumValues<RoomStatus>().firstOrNull { it.name == raw?.uppercase() } ?: RoomStatus.WAITING

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Explorer",
    val email: String? = null,
    val characterColor: String = "#2EC4B6",
    val hatStyle: String = HatStyle.EXPLORER.name,
    val xp: Long = 0L,
    val level: Long = 1L,
    val treasuresFound: Long = 0L,
    val matchesPlayed: Long = 0L,
    val matchesWon: Long = 0L,
    val inventionsCreated: Long = 0L,
    val unlockedBiomes: List<String> = listOf(WorldBiome.SUNSPIRE.name, WorldBiome.AMBER_CANYON.name),
    val unlockedHats: List<String> = listOf(HatStyle.EXPLORER.name, HatStyle.AVIATOR.name),
    val achievements: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedInvention(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val prompt: String = "",
    val category: String = InventionCategory.VEHICLE.name,
    val feasible: Boolean = true,
    val feasibilityNote: String = "",
    val primaryColorHex: String = "#F5A623",
    val accentColorHex: String = "#2EC4B6",
    val parts: List<Map<String, Any>> = emptyList(),
    val speedBonus: Double = 0.0,
    val liftPower: Double = 0.0,
    val carryCapacity: Long = 1L,
    val bridgeSpan: Double = 0.0,
    val pushForce: Double = 0.0,
    val distractRadius: Double = 0.0,
    val energyCost: Long = 15L,
    val scrapCost: Long = 20L,
    val durability: Long = 100L,
    val weight: Double = 5.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun typedParts(): List<InventionPart> =
        if (parts.isEmpty()) listOf(InventionPart()) else parts.map { InventionPart.fromMap(it) }

    fun toBlueprint(): InventionBlueprint = InventionBlueprint(
        name = name,
        prompt = prompt,
        category = safeCategory(category),
        feasible = feasible,
        feasibilityNote = feasibilityNote,
        primaryColorHex = primaryColorHex,
        accentColorHex = accentColorHex,
        parts = typedParts(),
        speedBonus = speedBonus.toFloat(),
        liftPower = liftPower.toFloat(),
        carryCapacity = carryCapacity.toInt(),
        bridgeSpan = bridgeSpan.toFloat(),
        pushForce = pushForce.toFloat(),
        distractRadius = distractRadius.toFloat(),
        energyCost = energyCost.toInt(),
        scrapCost = scrapCost.toInt(),
        durability = durability.toInt(),
        weight = weight.toFloat(),
    )
}

data class InventionBlueprint(
    val name: String,
    val prompt: String,
    val category: InventionCategory,
    val feasible: Boolean,
    val feasibilityNote: String,
    val primaryColorHex: String,
    val accentColorHex: String,
    val parts: List<InventionPart>,
    val speedBonus: Float,
    val liftPower: Float,
    val carryCapacity: Int,
    val bridgeSpan: Float,
    val pushForce: Float,
    val distractRadius: Float,
    val energyCost: Int,
    val scrapCost: Int,
    val durability: Int,
    val weight: Float,
)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val mode: String = GameMode.TREASURE_HUNT.name,
    val biome: String = WorldBiome.SUNSPIRE.name,
    val placement: Long = 1L,
    val treasuresCollected: Long = 0L,
    val inventionsDeployed: Long = 0L,
    val xpEarned: Long = 0L,
    val won: Boolean = false,
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val publicVisible: Boolean = true,
    val displayName: String = "Explorer",
    val characterColor: String = "#2EC4B6",
    val hatStyle: String = HatStyle.EXPLORER.name,
    val xp: Long = 0L,
    val level: Long = 1L,
    val treasuresFound: Long = 0L,
    val matchesWon: Long = 0L,
    val inventionsCreated: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val roomCode: String = "",
    val title: String = "Adventure Room",
    val mode: String = GameMode.TREASURE_HUNT.name,
    val biome: String = WorldBiome.SUNSPIRE.name,
    val visibility: String = RoomVisibility.PUBLIC.name,
    val status: String = RoomStatus.WAITING.name,
    val targetTreasures: Long = 3L,
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val claimedTreasureIds: List<String> = emptyList(),
    val teamScore: Long = 0L,
    val winnerUid: String = "",
    val winnerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoomPlayer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val displayName: String = "Explorer",
    val characterColor: String = "#2EC4B6",
    val hatStyle: String = HatStyle.EXPLORER.name,
    val x: Double = 0.0,
    val y: Double = 1.0,
    val z: Double = 0.0,
    val rotationY: Double = 0.0,
    val animState: String = "IDLE",
    val activeInventionName: String = "",
    val energy: Double = 100.0,
    val treasuresCount: Long = 0L,
    val slowUntilMs: Long = 0L,
    val visibility: String = RoomVisibility.PUBLIC.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DeployedInvention(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "Explorer",
    val roomId: String = "",
    val name: String = "",
    val category: String = InventionCategory.VEHICLE.name,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val rotationY: Double = 0.0,
    val scale: Double = 1.0,
    val primaryColorHex: String = "#F5A623",
    val accentColorHex: String = "#2EC4B6",
    val parts: List<Map<String, Any>> = emptyList(),
    val speedBonus: Double = 0.0,
    val liftPower: Double = 0.0,
    val carryCapacity: Long = 1L,
    val bridgeSpan: Double = 0.0,
    val pushForce: Double = 0.0,
    val distractRadius: Double = 0.0,
    val energyCost: Long = 15L,
    val durability: Long = 100L,
    val active: Boolean = true,
    val visibility: String = RoomVisibility.PUBLIC.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun typedParts(): List<InventionPart> =
        if (parts.isEmpty()) listOf(InventionPart()) else parts.map { InventionPart.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class WorldObjectState(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val objectType: String = "BOULDER",
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val progress: Double = 0.0,
    val updatedByUid: String = "",
    val visibility: String = RoomVisibility.PUBLIC.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val iconName: String,
)

val ALL_ACHIEVEMENTS = listOf(
    AchievementDef("FIRST_INVENTION", "Spark of Genius", "Forge your first AI invention in the Workshop.", "build"),
    AchievementDef("FIRST_TREASURE", "Relic Seeker", "Discover and claim your first hidden treasure.", "star"),
    AchievementDef("FIRST_WIN", "Grand Champion", "Win a competitive Treasure Hunt match.", "trophy"),
    AchievementDef("MASTER_INVENTOR", "Chief Engineer", "Create 5 unique AI invention blueprints.", "precision"),
    AchievementDef("TEAM_PLAYER", "Expedition Ally", "Complete a Team Expedition mission.", "groups"),
    AchievementDef("AURORA_EXPLORER", "Summit Breaker", "Reach Level 2 and unlock Aurora Peaks.", "landscape"),
)

val CHARACTER_COLORS = listOf(
    "#2EC4B6" to "Teal",
    "#F5A623" to "Solar",
    "#FF6B4A" to "Coral",
    "#8B5CF6" to "Violet",
    "#3B82F6" to "Cobalt",
    "#22C55E" to "Emerald",
    "#EC4899" to "Rose",
    "#E2E8F0" to "Frost",
)

val WORKSHOP_IDEA_CHIPS = listOf(
    "Small brass helicopter to fly over the canyon gap",
    "Six-legged spider robot that seeks and carries treasure",
    "Fast off-road desert buggy with glowing cyan wheels",
    "Extendable mechanical bridge spanning 12 meters",
    "Heavy hydraulic bulldozer pusher to shove boulders",
    "Sonic decoy beacon that slows nearby rivals",
)

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Streaming(val progressText: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
