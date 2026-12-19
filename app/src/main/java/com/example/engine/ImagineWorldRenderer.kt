package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.HatStyle
import com.example.model.InventionCategory
import com.example.model.InventionPart
import com.example.model.PartAnim
import com.example.model.PartShape
import com.example.model.WorldBiome
import com.example.model.safeCategory
import com.example.model.safeHat
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class ImagineWorldRenderer(
    private val simulation: GameSimulation,
    private val onHudUpdate: (HudSnapshot) -> Unit,
) : GLSurfaceView.Renderer {

    private var program = 0
    private var mvpHandle = 0
    private var modelHandle = 0
    private var posHandle = 0
    private var normalHandle = 0
    private var colorHandle = 0
    private var tintHandle = 0
    private var fogColorHandle = 0
    private var fogDensityHandle = 0
    private var sunColorHandle = 0
    private var ambientHandle = 0
    private var groundBounceHandle = 0
    private var skyTopHandle = 0
    private var skyMidHandle = 0
    private var skyHorizonHandle = 0
    private var lightDirHandle = 0
    private var camPosHandle = 0
    private var emissiveHandle = 0
    private var timeHandle = 0
    private var alphaHandle = 0
    private var matModeHandle = 0
    private var auroraHandle = 0

    // Cached meshes
    private lateinit var skyDomeMesh: MeshData
    private lateinit var cloudMesh: MeshData
    private lateinit var shadowDiscMesh: MeshData
    private lateinit var terrainMesh: MeshData
    private lateinit var waterMesh: MeshData
    private lateinit var cubeMesh: MeshData
    private lateinit var cylinderMesh: MeshData
    private lateinit var coneMesh: MeshData
    private lateinit var sphereMesh: MeshData
    private lateinit var rotorMesh: MeshData
    private lateinit var wheelMesh: MeshData
    private lateinit var bridgeDeckMesh: MeshData
    private lateinit var pineMesh: MeshData
    private lateinit var roundTreeMesh: MeshData
    private lateinit var shrubMesh: MeshData
    private lateinit var pillarMesh: MeshData
    private lateinit var ruinWallMesh: MeshData
    private lateinit var archMesh: MeshData
    private lateinit var campPlatformMesh: MeshData
    private lateinit var bridgeStubMesh: MeshData
    private lateinit var lanternMesh: MeshData
    private lateinit var crystalMesh: MeshData
    private lateinit var chestMesh: MeshData
    private lateinit var clueMesh: MeshData
    private lateinit var boulderMesh: MeshData

    // Pre-placed drifting cloud anchors
    private val clouds = listOf(
        Triple(-36f, 26f, -32f),
        Triple(12f, 29f, -44f),
        Triple(40f, 25f, -18f),
        Triple(-26f, 27f, 16f),
        Triple(28f, 30f, 24f),
        Triple(-4f, 32f, 4f),
        Triple(8f, 24f, 40f),
        Triple(-42f, 28f, -2f),
    )

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempVec = FloatArray(4)
    private val outVec = FloatArray(4)

    // Smoothed camera state
    private var camX = 0f
    private var camY = 12f
    private var camZ = 38f
    private var lookX = 0f
    private var lookY = 2f
    private var lookZ = 24f
    private var screenW = 1
    private var screenH = 1
    private var lastFrameNs = 0L
    private var hudAccum = 0f
    private var animTime = 0f

    var onNetworkSyncTick: (() -> Unit)? = null

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val p = simulation.world.palette
        GLES20.glClearColor(p.skyHorizon[0], p.skyHorizon[1], p.skyHorizon[2], 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }

        mvpHandle = GLES20.glGetUniformLocation(program, "uMVP")
        modelHandle = GLES20.glGetUniformLocation(program, "uModel")
        posHandle = GLES20.glGetAttribLocation(program, "aPosition")
        normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        colorHandle = GLES20.glGetAttribLocation(program, "aColor")
        tintHandle = GLES20.glGetUniformLocation(program, "uTint")
        fogColorHandle = GLES20.glGetUniformLocation(program, "uFogColor")
        fogDensityHandle = GLES20.glGetUniformLocation(program, "uFogDensity")
        sunColorHandle = GLES20.glGetUniformLocation(program, "uSunColor")
        ambientHandle = GLES20.glGetUniformLocation(program, "uAmbientColor")
        groundBounceHandle = GLES20.glGetUniformLocation(program, "uGroundBounce")
        skyTopHandle = GLES20.glGetUniformLocation(program, "uSkyTop")
        skyMidHandle = GLES20.glGetUniformLocation(program, "uSkyMid")
        skyHorizonHandle = GLES20.glGetUniformLocation(program, "uSkyHorizon")
        lightDirHandle = GLES20.glGetUniformLocation(program, "uLightDir")
        camPosHandle = GLES20.glGetUniformLocation(program, "uCamPos")
        emissiveHandle = GLES20.glGetUniformLocation(program, "uEmissive")
        timeHandle = GLES20.glGetUniformLocation(program, "uTime")
        alphaHandle = GLES20.glGetUniformLocation(program, "uAlpha")
        matModeHandle = GLES20.glGetUniformLocation(program, "uMatMode")
        auroraHandle = GLES20.glGetUniformLocation(program, "uAurora")

        skyDomeMesh = GlMeshLibrary.buildSkyDome()
        cloudMesh = GlMeshLibrary.buildCloudCluster()
        shadowDiscMesh = GlMeshLibrary.buildShadowDisc()
        terrainMesh = GlMeshLibrary.buildTerrainMesh(simulation.world)
        waterMesh = GlMeshLibrary.buildWaterMesh(simulation.world)
        cubeMesh = GlMeshLibrary.buildUnitCube()
        cylinderMesh = GlMeshLibrary.buildUnitCylinder()
        coneMesh = GlMeshLibrary.buildUnitCone()
        sphereMesh = GlMeshLibrary.buildUnitSphere()
        rotorMesh = GlMeshLibrary.buildRotorMesh()
        wheelMesh = GlMeshLibrary.buildWheelMesh()
        bridgeDeckMesh = GlMeshLibrary.buildBridgeDeckMesh()
        pineMesh = GlMeshLibrary.buildPineTree()
        roundTreeMesh = GlMeshLibrary.buildRoundTree()
        shrubMesh = GlMeshLibrary.buildShrub()
        pillarMesh = GlMeshLibrary.buildPillar()
        ruinWallMesh = GlMeshLibrary.buildRuinWall()
        archMesh = GlMeshLibrary.buildArch()
        campPlatformMesh = GlMeshLibrary.buildCampPlatform()
        bridgeStubMesh = GlMeshLibrary.buildBridgeStub()
        lanternMesh = GlMeshLibrary.buildLanternPost()
        crystalMesh = GlMeshLibrary.buildCrystal()
        chestMesh = GlMeshLibrary.buildTreasureChest()
        clueMesh = GlMeshLibrary.buildClueHolocron()
        boulderMesh = GlMeshLibrary.buildBoulder()

        camX = simulation.px
        camY = simulation.py + 8f
        camZ = simulation.pz + 14f
        lookX = simulation.px
        lookY = simulation.py + 1.8f
        lookZ = simulation.pz
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, screenW, screenH)
        val aspect = screenW.toFloat() / screenH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 58f, aspect, 0.4f, 195f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
        lastFrameNs = nowNs
        animTime += dt

        val shouldSync = simulation.step(dt)
        if (shouldSync) onNetworkSyncTick?.invoke()

        // Smooth dynamic third-person camera orbit (wider when flying, driving fast, or placing inventions!)
        val ridingCat = simulation.mountedInvention?.let { safeCategory(it.category) }
        val placement = simulation.placementPreview
        val camDist = when {
            placement != null -> 15.6f + (placement.distanceFromPlayer * 0.25f).coerceAtMost(4f)
            ridingCat == InventionCategory.FLYER -> 16.0f
            ridingCat == InventionCategory.VEHICLE -> 13.8f
            simulation.isInventionPanelOpen -> 13.0f
            else -> 11.4f
        }
        val yawRad = (simulation.camYawOffsetDeg * PI / 180.0).toFloat()
        val pitchOffset = if (placement != null) 8f else if (simulation.isInventionPanelOpen) 4f else 0f
        val pitchRad = ((simulation.camPitchDeg + pitchOffset).coerceIn(10f, 56f) * PI / 180.0).toFloat()

        // Shift look target toward holographic ghost during direct placement, or upward slightly when bottom panel is open
        val targetLookX = if (placement != null) (simulation.px * 0.45f + placement.x * 0.55f) else simulation.px
        val targetLookZ = if (placement != null) (simulation.pz * 0.45f + placement.z * 0.55f) else simulation.pz
        val targetLookY = if (placement != null) {
            (simulation.py + placement.y) * 0.5f + 1.4f
        } else if (simulation.isInventionPanelOpen) {
            simulation.py + 0.8f
        } else {
            simulation.py + 1.75f
        }

        val targetCamX = targetLookX + sin(yawRad) * cos(pitchRad) * camDist
        val targetCamZ = targetLookZ + cos(yawRad) * cos(pitchRad) * camDist
        val targetCamY = targetLookY + 1.4f + sin(pitchRad) * camDist

        val lerp = (dt * 7.2f).coerceIn(0.05f, 1f)
        camX += (targetCamX - camX) * lerp
        camY += (targetCamY - camY) * lerp
        camZ += (targetCamZ - camZ) * lerp
        lookX += (targetLookX - lookX) * lerp
        lookY += (targetLookY - lookY) * lerp
        lookZ += (targetLookZ - lookZ) * lerp

        val groundAtCam = simulation.world.getTerrainHeight(camX, camZ) + 1.8f
        if (camY < groundAtCam) camY = groundAtCam

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val p = simulation.world.palette
        GLES20.glClearColor(p.skyHorizon[0], p.skyHorizon[1], p.skyHorizon[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        GLES20.glUseProgram(program)
        GLES20.glUniform3fv(fogColorHandle, 1, p.fogColor, 0)
        GLES20.glUniform1f(fogDensityHandle, 0.0102f)
        GLES20.glUniform3fv(sunColorHandle, 1, p.sunColor, 0)
        GLES20.glUniform3fv(ambientHandle, 1, p.ambientColor, 0)
        GLES20.glUniform3fv(groundBounceHandle, 1, p.groundBounce, 0)
        GLES20.glUniform3fv(skyTopHandle, 1, p.skyTop, 0)
        GLES20.glUniform3fv(skyMidHandle, 1, p.skyMid, 0)
        GLES20.glUniform3fv(skyHorizonHandle, 1, p.skyHorizon, 0)
        GLES20.glUniform3f(lightDirHandle, 0.48f, 0.72f, 0.36f)
        GLES20.glUniform3f(camPosHandle, camX, camY, camZ)
        GLES20.glUniform1f(timeHandle, animTime)
        GLES20.glUniform1f(auroraHandle, if (simulation.biome == WorldBiome.AURORA_PEAKS) 1f else 0f)

        // 0. Sky Dome (depth write off so everything sits in front)
        GLES20.glDepthMask(false)
        setMat(mode = 5, alpha = 1f)
        drawMesh(skyDomeMesh, camX, camY - 12f, camZ, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0f)
        GLES20.glDepthMask(true)

        // 0b. Drifting Volumetric-style Cloud Clusters
        setMat(mode = 0, alpha = 0.88f)
        val cc = p.cloudColor
        clouds.forEachIndexed { i, (cx, cy, cz) ->
            val driftX = ((cx + animTime * (0.45f + (i % 3) * 0.14f) + 60f) % 120f) - 60f
            val scale = 0.9f + (i % 3) * 0.38f
            drawMesh(cloudMesh, driftX, cy, cz, i * 32f, scale, scale * 0.78f, scale, cc[0], cc[1], cc[2], 0.38f)
        }

        // 1. Terrain (smooth vertex normals + procedural micro-detail grain)
        setMat(mode = 1, alpha = 1f)
        drawMesh(terrainMesh, 0f, 0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0f)

        // 2. World Props & Environmental Storytelling
        setMat(mode = 0, alpha = 1f)
        for (prop in simulation.world.props) {
            val rgb = GlMeshLibrary.parseHexRgb(prop.colorHex)
            val mesh = when (prop.type) {
                PropType.PINE_TREE -> pineMesh
                PropType.ROUND_TREE -> roundTreeMesh
                PropType.SHRUB -> shrubMesh
                PropType.PILLAR -> pillarMesh
                PropType.RUIN_WALL -> ruinWallMesh
                PropType.ARCH -> archMesh
                PropType.CAMP_PLATFORM -> campPlatformMesh
                PropType.BRIDGE_STUB -> bridgeStubMesh
                PropType.LANTERN_POST -> lanternMesh
                PropType.CRYSTAL -> crystalMesh
                PropType.ROCK -> boulderMesh
            }
            val emissive = when (prop.type) {
                PropType.CRYSTAL -> 0.38f
                PropType.LANTERN_POST -> 0.28f + 0.12f * sin(animTime * 5f + prop.x)
                else -> 0f
            }
            drawMesh(mesh, prop.x, prop.y, prop.z, prop.rotY, prop.scale, prop.scale, prop.scale, rgb[0], rgb[1], rgb[2], emissive)
            if (prop.type == PropType.LANTERN_POST) {
                // Warm flickering lantern flame orb
                val flicker = 0.9f + 0.2f * sin(animTime * 9f + prop.z)
                drawMesh(sphereMesh, prop.x + sin(prop.rotY * PI.toFloat() / 180f) * 0.5f, prop.y + 2.52f * prop.scale, prop.z + cos(prop.rotY * PI.toFloat() / 180f) * 0.5f, 0f, 0.34f * flicker, 0.42f * flicker, 0.34f * flicker, rgb[0], rgb[1], rgb[2], 1.1f)
            }
        }

        // 3. Pushable Boulders
        for (b in simulation.boulders) {
            drawMesh(boulderMesh, b.x, b.y, b.z, b.progress * 110f, b.def.radius, b.def.radius * 0.88f, b.def.radius, 1f, 1f, 1f, 0f)
        }

        // 4. Treasures & Clue Holocrons
        for (t in simulation.world.treasures) {
            if (simulation.isTreasureClaimed(t.id)) continue
            val bob = 0.14f * sin(animTime * 3.0f + t.x)
            val spin = (animTime * 36f) % 360f
            drawMesh(chestMesh, t.x, t.y + bob, t.z, spin, 1.12f, 1.12f, 1.12f, 1f, 1f, 1f, 0.32f)
        }
        for (c in simulation.world.clues) {
            val found = c.id in simulation.discoveredClues
            val spin = (animTime * 54f) % 360f
            val bob = 0.12f * sin(animTime * 2.8f + c.z)
            drawMesh(
                clueMesh, c.x, c.y + bob, c.z, spin, 1f, 1f, 1f,
                if (found) 0.55f else 1f, if (found) 0.68f else 1f, 1f,
                if (found) 0.12f else 0.55f,
            )
        }

        // 5. Deployed 3D AI Inventions
        for (inv in simulation.deployedInventions) {
            if (!inv.active) continue
            drawInventionParts(
                parts = inv.typedParts(),
                worldX = inv.x.toFloat(),
                worldY = inv.y.toFloat(),
                worldZ = inv.z.toFloat(),
                yawDeg = inv.rotationY.toFloat(),
                scale = inv.scale.toFloat(),
                isGhost = false,
                validGhost = true,
            )
        }

        // 6. Local & Remote Articulated Characters
        val localMoveAnim = simulation.animState == "RUN" || simulation.animState == "WALK"
        val localSwing = if (localMoveAnim) sin(simulation.walkCycle) * (if (simulation.animState == "RUN") 38f else 24f) else 0f
        val celebrateHop = if (simulation.celebrateTimer > 0f) kotlin.math.abs(sin(simulation.celebrateTimer * 9f)) * 0.65f else 0f
        drawCharacter(
            x = simulation.px,
            y = simulation.py + celebrateHop + (if (simulation.mountedInvention != null) 0.52f else 0f),
            z = simulation.pz,
            yawDeg = simulation.yawDeg,
            bankDeg = simulation.bankDeg,
            colorHex = simulation.localColorHex,
            hat = simulation.localHat,
            swing = localSwing,
            squashY = simulation.squashY,
            animState = simulation.animState,
            breathPhase = animTime * 2.8f,
        )

        for (rp in simulation.remotePlayers) {
            if (rp.userId == simulation.localUid) continue
            val isMoving = rp.animState == "RUN" || rp.animState == "WALK"
            drawCharacter(
                x = rp.x.toFloat(),
                y = rp.y.toFloat(),
                z = rp.z.toFloat(),
                yawDeg = rp.rotationY.toFloat(),
                bankDeg = 0f,
                colorHex = rp.characterColor,
                hat = safeHat(rp.hatStyle),
                swing = if (isMoving) sin(animTime * 9.5f + rp.x.toFloat()) * 32f else 0f,
                squashY = 1f,
                animState = rp.animState,
                breathPhase = animTime * 2.6f + rp.x.toFloat(),
            )
        }

        // 7. Soft Contact Shadow Decals (drawn before transparent water/FX)
        GLES20.glDepthMask(false)
        setMat(mode = 4, alpha = 0.42f)
        drawShadow(simulation.px, simulation.py, simulation.pz, radius = 0.95f)
        for (rp in simulation.remotePlayers) {
            if (rp.userId == simulation.localUid) continue
            drawShadow(rp.x.toFloat(), rp.y.toFloat(), rp.z.toFloat(), radius = 0.95f)
        }
        for (b in simulation.boulders) {
            drawShadow(b.x, b.y - b.def.radius * 0.4f, b.z, radius = b.def.radius * 1.18f)
        }
        for (t in simulation.world.treasures) {
            if (!simulation.isTreasureClaimed(t.id)) drawShadow(t.x, t.y, t.z, radius = 1.15f)
        }
        for (inv in simulation.deployedInventions) {
            if (!inv.active) continue
            val cat = safeCategory(inv.category)
            val rad = if (cat == InventionCategory.BRIDGE) 3.2f else 1.85f
            drawShadow(inv.x.toFloat(), inv.y.toFloat(), inv.z.toFloat(), radius = rad)
        }
        for (prop in simulation.world.props) {
            if (!prop.castShadow) continue
            val rad = when (prop.type) {
                PropType.PINE_TREE, PropType.ROUND_TREE -> 1.85f * prop.scale
                PropType.ARCH -> 3.6f * prop.scale
                PropType.PILLAR -> 1.1f * prop.scale
                PropType.CRYSTAL -> 1.25f * prop.scale
                PropType.RUIN_WALL -> 2.8f * prop.scale
                PropType.ROCK -> 1.15f * prop.scale
                PropType.LANTERN_POST -> 0.55f * prop.scale
                else -> 0.9f * prop.scale
            }
            drawShadow(prop.x, prop.y, prop.z, radius = rad)
        }
        GLES20.glDepthMask(true)

        // 8. Animated Fresnel Water Plane (semi-transparent with shimmering dual-wave ripples)
        GLES20.glDepthMask(false)
        setMat(mode = 2, alpha = 0.80f)
        drawMesh(waterMesh, 0f, 0.03f * sin(animTime * 2.1f), 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0.08f)

        // 9. Energy Gates & Treasure Light Beacons
        setMat(mode = 6, alpha = 0.55f)
        for (g in simulation.world.energyGates) {
            val unlocked = g.linkedClueId in simulation.discoveredClues
            if (!unlocked) {
                val pulse = 0.55f + 0.35f * sin(animTime * 5.2f)
                drawMesh(cubeMesh, g.x, g.y + 2.3f, g.z, 0f, g.width, 4.4f, 0.22f, 0.16f, 0.88f, 0.96f, pulse)
            }
        }
        setMat(mode = 6, alpha = 0.30f)
        for (t in simulation.world.treasures) {
            if (simulation.isTreasureClaimed(t.id)) continue
            val beamRadius = if (simulation.discoveredClues.isNotEmpty()) 0.34f else 0.18f
            drawMesh(cylinderMesh, t.x, t.y + 8.5f, t.z, 0f, beamRadius, 16f, beamRadius, 1f, 0.86f, 0.30f, 0.95f)
        }

        // 10. Distractor Sonic Pulse Ring
        if (simulation.pulseEffectTimer > 0f) {
            val progress = 1f - (simulation.pulseEffectTimer / 1.4f)
            val r = simulation.pulseRadius * progress
            setMat(mode = 6, alpha = (1f - progress) * 0.72f)
            drawMesh(cylinderMesh, simulation.pulseOrigin.x, simulation.pulseOrigin.y, simulation.pulseOrigin.z, 0f, r * 2f, 0.22f, r * 2f, 1f, 0.42f, 0.26f, 1.0f)
        }

        // 11. Direct 3D Holographic Placement Ghost Preview!
        if (placement != null) {
            val valid = placement.valid
            val gr = if (valid) 0.16f else 1.0f
            val gg = if (valid) 0.95f else 0.34f
            val gb = if (valid) 0.86f else 0.28f

            // Ground placement ring + radius guide for Robot/Distractor/Bridge
            setMat(mode = 3, alpha = 0.55f)
            val guideRadius = when (placement.blueprint.category) {
                InventionCategory.DISTRACTOR -> placement.blueprint.distractRadius.coerceAtLeast(8f) * 2f
                InventionCategory.ROBOT -> 5.8f
                InventionCategory.BRIDGE -> placement.blueprint.bridgeSpan.coerceAtLeast(8f) * 0.9f
                else -> 3.6f
            }
            drawMesh(cylinderMesh, placement.x, placement.y + 0.08f, placement.z, placement.rotationY, guideRadius, 0.08f, guideRadius, gr, gg, gb, 0.85f)
            // Vertical placement anchor beacon
            drawMesh(cylinderMesh, placement.x, placement.y + 3.2f, placement.z, 0f, 0.12f, 6.2f, 0.12f, gr, gg, gb, 0.95f)

            // Full articulated 3D holographic ghost of the AI invention
            setMat(mode = 3, alpha = 0.72f)
            drawInventionParts(
                parts = placement.blueprint.parts,
                worldX = placement.x,
                worldY = placement.y + 0.12f * sin(animTime * 4f),
                worldZ = placement.z,
                yawDeg = placement.rotationY,
                scale = 1.0f,
                isGhost = true,
                validGhost = valid,
            )
        }

        // 12. Live 3D Particles (dust, sparkles, splashes, ambient fireflies/embers)
        setMat(mode = 6, alpha = 0.9f)
        for (pt in simulation.particles) {
            if (!pt.active) continue
            val ratio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            GLES20.glUniform1f(alphaHandle, ratio * 0.9f)
            val s = pt.size * (0.45f + 0.55f * ratio)
            drawMesh(sphereMesh, pt.x, pt.y, pt.z, 0f, s, s, s, pt.r, pt.g, pt.b, 0.95f)
        }

        GLES20.glDepthMask(true)
        setMat(mode = 0, alpha = 1f)

        // Emit screen-space HUD markers at ~16 Hz
        hudAccum += dt
        if (hudAccum >= 0.062f) {
            hudAccum = 0f
            val markers = collectProjectedMarkers()
            onHudUpdate(simulation.buildHudSnapshot(markers))
        }
    }

    private fun setMat(mode: Int, alpha: Float) {
        GLES20.glUniform1i(matModeHandle, mode)
        GLES20.glUniform1f(alphaHandle, alpha)
    }

    private fun drawShadow(x: Float, y: Float, z: Float, radius: Float) {
        val groundY = simulation.world.getTerrainHeight(x, z).coerceAtLeast(simulation.world.waterLevel + 0.02f)
        val alt = (y - groundY).coerceAtLeast(0f)
        val scale = radius * (1f + alt * 0.08f).coerceAtMost(1.8f)
        val alpha = (0.44f / (1f + alt * 0.16f)).coerceIn(0.08f, 0.44f)
        GLES20.glUniform1f(alphaHandle, alpha)
        drawMesh(shadowDiscMesh, x, groundY + 0.05f, z, 0f, scale, 1f, scale, 0f, 0f, 0f, 0f)
    }

    private fun drawCharacter(
        x: Float, y: Float, z: Float,
        yawDeg: Float,
        bankDeg: Float,
        colorHex: String,
        hat: HatStyle,
        swing: Float,
        squashY: Float,
        animState: String,
        breathPhase: Float,
    ) {
        val outfit = GlMeshLibrary.parseHexRgb(colorHex)
        val skinR = 0.96f; val skinG = 0.80f; val skinB = 0.65f
        val bootR = 0.24f; val bootG = 0.17f; val bootB = 0.13f
        val pantR = 0.18f; val pantG = 0.24f; val pantB = 0.34f
        val breathBob = if (animState == "IDLE") sin(breathPhase) * 0.03f else 0f
        val strideBob = if (animState == "RUN" || animState == "WALK") kotlin.math.abs(sin(simulation.walkCycle)) * 0.09f else 0f
        val leanDeg = when (animState) {
            "RUN" -> 11f
            "PUSH" -> 22f
            "FLY" -> 14f
            "WALK" -> 4f
            else -> 0f
        }
        val isSeated = animState == "RIDE" || animState == "IDLE_RIDE" || animState == "FLY" || animState == "HOVER"
        val legSwing = if (isSeated) 42f else swing
        val armSwing = if (animState == "PUSH") -68f else if (isSeated) -46f else -swing * 0.9f
        val by = y + breathBob + strideBob

        // Left & Right Legs + Boots
        drawCharPart(x, by + 0.48f * squashY, z, yawDeg, leanDeg, bankDeg, -0.18f, 0f, 0f, legSwing, 0.21f, 0.44f * squashY, 0.22f, pantR, pantG, pantB, cylinder = true)
        drawCharPart(x, by + 0.14f, z, yawDeg, leanDeg, bankDeg, -0.18f, 0f, 0.04f, legSwing * 0.4f, 0.24f, 0.18f, 0.32f, bootR, bootG, bootB)
        drawCharPart(x, by + 0.48f * squashY, z, yawDeg, leanDeg, bankDeg, 0.18f, 0f, 0f, -legSwing, 0.21f, 0.44f * squashY, 0.22f, pantR, pantG, pantB, cylinder = true)
        drawCharPart(x, by + 0.14f, z, yawDeg, leanDeg, bankDeg, 0.18f, 0f, 0.04f, -legSwing * 0.4f, 0.24f, 0.18f, 0.32f, bootR, bootG, bootB)

        // Utility Belt & Brass Buckle
        drawCharPart(x, by + 0.78f * squashY, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.72f, 0.13f, 0.46f, 0.34f, 0.22f, 0.14f)
        drawCharPart(x, by + 0.78f * squashY, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0.24f, 0f, 0.18f, 0.14f, 0.08f, 0.98f, 0.80f, 0.24f)

        // Tailored Tunic Torso + Shoulder Pads
        drawCharPart(x, by + 1.14f * squashY, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.70f, 0.66f * squashY, 0.42f, outfit[0], outfit[1], outfit[2])
        drawCharPart(x, by + 1.44f * squashY, z, yawDeg, leanDeg, bankDeg, -0.39f, 0f, 0f, 0f, 0.26f, 0.18f, 0.32f, outfit[0] * 0.85f, outfit[1] * 0.85f, outfit[2] * 0.85f, sphere = true)
        drawCharPart(x, by + 1.44f * squashY, z, yawDeg, leanDeg, bankDeg, 0.39f, 0f, 0f, 0f, 0.26f, 0.18f, 0.32f, outfit[0] * 0.85f, outfit[1] * 0.85f, outfit[2] * 0.85f, sphere = true)

        // Detailed Explorer Backpack + Bedroll + Glowing Energy Canister
        drawCharPart(x, by + 1.18f * squashY, z, yawDeg, leanDeg, bankDeg, 0f, 0f, -0.31f, 0f, 0.50f, 0.56f, 0.26f, 0.64f, 0.38f, 0.18f)
        drawCharPart(x, by + 1.50f * squashY, z, yawDeg, leanDeg, bankDeg, 0f, 0f, -0.31f, 0f, 0.54f, 0.16f, 0.18f, 0.82f, 0.68f, 0.44f, cylinder = true)
        drawCharPart(x, by + 1.18f * squashY, z, yawDeg, leanDeg, bankDeg, 0f, 0f, -0.45f, 0f, 0.14f, 0.34f, 0.12f, 0.18f, 0.92f, 0.86f, emissive = 0.72f)

        // Arms & Gloves
        drawCharPart(x, by + 1.14f * squashY, z, yawDeg, leanDeg, bankDeg, -0.46f, 0f, 0f, armSwing, 0.19f, 0.52f, 0.19f, outfit[0] * 0.9f, outfit[1] * 0.9f, outfit[2] * 0.9f, cylinder = true)
        drawCharPart(x, by + 1.14f * squashY, z, yawDeg, leanDeg, bankDeg, 0.46f, 0f, 0f, if (isSeated || animState == "PUSH") armSwing else -armSwing, 0.19f, 0.52f, 0.19f, outfit[0] * 0.9f, outfit[1] * 0.9f, outfit[2] * 0.9f, cylinder = true)

        // Neck + Sculpted Head + Expressive Eyes
        drawCharPart(x, by + 1.56f * squashY, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.22f, 0.14f, 0.22f, skinR * 0.92f, skinG * 0.92f, skinB * 0.92f, cylinder = true)
        drawCharPart(x, by + 1.84f * squashY, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.58f, 0.56f, 0.56f, skinR, skinG, skinB, sphere = true)
        // Eyes facing forward (+Z local)
        drawCharPart(x, by + 1.86f * squashY, z, yawDeg, leanDeg, bankDeg, -0.11f, 0f, 0.25f, 0f, 0.08f, 0.09f, 0.05f, 0.09f, 0.11f, 0.16f, sphere = true)
        drawCharPart(x, by + 1.86f * squashY, z, yawDeg, leanDeg, bankDeg, 0.11f, 0f, 0.25f, 0f, 0.08f, 0.09f, 0.05f, 0.09f, 0.11f, 0.16f, sphere = true)

        // Ornate Multi-Part Hats
        val hy = by + 2.08f * squashY
        when (hat) {
            HatStyle.EXPLORER -> {
                drawCharPart(x, hy - 0.02f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.86f, 0.07f, 0.86f, 0.44f, 0.28f, 0.14f, cylinder = true)
                drawCharPart(x, hy + 0.14f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.56f, 0.26f, 0.56f, 0.56f, 0.36f, 0.18f, cylinder = true)
                drawCharPart(x, hy + 0.05f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.59f, 0.08f, 0.59f, 0.96f, 0.72f, 0.22f, cylinder = true)
            }
            HatStyle.AVIATOR -> {
                drawCharPart(x, hy + 0.04f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, -0.02f, 0f, 0.62f, 0.26f, 0.62f, 0.42f, 0.24f, 0.14f, sphere = true)
                drawCharPart(x, hy - 0.02f, z, yawDeg, leanDeg, bankDeg, -0.14f, 0f, 0.26f, 0f, 0.22f, 0.16f, 0.14f, 0.20f, 0.88f, 0.95f, sphere = true, emissive = 0.45f)
                drawCharPart(x, hy - 0.02f, z, yawDeg, leanDeg, bankDeg, 0.14f, 0f, 0.26f, 0f, 0.22f, 0.16f, 0.14f, 0.20f, 0.88f, 0.95f, sphere = true, emissive = 0.45f)
            }
            HatStyle.HELMET -> {
                drawCharPart(x, hy + 0.08f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.68f, 0.34f, 0.68f, 0.96f, 0.70f, 0.18f, sphere = true)
                drawCharPart(x, hy + 0.06f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0.32f, 0f, 0.16f, 0.14f, 0.12f, 1.0f, 0.96f, 0.72f, sphere = true, emissive = 0.95f)
            }
            HatStyle.VISOR -> {
                drawCharPart(x, hy + 0.06f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.62f, 0.22f, 0.62f, 0.18f, 0.22f, 0.30f, cylinder = true)
                drawCharPart(x, hy - 0.12f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0.26f, 0f, 0.54f, 0.14f, 0.14f, 0.20f, 0.95f, 0.86f, emissive = 0.85f)
            }
            HatStyle.CROWN -> {
                drawCharPart(x, hy + 0.06f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0f, 0f, 0.56f, 0.16f, 0.56f, 1.0f, 0.82f, 0.22f, cylinder = true, emissive = 0.55f)
                drawCharPart(x, hy + 0.24f, z, yawDeg, leanDeg, bankDeg, -0.18f, 0f, 0.18f, 0f, 0.14f, 0.24f, 0.14f, 1.0f, 0.88f, 0.28f, emissive = 0.7f)
                drawCharPart(x, hy + 0.26f, z, yawDeg, leanDeg, bankDeg, 0f, 0f, 0.22f, 0f, 0.16f, 0.28f, 0.16f, 0.28f, 0.95f, 0.98f, emissive = 0.9f)
                drawCharPart(x, hy + 0.24f, z, yawDeg, leanDeg, bankDeg, 0.18f, 0f, 0.18f, 0f, 0.14f, 0.24f, 0.14f, 1.0f, 0.88f, 0.28f, emissive = 0.7f)
            }
        }
    }

    private fun drawCharPart(
        px: Float, py: Float, pz: Float,
        yawDeg: Float, leanDeg: Float, bankDeg: Float,
        ox: Float, oy: Float, oz: Float,
        swingXDeg: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        sphere: Boolean = false,
        cylinder: Boolean = false,
        emissive: Float = 0f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, px, py, pz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (leanDeg != 0f) Matrix.rotateM(modelMatrix, 0, leanDeg, 1f, 0f, 0f)
        if (bankDeg != 0f) Matrix.rotateM(modelMatrix, 0, bankDeg, 0f, 0f, 1f)
        Matrix.translateM(modelMatrix, 0, ox, oy, oz)
        if (swingXDeg != 0f) Matrix.rotateM(modelMatrix, 0, swingXDeg, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        val mesh = when {
            sphere -> sphereMesh
            cylinder -> cylinderMesh
            else -> cubeMesh
        }
        sendAndDraw(mesh, r, g, b, emissive)
    }

    private fun drawInventionParts(
        parts: List<InventionPart>,
        worldX: Float, worldY: Float, worldZ: Float,
        yawDeg: Float,
        scale: Float,
        isGhost: Boolean,
        validGhost: Boolean,
    ) {
        for ((idx, part) in parts.withIndex()) {
            val rgb = if (isGhost) {
                if (validGhost) floatArrayOf(0.18f, 0.96f, 0.88f) else floatArrayOf(1.0f, 0.36f, 0.28f)
            } else GlMeshLibrary.parseHexRgb(part.colorHex)

            var bobY = 0f
            var extraRotY = 0f
            var extraRotX = 0f
            var pulseScale = 1f
            var emissive = if (isGhost) 0.72f else 0.12f
            when (enumValues<PartAnim>().firstOrNull { it.name == part.anim } ?: PartAnim.NONE) {
                PartAnim.SPIN_Y -> extraRotY = (animTime * 520f) % 360f
                PartAnim.SPIN_X -> extraRotX = (animTime * 380f) % 360f
                PartAnim.BOB -> bobY = 0.20f * sin(animTime * 4f + idx)
                PartAnim.PULSE -> {
                    pulseScale = 0.9f + 0.16f * sin(animTime * 5f + idx)
                    emissive = if (isGhost) 0.95f else 0.65f
                }
                PartAnim.LEG_SWING -> extraRotX = sin(animTime * 8.5f + idx * 1.3f) * 28f
                PartAnim.NONE -> Unit
            }

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, worldX, worldY + bobY, worldZ)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
            Matrix.translateM(modelMatrix, 0, part.ox, part.oy, part.oz)
            Matrix.rotateM(modelMatrix, 0, part.rotY + extraRotY, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, part.rotX + extraRotX, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, part.rotZ, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, part.sx * pulseScale, part.sy * pulseScale, part.sz * pulseScale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            val shape = enumValues<PartShape>().firstOrNull { it.name == part.shape } ?: PartShape.BOX
            val mesh = when (shape) {
                PartShape.SPHERE -> sphereMesh
                PartShape.CYLINDER -> cylinderMesh
                PartShape.WHEEL -> wheelMesh
                PartShape.ROTOR -> rotorMesh
                PartShape.DECK -> bridgeDeckMesh
                PartShape.CONE -> coneMesh
                PartShape.BOX, PartShape.WING -> cubeMesh
            }
            sendAndDraw(mesh, rgb[0], rgb[1], rgb[2], emissive)
        }
    }

    private fun drawMesh(
        mesh: MeshData,
        x: Float, y: Float, z: Float,
        rotY: Float,
        sx: Float, sy: Float, sz: Float,
        tr: Float, tg: Float, tb: Float,
        emissive: Float,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        sendAndDraw(mesh, tr, tg, tb, emissive)
    }

    private fun sendAndDraw(mesh: MeshData, tr: Float, tg: Float, tb: Float, emissive: Float) {
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(tintHandle, tr, tg, tb)
        GLES20.glUniform1f(emissiveHandle, emissive)
        mesh.draw(posHandle, normalHandle, colorHandle)
    }

    private fun collectProjectedMarkers(): List<ProjectedMarker> {
        val list = ArrayList<ProjectedMarker>()
        for (rp in simulation.remotePlayers) {
            if (rp.userId == simulation.localUid) continue
            val d = hypot(rp.x.toFloat() - simulation.px, rp.z.toFloat() - simulation.pz).toInt()
            project(rp.x.toFloat(), rp.y.toFloat() + 2.95f, rp.z.toFloat())?.let { (sx, sy) ->
                list.add(
                    ProjectedMarker(
                        id = "p_${rp.userId}",
                        label = rp.displayName,
                        subLabel = "${rp.treasuresCount} relics • ${d}m",
                        kind = MarkerKind.REMOTE_PLAYER,
                        screenX = sx, screenY = sy, distanceMeters = d,
                        colorHex = rp.characterColor,
                        energyRatio = (rp.energy.toFloat() / 100f).coerceIn(0f, 1f),
                    )
                )
            }
        }
        for (t in simulation.world.treasures) {
            if (simulation.isTreasureClaimed(t.id)) continue
            val d = hypot(t.x - simulation.px, t.z - simulation.pz).toInt()
            if (d < 62) {
                project(t.x, t.y + 2.6f, t.z)?.let { (sx, sy) ->
                    list.add(
                        ProjectedMarker(
                            id = t.id, label = t.name, subLabel = "${d}m",
                            kind = MarkerKind.TREASURE, screenX = sx, screenY = sy,
                            distanceMeters = d, colorHex = "#FFD166",
                        )
                    )
                }
            }
        }
        for (c in simulation.world.clues) {
            if (c.id in simulation.discoveredClues) continue
            val d = hypot(c.x - simulation.px, c.z - simulation.pz).toInt()
            if (d < 34) {
                project(c.x, c.y + 2.6f, c.z)?.let { (sx, sy) ->
                    list.add(
                        ProjectedMarker(
                            id = c.id, label = "Clue", subLabel = "${d}m",
                            kind = MarkerKind.CLUE, screenX = sx, screenY = sy,
                            distanceMeters = d, colorHex = "#2EC4B6",
                        )
                    )
                }
            }
        }
        return list
    }

    private fun project(wx: Float, wy: Float, wz: Float): Pair<Float, Float>? {
        tempVec[0] = wx; tempVec[1] = wy; tempVec[2] = wz; tempVec[3] = 1f
        Matrix.multiplyMV(outVec, 0, vpMatrix, 0, tempVec, 0)
        val w = outVec[3]
        if (w <= 0.1f) return null
        val ndcX = outVec[0] / w
        val ndcY = outVec[1] / w
        if (ndcX < -0.95f || ndcX > 0.95f || ndcY < -0.92f || ndcY > 0.95f) return null
        return ((ndcX + 1f) * 0.5f) to ((1f - ndcY) * 0.5f)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private val VERTEX_SHADER = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying vec3 vWorldPos;
            void main() {
                vec4 wp = uModel * vec4(aPosition, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(mat3(uModel) * aNormal);
                vColor = aColor;
                gl_Position = uMVP * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        private val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uTint;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uSunColor;
            uniform vec3 uAmbientColor;
            uniform vec3 uGroundBounce;
            uniform vec3 uSkyTop;
            uniform vec3 uSkyMid;
            uniform vec3 uSkyHorizon;
            uniform vec3 uLightDir;
            uniform vec3 uCamPos;
            uniform float uEmissive;
            uniform float uTime;
            uniform float uAlpha;
            uniform int uMatMode;
            uniform float uAurora;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying vec3 vWorldPos;

            float hashNoise(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            void main() {
                vec3 l = normalize(uLightDir);
                vec3 viewDir = normalize(uCamPos - vWorldPos);
                float dist = length(uCamPos - vWorldPos);

                // Mode 5: Atmospheric Sky Dome + Sun Disc + Aurora Ribbons
                if (uMatMode == 5) {
                    vec3 d = normalize(vWorldPos - uCamPos);
                    float h = clamp(d.y * 1.45, 0.0, 1.0);
                    vec3 sky = mix(uSkyHorizon, uSkyMid, smoothstep(0.0, 0.35, h));
                    sky = mix(sky, uSkyTop, smoothstep(0.28, 0.92, h));
                    float sunDot = max(dot(d, l), 0.0);
                    float sunGlow = pow(sunDot, 10.0) * 0.42 + pow(sunDot, 160.0) * 1.4;
                    sky += uSunColor * sunGlow;
                    if (uAurora > 0.5 && d.y > 0.08) {
                        float wave = sin(d.x * 7.0 + uTime * 0.6) * cos(d.z * 5.0 - uTime * 0.4);
                        float band = smoothstep(0.12, 0.48, d.y) * smoothstep(0.85, 0.35, d.y);
                        float shimmer = smoothstep(0.2, 0.95, 0.5 + 0.5 * wave);
                        sky += vec3(0.12, 0.88, 0.72) * band * shimmer * 0.42;
                        sky += vec3(0.42, 0.32, 0.92) * band * (1.0 - shimmer) * 0.18;
                    }
                    gl_FragColor = vec4(sky, 1.0);
                    return;
                }

                // Mode 4: Soft Radial Contact Shadow Decal
                if (uMatMode == 4) {
                    float edge = clamp(vColor.r, 0.0, 1.0);
                    float soft = (1.0 - edge) * (1.0 - edge);
                    gl_FragColor = vec4(0.04, 0.07, 0.12, soft * uAlpha);
                    return;
                }

                // Mode 3: Holographic 3D Ghost Placement Preview
                if (uMatMode == 3) {
                    vec3 n = normalize(vNormal);
                    float fresnel = pow(1.0 - max(dot(n, viewDir), 0.0), 2.2);
                    float scan = 0.72 + 0.28 * sin(vWorldPos.y * 14.0 - uTime * 7.0);
                    vec3 holo = uTint * (0.65 + fresnel * 0.85 + uEmissive * 0.4) * scan;
                    gl_FragColor = vec4(holo, clamp(uAlpha * (0.65 + fresnel * 0.45), 0.25, 0.92));
                    return;
                }

                // Mode 6: Emissive Energy Gates, Beacons & Particles
                if (uMatMode == 6) {
                    vec3 n = normalize(vNormal);
                    float rim = pow(1.0 - abs(dot(n, viewDir)), 1.6);
                    float pulse = 0.82 + 0.18 * sin(vWorldPos.y * 6.0 - uTime * 5.0);
                    vec3 glow = uTint * (0.8 + rim * 0.5 + uEmissive * 0.45) * pulse;
                    float fog = clamp(1.0 - exp(-uFogDensity * dist * uFogDensity * dist * 0.45), 0.0, 0.85);
                    gl_FragColor = vec4(mix(glow, uFogColor, fog), uAlpha);
                    return;
                }

                // Mode 2: Animated Fresnel Water with dual-wave sparkles
                if (uMatMode == 2) {
                    float w1 = sin(vWorldPos.x * 1.4 + uTime * 2.2) * cos(vWorldPos.z * 1.2 - uTime * 1.7);
                    float w2 = cos(vWorldPos.x * 2.7 - uTime * 1.9 + vWorldPos.z * 2.1);
                    vec3 wn = normalize(vec3((w1 + w2 * 0.5) * 0.12, 1.0, (w2 - w1 * 0.5) * 0.12));
                    float fresnel = pow(1.0 - max(dot(wn, viewDir), 0.0), 3.0);
                    vec3 refl = mix(vColor, uSkyHorizon, 0.25 + fresnel * 0.55);
                    vec3 halfVec = normalize(l + viewDir);
                    float spec = pow(max(dot(wn, halfVec), 0.0), 48.0) * 0.95;
                    float rippleHighlight = smoothstep(0.62, 0.98, w1 * 0.5 + w2 * 0.5 + 0.35) * 0.14;
                    vec3 lit = refl * 0.92 + uSunColor * spec + vec3(rippleHighlight);
                    float fog = clamp(1.0 - exp(-uFogDensity * dist * uFogDensity * dist * 0.72), 0.0, 0.92);
                    gl_FragColor = vec4(mix(lit, uFogColor, fog), clamp(uAlpha + fresnel * 0.16, 0.65, 0.94));
                    return;
                }

                // Mode 0 & 1: Detailed PBR-inspired Hemisphere + Sun + Rim + Procedural Micro-Grain
                vec3 n = normalize(vNormal);
                float ndl = max(dot(n, l), 0.0);
                // Wrap diffuse slightly so shadows feel rich & colorful instead of muddy black
                float wrapSun = max((dot(n, l) + 0.22) / 1.22, 0.0);
                float skyHemi = clamp(0.5 + 0.5 * n.y, 0.0, 1.0);
                vec3 ambient = mix(uGroundBounce, uAmbientColor, skyHemi);

                vec3 baseColor = vColor * uTint;
                if (uMatMode == 1) {
                    // Procedural terrain grain & micro-variation
                    float g1 = sin(vWorldPos.x * 2.4 + vWorldPos.z * 1.9) * cos(vWorldPos.x * 1.7 - vWorldPos.z * 2.8);
                    float g2 = hashNoise(floor(vWorldPos.xz * 2.5)) * 2.0 - 1.0;
                    float grain = 1.0 + g1 * 0.045 + g2 * 0.025;
                    baseColor *= grain;
                } else {
                    float micro = 0.96 + 0.08 * sin(vWorldPos.x * 5.0 + vWorldPos.y * 5.0 + vWorldPos.z * 5.0);
                    baseColor *= micro;
                }

                vec3 halfVec = normalize(l + viewDir);
                float specPow = (uMatMode == 1) ? 18.0 : 30.0;
                float specAmt = (uMatMode == 1) ? 0.08 : 0.28;
                float spec = pow(max(dot(n, halfVec), 0.0), specPow) * specAmt * ndl;
                float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.4) * ((uMatMode == 1) ? 0.06 : 0.20);

                vec3 lit = baseColor * (uSunColor * wrapSun * 0.86 + ambient * 0.82 + uEmissive) +
                           uSunColor * spec +
                           uSkyHorizon * rim;

                float fog = clamp(1.0 - exp(-uFogDensity * dist * uFogDensity * dist * 0.68), 0.0, 0.90);
                // Warm slight golden aerial haze near the sun direction
                vec3 fogMixColor = mix(uFogColor, uSunColor * 0.95, pow(max(dot(-viewDir, l), 0.0), 6.0) * 0.24);
                vec3 finalColor = mix(lit, fogMixColor, fog);
                gl_FragColor = vec4(finalColor, uAlpha);
            }
        """.trimIndent()
    }
}
