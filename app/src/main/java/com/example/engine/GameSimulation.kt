package com.example.engine

import com.example.model.DeployedInvention
import com.example.model.GameMode
import com.example.model.HatStyle
import com.example.model.InventionBlueprint
import com.example.model.InventionCategory
import com.example.model.RoomPlayer
import com.example.model.WorldBiome
import com.example.model.WorldObjectState
import com.example.model.safeCategory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class ProjectedMarker(
    val id: String,
    val label: String,
    val subLabel: String = "",
    val kind: MarkerKind,
    val screenX: Float,
    val screenY: Float,
    val distanceMeters: Int,
    val colorHex: String = "#FFD166",
    val energyRatio: Float = 1f,
)

enum class MarkerKind {
    REMOTE_PLAYER,
    TREASURE,
    CLUE,
    INVENTION,
    BOULDER,
}

data class LocalBoulderState(
    val def: BoulderObstacle,
    var x: Float,
    var y: Float,
    var z: Float,
    var progress: Float = 0f,
)

data class Particle(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 1f,
    var size: Float = 0.25f,
    var r: Float = 1f,
    var g: Float = 1f,
    var b: Float = 1f,
    var gravity: Float = 0f,
)

data class PlacementPreviewState(
    val blueprint: InventionBlueprint,
    val x: Float,
    val y: Float,
    val z: Float,
    val rotationY: Float,
    val distanceFromPlayer: Float,
    val valid: Boolean,
    val statusText: String,
    val followCameraOffset: Float,
)

data class HudSnapshot(
    val energy: Float = 100f,
    val maxEnergy: Float = 100f,
    val scrap: Int = 110,
    val treasuresCollected: Int = 0,
    val teamTreasures: Int = 0,
    val targetTreasures: Int = 3,
    val cluesFound: Int = 0,
    val totalClues: Int = 3,
    val elapsedSec: Int = 0,
    val ridingName: String = "",
    val ridingCategory: InventionCategory? = null,
    val nearbyPrompt: String = "",
    val nearbyActionType: NearbyAction = NearbyAction.NONE,
    val activeToast: String = "",
    val isSlowed: Boolean = false,
    val isCreative: Boolean = false,
    val isCruising: Boolean = false,
    val speedMps: Float = 0f,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val placementActive: Boolean = false,
    val placementValid: Boolean = true,
    val placementStatus: String = "",
    val placementDistance: Float = 0f,
    val placementRotation: Float = 0f,
    val markers: List<ProjectedMarker> = emptyList(),
)

enum class NearbyAction {
    NONE,
    CLAIM_TREASURE,
    READ_CLUE,
    MOUNT_INVENTION,
    DISMOUNT_INVENTION,
    PUSH_BOULDER,
    PULSE_DISTRACTOR,
}

class GameSimulation(
    val biome: WorldBiome,
    val mode: GameMode,
    val targetTreasures: Int,
    val localUid: String,
    val localDisplayName: String,
    val localColorHex: String,
    val localHat: HatStyle,
    val soundEngine: SoundEngine,
) {
    val world = WorldDefinition(biome)
    val isCreative = mode == GameMode.CREATIVE

    // Player transform & physics
    @Volatile var px: Float = world.spawnPoint.x
    @Volatile var py: Float = world.getTerrainHeight(world.spawnPoint.x, world.spawnPoint.z)
    @Volatile var pz: Float = world.spawnPoint.z
    @Volatile var vx: Float = 0f
    @Volatile var vy: Float = 0f
    @Volatile var vz: Float = 0f
    @Volatile var yawDeg: Float = 180f // Facing north (-Z)
    @Volatile var bankDeg: Float = 0f
    @Volatile var animState: String = "IDLE"
    @Volatile var walkCycle: Float = 0f
    @Volatile var squashY: Float = 1f
    @Volatile var celebrateTimer: Float = 0f
    @Volatile var pushingTimer: Float = 0f
    @Volatile var isGrounded: Boolean = true
        private set

    // Camera orbit controlled by touch drag
    @Volatile var camYawOffsetDeg: Float = 0f
    @Volatile var camPitchDeg: Float = 24f

    // Player input
    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputY: Float = 0f
    @Volatile var jumpPressed: Boolean = false
    @Volatile var ascendHeld: Boolean = false
    @Volatile var descendHeld: Boolean = false

    // Continuous momentum / Auto-Run while inventing
    @Volatile var isInventionPanelOpen: Boolean = false
    @Volatile var cruiseActive: Boolean = false
    @Volatile var cruiseDirX: Float = 0f
    @Volatile var cruiseDirZ: Float = -1f
    @Volatile var cruiseSpeed: Float = 0f
    private var lastNonZeroDirX = 0f
    private var lastNonZeroDirZ = -1f

    // Direct 3D Holographic Placement Preview
    @Volatile var placementPreview: PlacementPreviewState? = null
    private var placementWorldOffsetX = 0f
    private var placementWorldOffsetZ = 0f
    private var placementRotOffsetDeg = 0f
    private var placementDistance = 5.5f

    // Resources & progress
    @Volatile var energy: Float = 100f
    val maxEnergy: Float = 100f
    @Volatile var scrap: Int = if (isCreative) 999 else 110
    @Volatile var slowUntilMs: Long = 0L
    @Volatile var elapsedSecFloat: Float = 0f
    @Volatile var inventionsDeployedCount: Int = 0
    @Volatile var localTreasuresClaimed: Int = 0
    @Volatile var matchFinished: Boolean = false

    // Active riding / companion invention
    @Volatile var mountedInvention: DeployedInvention? = null
    @Volatile var robotPos: Vec3? = null
    @Volatile var pulseEffectTimer: Float = 0f
    @Volatile var pulseOrigin: Vec3 = Vec3(0f, 0f, 0f)
    @Volatile var pulseRadius: Float = 0f

    // Dynamic world state
    val localClaimedTreasures = mutableSetOf<String>()
    val remoteClaimedTreasures = mutableSetOf<String>()
    val discoveredClues = mutableSetOf<String>()
    val boulders = world.boulders.map {
        LocalBoulderState(it, it.homeX, it.homeY, it.homeZ, 0f)
    }

    // Pooled 3D Particles
    val particles = Array(96) { Particle() }
    private var particleCursor = 0
    private var footstepAccum = 0f
    private var ambientMoteTimer = 0f

    // Synced multiplayer entities
    @Volatile var remotePlayers: List<RoomPlayer> = emptyList()
    @Volatile var deployedInventions: List<DeployedInvention> = emptyList()

    // Toast feedback
    private var toastText = ""
    private var toastTimer = 0f

    // Nearby prompt cache
    private var nearbyAction = NearbyAction.NONE
    private var nearbyPrompt = ""
    private var nearbyTargetId = ""
    private var nearbyInvention: DeployedInvention? = null

    // Callbacks triggered on main gameplay events
    var onTreasureClaimed: ((treasureId: String, newLocalCount: Int, newTeamCount: Int) -> Unit)? = null
    var onBoulderUpdated: ((boulderId: String, x: Float, y: Float, z: Float, progress: Float) -> Unit)? = null
    var onRivalSlowed: ((rivalUid: String, slowUntilMs: Long) -> Unit)? = null
    var onClueDiscovered: ((message: String) -> Unit)? = null

    private var scrapRegenAccum = 0f
    private var syncClock = 0f
    private var lastGateWarnMs = 0L

    fun showToast(msg: String, duration: Float = 2.8f) {
        toastText = msg
        toastTimer = duration
    }

    fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        life: Float, size: Float,
        r: Float, g: Float, b: Float,
        gravity: Float = 0f,
    ) {
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % particles.size
        p.active = true
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.life = life; p.maxLife = life.coerceAtLeast(0.05f)
        p.size = size
        p.r = r; p.g = g; p.b = b
        p.gravity = gravity
    }

    fun spawnBurst(x: Float, y: Float, z: Float, count: Int, speed: Float, r: Float, g: Float, b: Float, gravity: Float = -3.5f) {
        repeat(count) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            val elev = 0.3f + Random.nextFloat() * 0.9f
            val sp = speed * (0.45f + Random.nextFloat() * 0.7f)
            spawnParticle(
                x = x, y = y, z = z,
                vx = cos(a) * sp,
                vy = elev * sp,
                vz = sin(a) * sp,
                life = 0.45f + Random.nextFloat() * 0.55f,
                size = 0.18f + Random.nextFloat() * 0.22f,
                r = r, g = g, b = b,
                gravity = gravity,
            )
        }
    }

    // --- Continuous Gameplay / Auto-Run Momentum ---

    fun onInventionPanelOpened(open: Boolean) {
        isInventionPanelOpen = open
        if (open) {
            val curSpeed = hypot(vx, vz)
            if (curSpeed > 1.1f) {
                cruiseDirX = vx / curSpeed
                cruiseDirZ = vz / curSpeed
                cruiseSpeed = curSpeed
                cruiseActive = true
                showToast("World live — cruising forward while you invent!", 2.4f)
            } else {
                cruiseActive = false
            }
        } else if (hypot(moveInputX, moveInputY) > 0.08f) {
            cruiseActive = false
        }
    }

    fun toggleCruise(): Boolean {
        if (cruiseActive) {
            cruiseActive = false
            showToast("Auto-Run stopped", 1.6f)
        } else {
            val curSpeed = hypot(vx, vz)
            if (curSpeed > 0.6f) {
                cruiseDirX = vx / curSpeed
                cruiseDirZ = vz / curSpeed
                cruiseSpeed = curSpeed.coerceAtLeast(6.5f)
            } else {
                cruiseDirX = lastNonZeroDirX
                cruiseDirZ = lastNonZeroDirZ
                cruiseSpeed = 7.4f
            }
            cruiseActive = true
            showToast("Auto-Run engaged", 1.6f)
        }
        return cruiseActive
    }

    fun stopCruise() {
        cruiseActive = false
    }

    // --- Direct 3D Holographic Placement Mode ---

    fun startPlacement(blueprint: InventionBlueprint) {
        placementDistance = when (blueprint.category) {
            InventionCategory.BRIDGE -> (blueprint.bridgeSpan * 0.52f).coerceIn(4.5f, 8.5f)
            InventionCategory.DISTRACTOR -> 4.0f
            InventionCategory.ROBOT -> 3.0f
            InventionCategory.PUSHER -> 3.6f
            else -> 3.4f
        }
        val yawRad = (yawDeg * PI / 180.0).toFloat()
        placementWorldOffsetX = sin(yawRad) * placementDistance
        placementWorldOffsetZ = cos(yawRad) * placementDistance
        placementRotOffsetDeg = yawDeg
        refreshPlacementPreview(blueprint)
        showToast("Drag to position • Rotate • Tap Deploy Here!", 2.8f)
    }

    fun nudgePlacementWorld(deltaRight: Float, deltaForward: Float) {
        val bp = placementPreview?.blueprint ?: return
        val camYawRad = (camYawOffsetDeg * PI / 180.0).toFloat()
        val fwdX = -sin(camYawRad)
        val fwdZ = -cos(camYawRad)
        val rightX = cos(camYawRad)
        val rightZ = -sin(camYawRad)
        placementWorldOffsetX = (placementWorldOffsetX + rightX * deltaRight + fwdX * deltaForward).coerceIn(-16f, 16f)
        placementWorldOffsetZ = (placementWorldOffsetZ + rightZ * deltaRight + fwdZ * deltaForward).coerceIn(-16f, 16f)
        placementDistance = hypot(placementWorldOffsetX, placementWorldOffsetZ)
        refreshPlacementPreview(bp)
    }

    fun rotatePlacement(deltaDeg: Float) {
        val bp = placementPreview?.blueprint ?: return
        placementRotOffsetDeg = ((placementRotOffsetDeg + deltaDeg) % 360f + 360f) % 360f
        refreshPlacementPreview(bp)
    }

    fun setPlacementDistance(dist: Float) {
        val bp = placementPreview?.blueprint ?: return
        val curLen = hypot(placementWorldOffsetX, placementWorldOffsetZ).coerceAtLeast(0.01f)
        val clamped = dist.coerceIn(1.8f, 15f)
        placementWorldOffsetX = (placementWorldOffsetX / curLen) * clamped
        placementWorldOffsetZ = (placementWorldOffsetZ / curLen) * clamped
        placementDistance = clamped
        refreshPlacementPreview(bp)
    }

    fun cancelPlacement() {
        placementPreview = null
    }

    private fun refreshPlacementPreview(bp: InventionBlueprint) {
        val tx = (px + placementWorldOffsetX).coerceIn(-world.worldHalfSize + 5f, world.worldHalfSize - 5f)
        val tz = (pz + placementWorldOffsetZ).coerceIn(-world.worldHalfSize + 5f, world.worldHalfSize - 5f)
        val terrainY = world.getTerrainHeight(tx, tz)
        val ty = if (bp.category == InventionCategory.BRIDGE) {
            maxOf(py, terrainY, world.waterLevel + 0.55f)
        } else {
            maxOf(terrainY, world.waterLevel + 0.12f)
        }
        val dist = hypot(tx - px, tz - pz)
        val scrapNeeded = bp.scrapCost.coerceAtMost(40)
        val canAfford = isCreative || scrap >= scrapNeeded
        val inRange = dist <= 17.5f
        val blockedByBoulder = bp.category != InventionCategory.BRIDGE && boulders.any {
            it.progress < 0.9f && hypot(tx - it.x, tz - it.z) < it.def.radius + 0.6f
        }
        val valid = canAfford && inRange && !blockedByBoulder
        val status = when {
            !canAfford -> "Need $scrapNeeded Scrap"
            !inRange -> "Too far (${dist.toInt()}m)"
            blockedByBoulder -> "Blocked by boulder"
            bp.category == InventionCategory.BRIDGE && world.isWaterAt(tx, tz) -> "Spans water chasm • Ready!"
            else -> "Ready to deploy (${dist.toInt()}m)"
        }
        placementPreview = PlacementPreviewState(
            blueprint = bp,
            x = tx,
            y = ty,
            z = tz,
            rotationY = placementRotOffsetDeg,
            distanceFromPlayer = dist,
            valid = valid,
            statusText = status,
            followCameraOffset = dist,
        )
    }

    fun applyRemoteClaimedTreasures(ids: Collection<String>) {
        synchronized(remoteClaimedTreasures) {
            remoteClaimedTreasures.addAll(ids)
        }
    }

    fun applyRemoteWorldObjects(objects: List<WorldObjectState>) {
        for (obj in objects) {
            if (obj.objectType == "BOULDER") {
                val b = boulders.firstOrNull { it.def.id == obj.id } ?: continue
                if (obj.progress >= b.progress) {
                    b.x = obj.x.toFloat()
                    b.y = obj.y.toFloat()
                    b.z = obj.z.toFloat()
                    b.progress = obj.progress.toFloat()
                }
            }
        }
    }

    fun getLocalEffectiveSurfaceHeight(x: Float, z: Float, currentY: Float): Float {
        var h = world.getTerrainHeight(x, z)
        for (inv in deployedInventions) {
            if (!inv.active) continue
            if (safeCategory(inv.category) == InventionCategory.BRIDGE) {
                val span = inv.bridgeSpan.toFloat().coerceAtLeast(8f)
                val halfSpan = span * 0.5f + 1.0f
                val halfWidth = 2.4f
                val rad = (-inv.rotationY * PI / 180.0).toFloat()
                val dx = x - inv.x.toFloat()
                val dz = z - inv.z.toFloat()
                val lx = dx * cos(rad) - dz * sin(rad)
                val lz = dx * sin(rad) + dz * cos(rad)
                if (abs(lx) <= halfWidth && abs(lz) <= halfSpan) {
                    val deckY = inv.y.toFloat() + 0.35f
                    if (deckY > h && currentY >= deckY - 1.8f) {
                        h = deckY
                    }
                }
            }
        }
        return h
    }

    fun step(dtRaw: Float): Boolean {
        val dt = dtRaw.coerceIn(0.004f, 0.05f)
        if (!matchFinished) elapsedSecFloat += dt

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastText = ""
        }
        if (pulseEffectTimer > 0f) pulseEffectTimer = (pulseEffectTimer - dt).coerceAtLeast(0f)
        if (celebrateTimer > 0f) celebrateTimer = (celebrateTimer - dt).coerceAtLeast(0f)
        if (pushingTimer > 0f) pushingTimer = (pushingTimer - dt).coerceAtLeast(0f)

        // Smooth squash-and-stretch recovery
        squashY += (1f - squashY) * (dt * 12f).coerceAtMost(1f)

        // Passive scrap trickle
        if (!isCreative) {
            scrapRegenAccum += dt
            if (scrapRegenAccum >= 4f) {
                scrapRegenAccum = 0f
                scrap = (scrap + 4).coerceAtMost(240)
            }
        }

        // Ambient floating world motes (fireflies / embers / ice crystals)
        ambientMoteTimer -= dt
        if (ambientMoteTimer <= 0f) {
            ambientMoteTimer = 0.22f
            val mc = world.palette.moteColor
            spawnParticle(
                x = px + (Random.nextFloat() - 0.5f) * 26f,
                y = py + 0.8f + Random.nextFloat() * 4.5f,
                z = pz + (Random.nextFloat() - 0.5f) * 26f,
                vx = (Random.nextFloat() - 0.5f) * 0.6f,
                vy = 0.25f + Random.nextFloat() * 0.35f,
                vz = (Random.nextFloat() - 0.5f) * 0.6f,
                life = 2.8f + Random.nextFloat() * 2.2f,
                size = 0.14f + Random.nextFloat() * 0.1f,
                r = mc[0], g = mc[1], b = mc[2],
                gravity = 0f,
            )
        }

        val riding = mountedInvention
        val ridingCat = riding?.let { safeCategory(it.category) }
        val nowMs = System.currentTimeMillis()
        val slowed = nowMs < slowUntilMs

        val baseSpeed = when (ridingCat) {
            InventionCategory.VEHICLE -> 11.2f + (riding.speedBonus.toFloat() * 0.72f)
            InventionCategory.FLYER -> 10.6f + (riding.speedBonus.toFloat() * 0.52f)
            InventionCategory.PUSHER -> 7.6f + (riding.speedBonus.toFloat() * 0.28f)
            else -> 8.2f
        }
        val inWater = py < world.waterLevel + 0.15f && ridingCat != InventionCategory.FLYER && ridingCat != InventionCategory.VEHICLE
        val waterDrag = if (inWater) 0.54f else 1f
        val slowFactor = if (slowed) 0.5f else 1f
        val moveSpeed = baseSpeed * waterDrag * slowFactor

        // Movement relative to camera orbit yaw OR maintained momentum cruise while inventing
        val inputLen = hypot(moveInputX, moveInputY).coerceAtMost(1f)
        val camYawRad = (camYawOffsetDeg * PI / 180.0).toFloat()
        val forwardX = -sin(camYawRad)
        val forwardZ = -cos(camYawRad)
        val rightX = cos(camYawRad)
        val rightZ = -sin(camYawRad)

        val prevYaw = yawDeg
        val usingManualInput = inputLen > 0.08f
        if (usingManualInput) {
            cruiseActive = false
            val wishX = rightX * moveInputX + forwardX * moveInputY
            val wishZ = rightZ * moveInputX + forwardZ * moveInputY
            val wLen = hypot(wishX, wishZ).coerceAtLeast(0.001f)
            lastNonZeroDirX = wishX / wLen
            lastNonZeroDirZ = wishZ / wLen
            val targetVx = wishX * moveSpeed
            val targetVz = wishZ * moveSpeed
            val accel = (dt * (if (isGrounded) 11f else 6.5f)).coerceAtMost(1f)
            vx += (targetVx - vx) * accel
            vz += (targetVz - vz) * accel
            val targetYaw = Math.toDegrees(atan2(wishX.toDouble(), wishZ.toDouble())).toFloat()
            yawDeg = lerpAngleDeg(yawDeg, targetYaw, (dt * 12f).coerceAtMost(1f))
        } else if (cruiseActive) {
            val targetVx = cruiseDirX * cruiseSpeed.coerceIn(3f, moveSpeed)
            val targetVz = cruiseDirZ * cruiseSpeed.coerceIn(3f, moveSpeed)
            val accel = (dt * 7f).coerceAtMost(1f)
            vx += (targetVx - vx) * accel
            vz += (targetVz - vz) * accel
            val targetYaw = Math.toDegrees(atan2(cruiseDirX.toDouble(), cruiseDirZ.toDouble())).toFloat()
            yawDeg = lerpAngleDeg(yawDeg, targetYaw, (dt * 9f).coerceAtMost(1f))
        } else {
            val friction = if (isGrounded) 8.5f else 2.2f
            vx *= (1f - (dt * friction).coerceAtMost(1f))
            vz *= (1f - (dt * friction).coerceAtMost(1f))
            if (hypot(vx, vz) < 0.05f) {
                vx = 0f; vz = 0f
            }
        }

        val horizSpeed = hypot(vx, vz)
        val yawDelta = angleDiffDeg(prevYaw, yawDeg)
        val targetBank = (-yawDelta * 0.8f).coerceIn(-18f, 18f)
        bankDeg += (targetBank - bankDeg) * (dt * 8f).coerceAtMost(1f)

        animState = when {
            pushingTimer > 0.05f -> "PUSH"
            ridingCat == InventionCategory.FLYER -> if (horizSpeed > 0.8f) "FLY" else "HOVER"
            ridingCat == InventionCategory.VEHICLE || ridingCat == InventionCategory.PUSHER ->
                if (horizSpeed > 0.8f) "RIDE" else "IDLE_RIDE"
            !isGrounded -> "JUMP"
            horizSpeed > 4.6f -> "RUN"
            horizSpeed > 0.5f -> "WALK"
            else -> "IDLE"
        }
        if (horizSpeed > 0.5f) {
            walkCycle += dt * (4.5f + horizSpeed * 0.9f)
            footstepAccum += dt * (horizSpeed * 0.42f)
            if (footstepAccum >= 1f && isGrounded && ridingCat != InventionCategory.FLYER) {
                footstepAccum = 0f
                if (inWater) {
                    spawnBurst(px, world.waterLevel + 0.05f, pz, 4, 2.2f, 0.72f, 0.94f, 1.0f, gravity = -4f)
                } else {
                    val col = world.palette.sandColor
                    spawnParticle(
                        px + (Random.nextFloat() - 0.5f) * 0.5f,
                        py + 0.12f,
                        pz + (Random.nextFloat() - 0.5f) * 0.5f,
                        (Random.nextFloat() - 0.5f) * 0.8f,
                        0.8f + Random.nextFloat() * 0.6f,
                        (Random.nextFloat() - 0.5f) * 0.8f,
                        0.45f, 0.22f,
                        col[0], col[1], col[2],
                        gravity = -0.6f,
                    )
                }
            }
        }

        // Flying vs Walking physics
        if (ridingCat == InventionCategory.FLYER && (isCreative || energy > 1f)) {
            val lift = (riding.liftPower.toFloat() * 0.68f).coerceIn(5.5f, 12.5f)
            when {
                ascendHeld || jumpPressed -> {
                    vy = lift
                    jumpPressed = false
                    if (!isCreative) energy = (energy - dt * 10f).coerceAtLeast(0f)
                }
                descendHeld -> {
                    vy = -lift * 0.8f
                }
                else -> {
                    vy = 0.22f * sin(elapsedSecFloat * 3f)
                    if (!isCreative) energy = (energy - dt * 3.4f).coerceAtLeast(0f)
                }
            }
            isGrounded = false
            if (!isCreative && energy <= 1f) {
                showToast("Battery depleted! Landing to recharge energy.")
            }
        } else {
            if (jumpPressed && isGrounded) {
                vy = 10.6f
                isGrounded = false
                squashY = 1.24f
                soundEngine.playJump()
                spawnBurst(px, py + 0.1f, pz, 5, 2.2f, 0.88f, 0.84f, 0.72f, gravity = -3f)
            }
            jumpPressed = false
            vy -= 24f * dt
            if (!isCreative) {
                energy = (energy + dt * 10f).coerceAtMost(maxEnergy)
            }
        }

        // Integrate position with boulder sliding + energy gate + perimeter collisions
        val rawNextX = px + vx * dt
        val rawNextZ = pz + vz * dt
        val bound = world.worldHalfSize - 4.2f
        var nextX = rawNextX.coerceIn(-bound, bound)
        var nextZ = rawNextZ.coerceIn(-bound, bound)
        var hitBoundary = (rawNextX != nextX || rawNextZ != nextZ)
        var hitObstacle = false

        // Boulder collisions with smooth wall sliding & pushing
        for (b in boulders) {
            if (b.progress < 0.9f) {
                val dx = nextX - b.x
                val dz = nextZ - b.z
                val dist = hypot(dx, dz)
                val minDist = b.def.radius + 0.72f
                if (dist < minDist && py < b.y + 2.25f) {
                    if (ridingCat == InventionCategory.PUSHER) {
                        pushBoulder(b, dt * (riding.pushForce.toFloat().coerceAtLeast(8f) * 0.085f))
                        pushingTimer = 0.25f
                    }
                    // Smooth push-out so character glides around boulder instead of hard-locking
                    val nx = if (dist > 0.01f) dx / dist else 0f
                    val nz = if (dist > 0.01f) dz / dist else 1f
                    nextX = b.x + nx * minDist
                    nextZ = b.z + nz * minDist
                    hitObstacle = true
                }
            }
        }

        // Energy gate solid barrier until linked clue discovered (or player flies over!)
        for (g in world.energyGates) {
            val unlocked = g.linkedClueId in discoveredClues
            if (!unlocked && py < g.y + 4.0f) {
                if (abs(nextX - g.x) < g.width * 0.5f && abs(nextZ - g.z) < 0.75f) {
                    nextZ = if (pz >= g.z) g.z + 0.8f else g.z - 0.8f
                    hitObstacle = true
                    if (nowMs - lastGateWarnMs > 2800L) {
                        lastGateWarnMs = nowMs
                        showToast("Energy Gate locked! Scan the Clue Holocron or fly over.")
                    }
                }
            }
        }

        // If cruising into a blocking obstacle/border, disengage cruise cleanly so player doesn't run in place
        if (cruiseActive && (hitBoundary || (hitObstacle && ridingCat != InventionCategory.PUSHER))) {
            cruiseActive = false
            vx = 0f; vz = 0f
            showToast("Path blocked — Auto-Run paused.", 2.2f)
        }

        px = nextX
        pz = nextZ
        py += vy * dt

        val floorY = getLocalEffectiveSurfaceHeight(px, pz, py)
        if (py <= floorY) {
            if (!isGrounded && vy < -4.5f) {
                squashY = 0.78f
                spawnBurst(px, floorY + 0.1f, pz, 4, 1.8f, 0.82f, 0.78f, 0.66f, gravity = -2.5f)
            }
            py = floorY
            vy = 0f
            isGrounded = true
        }

        // Sync mounted invention visually with player
        if (riding != null && (ridingCat == InventionCategory.FLYER || ridingCat == InventionCategory.VEHICLE || ridingCat == InventionCategory.PUSHER)) {
            deployedInventions = deployedInventions.map { inv ->
                if (inv.id == riding.id) {
                    inv.copy(x = px.toDouble(), y = py.toDouble(), z = pz.toDouble(), rotationY = yawDeg.toDouble())
                } else inv
            }
        }

        // Autonomous ROBOT companion moves toward nearest unclaimed treasure
        val myRobot = deployedInventions.firstOrNull {
            it.ownerId == localUid && safeCategory(it.category) == InventionCategory.ROBOT && it.active
        }
        if (myRobot != null) {
            val targetTreasure = world.treasures.firstOrNull { !isTreasureClaimed(it.id) }
            val goalX = targetTreasure?.x ?: (px + 2.5f)
            val goalZ = targetTreasure?.z ?: (pz + 2.5f)
            val curX = myRobot.x.toFloat()
            val curZ = myRobot.z.toFloat()
            val dx = goalX - curX
            val dz = goalZ - curZ
            val d = hypot(dx, dz)
            if (d > 2.2f) {
                val rSpeed = (4.5f + myRobot.speedBonus.toFloat() * 0.42f) * dt
                val nx = curX + (dx / d) * rSpeed
                val nz = curZ + (dz / d) * rSpeed
                val ny = world.getTerrainHeight(nx, nz) + 0.1f
                val rYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                robotPos = Vec3(nx, ny, nz)
                deployedInventions = deployedInventions.map { inv ->
                    if (inv.id == myRobot.id) inv.copy(x = nx.toDouble(), y = ny.toDouble(), z = nz.toDouble(), rotationY = rYaw.toDouble()) else inv
                }
            } else {
                robotPos = Vec3(curX, myRobot.y.toFloat(), curZ)
            }
        }

        // Keep holographic preview locked to world coordinates as player cruises
        placementPreview?.let { refreshPlacementPreview(it.blueprint) }

        // Advance particles
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.vy += p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
        }

        updateNearbyPrompt(myRobot)

        syncClock += dt
        val shouldSyncNetwork = syncClock >= 0.25f
        if (shouldSyncNetwork) syncClock = 0f
        return shouldSyncNetwork
    }

    private fun pushBoulder(b: LocalBoulderState, deltaProgress: Float) {
        val prev = b.progress
        b.progress = (b.progress + deltaProgress).coerceIn(0f, 1f)
        b.x = b.def.homeX + (b.def.targetX - b.def.homeX) * b.progress
        b.z = b.def.homeZ + (b.def.targetZ - b.def.homeZ) * b.progress
        b.y = world.getTerrainHeight(b.x, b.z) + 1.15f
        if (b.progress > prev) {
            spawnBurst(b.x, b.y - 0.6f, b.z, 3, 2.2f, 0.72f, 0.62f, 0.52f, gravity = -3.5f)
        }
        if (b.progress >= 0.95f && prev < 0.95f) {
            showToast("Vault path cleared!")
            soundEngine.playPush()
            spawnBurst(b.x, b.y, b.z, 12, 4.2f, 0.96f, 0.76f, 0.34f, gravity = -4f)
        }
        onBoulderUpdated?.invoke(b.def.id, b.x, b.y, b.z, b.progress)
    }

    fun isTreasureClaimed(id: String): Boolean =
        id in localClaimedTreasures || id in remoteClaimedTreasures

    private fun updateNearbyPrompt(myRobot: DeployedInvention?) {
        nearbyAction = NearbyAction.NONE
        nearbyPrompt = ""
        nearbyTargetId = ""
        nearbyInvention = null

        val robotReachBonus = if (myRobot != null) 2.8f else 0f
        val myRobotPos = robotPos

        for (t in world.treasures) {
            if (isTreasureClaimed(t.id)) continue
            val dPlayer = dist3(px, py, pz, t.x, t.y, t.z)
            val dRobot = myRobotPos?.let { dist3(it.x, it.y, it.z, t.x, t.y, t.z) } ?: 999f
            if (dPlayer <= 3.8f + robotReachBonus || dRobot <= 3.6f) {
                nearbyAction = NearbyAction.CLAIM_TREASURE
                nearbyPrompt = "Claim ${t.name}"
                nearbyTargetId = t.id
                return
            }
        }

        for (c in world.clues) {
            if (c.id in discoveredClues) continue
            if (dist3(px, py, pz, c.x, c.y, c.z) <= 3.8f) {
                nearbyAction = NearbyAction.READ_CLUE
                nearbyPrompt = "Scan Clue Holocron"
                nearbyTargetId = c.id
                return
            }
        }

        val hasPusherNearby = mountedInvention?.let { safeCategory(it.category) == InventionCategory.PUSHER } == true ||
            deployedInventions.any { it.ownerId == localUid && safeCategory(it.category) == InventionCategory.PUSHER }
        for (b in boulders) {
            if (b.progress < 0.9f && hypot(px - b.x, pz - b.z) <= 4.5f) {
                nearbyAction = NearbyAction.PUSH_BOULDER
                nearbyPrompt = if (hasPusherNearby) "Push Boulder Aside" else "Need PUSHER Invention!"
                nearbyTargetId = b.def.id
                return
            }
        }

        val myDistractor = deployedInventions.firstOrNull {
            it.ownerId == localUid && safeCategory(it.category) == InventionCategory.DISTRACTOR &&
                hypot(px - it.x.toFloat(), pz - it.z.toFloat()) <= 6.5f
        }
        if (myDistractor != null) {
            nearbyAction = NearbyAction.PULSE_DISTRACTOR
            nearbyPrompt = "Trigger ${myDistractor.name}"
            nearbyInvention = myDistractor
            return
        }

        val riding = mountedInvention
        if (riding != null) {
            nearbyAction = NearbyAction.DISMOUNT_INVENTION
            nearbyPrompt = "Exit ${riding.name}"
            nearbyInvention = riding
            return
        }

        val nearestRideable = deployedInventions.firstOrNull { inv ->
            val cat = safeCategory(inv.category)
            (cat == InventionCategory.FLYER || cat == InventionCategory.VEHICLE || cat == InventionCategory.PUSHER) &&
                hypot(px - inv.x.toFloat(), pz - inv.z.toFloat()) <= 4.8f
        }
        if (nearestRideable != null) {
            nearbyAction = NearbyAction.MOUNT_INVENTION
            nearbyPrompt = "Pilot ${nearestRideable.name}"
            nearbyInvention = nearestRideable
        }
    }

    fun triggerPrimaryAction() {
        when (nearbyAction) {
            NearbyAction.CLAIM_TREASURE -> {
                val id = nearbyTargetId
                if (id.isNotBlank() && !isTreasureClaimed(id)) {
                    localClaimedTreasures.add(id)
                    localTreasuresClaimed++
                    celebrateTimer = 1.2f
                    if (!isCreative) scrap = (scrap + 30).coerceAtMost(240)
                    val t = world.treasures.firstOrNull { it.id == id }
                    val tName = t?.name ?: "Treasure"
                    if (t != null) {
                        spawnBurst(t.x, t.y + 1.2f, t.z, 22, 5.2f, 1.0f, 0.86f, 0.25f, gravity = -3.8f)
                    }
                    soundEngine.playTreasure()
                    showToast("Collected $tName!")
                    val totalClaimed = (localClaimedTreasures + remoteClaimedTreasures).size
                    onTreasureClaimed?.invoke(id, localTreasuresClaimed, totalClaimed)
                }
            }
            NearbyAction.READ_CLUE -> {
                val id = nearbyTargetId
                val clue = world.clues.firstOrNull { it.id == id } ?: return
                discoveredClues.add(id)
                if (!isCreative) scrap = (scrap + 20).coerceAtMost(240)
                spawnBurst(clue.x, clue.y + 1.6f, clue.z, 18, 4.4f, 0.18f, 0.92f, 0.86f, gravity = -1.2f)
                soundEngine.playClue()
                showToast(clue.message, 4.2f)
                onClueDiscovered?.invoke(clue.message)
            }
            NearbyAction.PUSH_BOULDER -> {
                val b = boulders.firstOrNull { it.def.id == nearbyTargetId } ?: return
                val pusher = deployedInventions.firstOrNull {
                    it.ownerId == localUid && safeCategory(it.category) == InventionCategory.PUSHER
                }
                if (pusher != null) {
                    pushingTimer = 0.45f
                    pushBoulder(b, 0.36f)
                    soundEngine.playPush()
                    showToast("Pusher rammed the boulder!")
                } else {
                    showToast("Tap INVENT to forge a boulder PUSHER first!")
                }
            }
            NearbyAction.PULSE_DISTRACTOR -> {
                val inv = nearbyInvention ?: return
                if (!isCreative && energy < 15f) {
                    showToast("Need 15 Energy to trigger pulse!")
                    return
                }
                if (!isCreative) energy = (energy - 15f).coerceAtLeast(0f)
                pulseEffectTimer = 1.4f
                pulseOrigin = Vec3(inv.x.toFloat(), inv.y.toFloat() + 1f, inv.z.toFloat())
                pulseRadius = inv.distractRadius.toFloat().coerceAtLeast(9f)
                spawnBurst(pulseOrigin.x, pulseOrigin.y, pulseOrigin.z, 16, 4.8f, 1.0f, 0.48f, 0.28f, gravity = -1f)
                soundEngine.playPulse()
                var slowedCount = 0
                val slowUntil = System.currentTimeMillis() + 4500L
                for (rival in remotePlayers) {
                    if (rival.userId == localUid) continue
                    val d = hypot(rival.x.toFloat() - pulseOrigin.x, rival.z.toFloat() - pulseOrigin.z)
                    if (d <= pulseRadius) {
                        onRivalSlowed?.invoke(rival.userId, slowUntil)
                        slowedCount++
                    }
                }
                showToast(if (slowedCount > 0) "Distracted $slowedCount rival(s)!" else "Sonic decoy pulse fired!")
            }
            NearbyAction.MOUNT_INVENTION -> {
                val inv = nearbyInvention ?: return
                mountedInvention = inv
                showToast("Piloting ${inv.name}!")
                soundEngine.playDeploy()
            }
            NearbyAction.DISMOUNT_INVENTION -> {
                mountedInvention = null
                showToast("Dismounted invention.")
            }
            NearbyAction.NONE -> {
                val anyTreasure = world.treasures.firstOrNull { !isTreasureClaimed(it.id) }
                if (anyTreasure != null) {
                    val d = hypot(px - anyTreasure.x, pz - anyTreasure.z).toInt()
                    showToast("Compass: ${anyTreasure.name} is ${d}m away")
                }
            }
        }
    }

    fun registerDeployedInvention(deployed: DeployedInvention) {
        inventionsDeployedCount++
        val cat = safeCategory(deployed.category)
        if (!isCreative) {
            scrap = (scrap - 15).coerceAtLeast(0)
            energy = (energy - deployed.energyCost.toFloat() * 0.4f).coerceAtLeast(5f)
        }
        deployedInventions = (deployedInventions.filterNot { it.id == deployed.id } + deployed)
        placementPreview = null
        spawnBurst(deployed.x.toFloat(), deployed.y.toFloat() + 1.1f, deployed.z.toFloat(), 20, 4.6f, 0.22f, 0.92f, 0.86f, gravity = -1.6f)
        spawnBurst(deployed.x.toFloat(), deployed.y.toFloat() + 1.2f, deployed.z.toFloat(), 10, 3.6f, 1.0f, 0.82f, 0.28f, gravity = -2.2f)
        if (cat == InventionCategory.FLYER || cat == InventionCategory.VEHICLE || cat == InventionCategory.PUSHER) {
            // Smoothly step player into vehicle/flyer if deployed nearby
            if (hypot(deployed.x.toFloat() - px, deployed.z.toFloat() - pz) <= 6.5f) {
                mountedInvention = deployed
                showToast("Deployed & mounted ${deployed.name}!")
            } else {
                showToast("Deployed ${deployed.name}! Walk close to pilot.")
            }
        } else if (cat == InventionCategory.BRIDGE) {
            showToast("Bridge anchored! Walk straight across.")
        } else if (cat == InventionCategory.ROBOT) {
            robotPos = Vec3(deployed.x.toFloat(), deployed.y.toFloat(), deployed.z.toFloat())
            showToast("${deployed.name} is scouting for treasure!")
        } else {
            showToast("${deployed.name} deployed!")
        }
        soundEngine.playDeploy()
    }

    fun computeDeployCoords(blueprint: InventionBlueprint): Triple<Float, Float, Float> {
        val preview = placementPreview
        if (preview != null && preview.blueprint == blueprint) {
            return Triple(preview.x, preview.y, preview.z)
        }
        val yawRad = (yawDeg * PI / 180.0).toFloat()
        val ahead = when (blueprint.category) {
            InventionCategory.BRIDGE -> (blueprint.bridgeSpan * 0.5f).coerceIn(3f, 6.5f)
            InventionCategory.DISTRACTOR -> 2.8f
            InventionCategory.ROBOT -> 2.2f
            else -> 2.0f
        }
        val tx = (px + sin(yawRad) * ahead).coerceIn(-world.worldHalfSize + 5f, world.worldHalfSize - 5f)
        val tz = (pz + cos(yawRad) * ahead).coerceIn(-world.worldHalfSize + 5f, world.worldHalfSize - 5f)
        val ty = if (blueprint.category == InventionCategory.BRIDGE) {
            maxOf(py, world.waterLevel + 0.55f)
        } else {
            maxOf(world.getTerrainHeight(tx, tz), world.waterLevel + 0.1f)
        }
        return Triple(tx, ty, tz)
    }

    fun buildHudSnapshot(markers: List<ProjectedMarker>): HudSnapshot {
        val p = placementPreview
        return HudSnapshot(
            energy = energy,
            maxEnergy = maxEnergy,
            scrap = scrap,
            treasuresCollected = localTreasuresClaimed,
            teamTreasures = (localClaimedTreasures + remoteClaimedTreasures).size,
            targetTreasures = targetTreasures,
            cluesFound = discoveredClues.size,
            totalClues = world.clues.size,
            elapsedSec = elapsedSecFloat.toInt(),
            ridingName = mountedInvention?.name.orEmpty(),
            ridingCategory = mountedInvention?.let { safeCategory(it.category) },
            nearbyPrompt = nearbyPrompt,
            nearbyActionType = nearbyAction,
            activeToast = toastText,
            isSlowed = System.currentTimeMillis() < slowUntilMs,
            isCreative = isCreative,
            isCruising = cruiseActive,
            speedMps = hypot(vx, vz),
            playerX = px,
            playerZ = pz,
            playerYaw = yawDeg,
            placementActive = p != null,
            placementValid = p?.valid ?: true,
            placementStatus = p?.statusText.orEmpty(),
            placementDistance = p?.distanceFromPlayer ?: 0f,
            placementRotation = p?.rotationY ?: 0f,
            markers = markers,
        )
    }

    private fun lerpAngleDeg(current: Float, target: Float, t: Float): Float {
        return current + angleDiffDeg(current, target) * t
    }

    private fun angleDiffDeg(a: Float, b: Float): Float {
        var diff = (b - a) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    private fun dist3(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float): Float {
        val dx = x2 - x1; val dy = y2 - y1; val dz = z2 - z1
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}
