package com.example.engine

import com.example.model.WorldBiome
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float)

data class WorldProp(
    val type: PropType,
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float = 1f,
    val rotY: Float = 0f,
    val colorHex: String = "#2D6A4F",
    val castShadow: Boolean = true,
)

enum class PropType {
    PINE_TREE,
    ROUND_TREE,
    PILLAR,
    ARCH,
    CRYSTAL,
    ROCK,
    LANTERN_POST,
    SHRUB,
    BRIDGE_STUB,
    CAMP_PLATFORM,
    RUIN_WALL,
}

data class TreasureNode(
    val id: String,
    val name: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val hint: String,
    val requiresHint: String,
)

data class ClueNode(
    val id: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val revealsTreasureId: String,
    val message: String,
)

data class BoulderObstacle(
    val id: String,
    val homeX: Float,
    val homeY: Float,
    val homeZ: Float,
    val targetX: Float,
    val targetZ: Float,
    val radius: Float = 1.9f,
)

data class EnergyGate(
    val id: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val width: Float = 6.8f,
    val linkedClueId: String,
)

data class BiomePalette(
    val skyTop: FloatArray,
    val skyMid: FloatArray,
    val skyHorizon: FloatArray,
    val fogColor: FloatArray,
    val sunColor: FloatArray,
    val ambientColor: FloatArray,
    val groundBounce: FloatArray,
    val waterShallow: FloatArray,
    val waterDeep: FloatArray,
    val grassLow: FloatArray,
    val grassHigh: FloatArray,
    val rockColor: FloatArray,
    val rockDark: FloatArray,
    val peakColor: FloatArray,
    val sandColor: FloatArray,
    val cloudColor: FloatArray,
    val moteColor: FloatArray,
)

class WorldDefinition(val biome: WorldBiome) {
    val worldHalfSize = 48f
    val waterLevel = -0.35f

    val palette: BiomePalette = when (biome) {
        WorldBiome.SUNSPIRE -> BiomePalette(
            skyTop = rgb(0.11f, 0.34f, 0.68f),
            skyMid = rgb(0.32f, 0.62f, 0.86f),
            skyHorizon = rgb(0.82f, 0.90f, 0.92f),
            fogColor = rgb(0.68f, 0.82f, 0.86f),
            sunColor = rgb(1.0f, 0.93f, 0.76f),
            ambientColor = rgb(0.36f, 0.50f, 0.66f),
            groundBounce = rgb(0.28f, 0.34f, 0.22f),
            waterShallow = rgb(0.18f, 0.72f, 0.74f),
            waterDeep = rgb(0.06f, 0.34f, 0.50f),
            grassLow = rgb(0.20f, 0.49f, 0.25f),
            grassHigh = rgb(0.34f, 0.59f, 0.26f),
            rockColor = rgb(0.46f, 0.45f, 0.41f),
            rockDark = rgb(0.29f, 0.29f, 0.28f),
            peakColor = rgb(0.76f, 0.74f, 0.68f),
            sandColor = rgb(0.78f, 0.68f, 0.47f),
            cloudColor = rgb(0.97f, 0.96f, 0.92f),
            moteColor = rgb(1.0f, 0.94f, 0.56f),
        )
        WorldBiome.AMBER_CANYON -> BiomePalette(
            skyTop = rgb(0.20f, 0.20f, 0.46f),
            skyMid = rgb(0.64f, 0.38f, 0.44f),
            skyHorizon = rgb(0.98f, 0.68f, 0.38f),
            fogColor = rgb(0.86f, 0.56f, 0.36f),
            sunColor = rgb(1.0f, 0.84f, 0.56f),
            ambientColor = rgb(0.44f, 0.34f, 0.44f),
            groundBounce = rgb(0.44f, 0.24f, 0.14f),
            waterShallow = rgb(0.22f, 0.58f, 0.60f),
            waterDeep = rgb(0.08f, 0.28f, 0.36f),
            grassLow = rgb(0.68f, 0.39f, 0.21f),
            grassHigh = rgb(0.80f, 0.49f, 0.25f),
            rockColor = rgb(0.56f, 0.26f, 0.17f),
            rockDark = rgb(0.36f, 0.16f, 0.12f),
            peakColor = rgb(0.88f, 0.65f, 0.40f),
            sandColor = rgb(0.86f, 0.64f, 0.36f),
            cloudColor = rgb(0.98f, 0.82f, 0.66f),
            moteColor = rgb(1.0f, 0.72f, 0.36f),
        )
        WorldBiome.AURORA_PEAKS -> BiomePalette(
            skyTop = rgb(0.04f, 0.08f, 0.22f),
            skyMid = rgb(0.08f, 0.28f, 0.42f),
            skyHorizon = rgb(0.18f, 0.56f, 0.58f),
            fogColor = rgb(0.13f, 0.32f, 0.44f),
            sunColor = rgb(0.68f, 0.96f, 0.98f),
            ambientColor = rgb(0.24f, 0.38f, 0.54f),
            groundBounce = rgb(0.16f, 0.26f, 0.36f),
            waterShallow = rgb(0.18f, 0.64f, 0.80f),
            waterDeep = rgb(0.06f, 0.22f, 0.42f),
            grassLow = rgb(0.58f, 0.72f, 0.82f),
            grassHigh = rgb(0.80f, 0.89f, 0.95f),
            rockColor = rgb(0.26f, 0.32f, 0.42f),
            rockDark = rgb(0.16f, 0.20f, 0.28f),
            peakColor = rgb(0.92f, 0.96f, 1.0f),
            sandColor = rgb(0.46f, 0.62f, 0.76f),
            cloudColor = rgb(0.56f, 0.82f, 0.88f),
            moteColor = rgb(0.46f, 0.96f, 0.92f),
        )
    }

    val spawnPoint = Vec3(0f, 1.2f, 24f)

    fun getTerrainHeight(x: Float, z: Float): Float {
        return when (biome) {
            WorldBiome.SUNSPIRE -> sunspireHeight(x, z)
            WorldBiome.AMBER_CANYON -> canyonHeight(x, z)
            WorldBiome.AURORA_PEAKS -> auroraHeight(x, z)
        }
    }

    fun isWaterAt(x: Float, z: Float): Boolean = getTerrainHeight(x, z) < waterLevel + 0.05f

    private fun sunspireHeight(x: Float, z: Float): Float {
        var h = 0.85f +
            0.55f * sin(x * 0.085f) * cos(z * 0.08f) +
            0.32f * sin(x * 0.19f + z * 0.14f) +
            0.14f * cos(x * 0.37f - z * 0.31f)
        // Winding central river chasm near z = 5 (invites Bridge or Flyer!)
        val riverCenterZ = 5f + sin(x * 0.095f) * 2.6f
        val riverDist = abs(z - riverCenterZ)
        if (riverDist < 6.0f) {
            val t = riverDist / 6.0f
            val bank = 1f - t * t
            h -= bank * bank * 3.1f + bank * 0.6f
        }
        // Subtle trail path depression leading north from camp to crossing
        val trail = exp(-((x * x) / (2f * 2.8f * 2.8f))) * if (z in 6f..25f) 1f else 0f
        h -= trail * 0.16f

        // North Temple Mesa (elevated sanctuary around (0, -20))
        h += gaussian(x, z + 20f, 12.5f) * 4.5f
        // East Ruin Hill
        h += gaussian(x - 22f, z + 6f, 9.5f) * 4.1f
        // West Cliff Terrace
        h += gaussian(x + 22f, z + 12f, 9f) * 5.3f
        // Scenic distant ridges & perimeter mountains
        val edge = max(abs(x), abs(z))
        if (edge > 34f) {
            val e = (edge - 34f) / 14f
            val ridge = 0.7f + 0.3f * sin(x * 0.25f) * cos(z * 0.25f)
            h += e * e * 12.5f * ridge
        }
        // Gentle flat explorer camp near spawn (0, 24)
        val spawnFlat = gaussian(x, z - 24f, 8.2f)
        h = h * (1f - spawnFlat * 0.78f) + 1.05f * (spawnFlat * 0.78f)
        return h
    }

    private fun canyonHeight(x: Float, z: Float): Float {
        var h = 1.45f +
            0.62f * sin(x * 0.11f) +
            0.48f * cos(z * 0.095f) +
            0.18f * sin(x * 0.32f + z * 0.29f)
        // Dramatic canyon chasm around z = 5..7
        val chasmCenterZ = 5.8f + cos(x * 0.09f) * 1.4f
        val chasm = abs(z - chasmCenterZ)
        if (chasm < 5.6f) {
            val t = chasm / 5.6f
            h -= (1f - t * t) * 4.7f
        }
        // Terraced mesa plateaus
        val northMesa = gaussian(x + 4f, z + 18f, 11f) * 5.8f
        val eastSpire = gaussian(x - 21f, z + 16f, 8f) * 6.8f
        val westVault = gaussian(x + 22f, z - 10f, 9f) * 4.2f
        val rawPlateau = northMesa + eastSpire + westVault
        // Slight mesa terracing step effect
        h += rawPlateau - 0.12f * sin(rawPlateau * 3.1f)
        val edge = max(abs(x), abs(z))
        if (edge > 34f) {
            val e = (edge - 34f) / 14f
            h += e * e * 13.5f * (0.75f + 0.25f * sin(x * 0.22f - z * 0.2f))
        }
        val spawnFlat = gaussian(x, z - 24f, 7.6f)
        h = h * (1f - spawnFlat * 0.8f) + 1.3f * (spawnFlat * 0.8f)
        return h
    }

    private fun auroraHeight(x: Float, z: Float): Float {
        var h = 1.25f +
            0.85f * sin(x * 0.1f) * sin(z * 0.1f) +
            0.55f * cos(x * 0.17f - z * 0.12f) +
            0.2f * sin(x * 0.33f + z * 0.28f)
        // Frozen glacial channel running diagonally
        val channelDist = abs(z - 3.2f + x * 0.18f)
        if (channelDist < 5.8f) {
            val t = channelDist / 5.8f
            h -= (1f - t * t) * 3.3f
        }
        h += gaussian(x, z + 21f, 10f) * 7.8f
        h += gaussian(x - 20f, z + 10f, 8.5f) * 6.6f
        h += gaussian(x + 20f, z + 16f, 8.5f) * 6.2f
        val edge = max(abs(x), abs(z))
        if (edge > 34f) {
            val e = (edge - 34f) / 14f
            h += e * e * 14.5f * (0.75f + 0.25f * cos(x * 0.26f + z * 0.21f))
        }
        val spawnFlat = gaussian(x, z - 24f, 7.6f)
        h = h * (1f - spawnFlat * 0.8f) + 1.2f * (spawnFlat * 0.8f)
        return h
    }

    val treasures: List<TreasureNode> by lazy {
        listOf(
            TreasureNode(
                id = "t_meadow",
                name = "Explorer's Astrolabe",
                x = -12f,
                y = getTerrainHeight(-12f, 17f) + 0.45f,
                z = 17f,
                hint = "A glint sparkles west of the starting camp.",
                requiresHint = "Walk, Sprint, or Buggy",
            ),
            TreasureNode(
                id = "t_sanctuary",
                name = "Sunspire Crown",
                x = 0f,
                y = getTerrainHeight(0f, -20f) + 0.45f,
                z = -20f,
                hint = "Cross the central chasm and push past the boulder gate.",
                requiresHint = "Bridge/Flyer + Pusher",
            ),
            TreasureNode(
                id = "t_east",
                name = "Amber Gyro Core",
                x = 22f,
                y = getTerrainHeight(22f, -6f) + 0.45f,
                z = -6f,
                hint = "High on the eastern ridge across the river.",
                requiresHint = "Flyer or Vehicle",
            ),
            TreasureNode(
                id = "t_west",
                name = "Relic of the Echo",
                x = -22f,
                y = getTerrainHeight(-22f, -12f) + 0.45f,
                z = -12f,
                hint = "Tucked behind ancient western pillars.",
                requiresHint = "Robot Scout or Flyer",
            ),
            TreasureNode(
                id = "t_south_east",
                name = "Whispering Compass",
                x = 18f,
                y = getTerrainHeight(18f, 20f) + 0.45f,
                z = 20f,
                hint = "Near the crumbling archway southeast of camp.",
                requiresHint = "Quick Sprint",
            ),
        )
    }

    val clues: List<ClueNode> by lazy {
        listOf(
            ClueNode(
                id = "c_north",
                x = 5.5f,
                y = getTerrainHeight(5.5f, 15.5f) + 0.35f,
                z = 15.5f,
                revealsTreasureId = "t_sanctuary",
                message = "Energy gate unlocked! Invent a BRIDGE or FLYER to cross north.",
            ),
            ClueNode(
                id = "c_east",
                x = 13f,
                y = getTerrainHeight(13f, 18f) + 0.35f,
                z = 18f,
                revealsTreasureId = "t_east",
                message = "East ridge holds the Amber Gyro Core — fast vehicles shine here!",
            ),
            ClueNode(
                id = "c_west",
                x = -9f,
                y = getTerrainHeight(-9f, -4f) + 0.35f,
                z = -4f,
                revealsTreasureId = "t_west",
                message = "Western cliff relic detected — deploy a ROBOT to widen pickup range!",
            ),
        )
    }

    val boulders: List<BoulderObstacle> by lazy {
        listOf(
            BoulderObstacle(
                id = "b_vault_gate",
                homeX = 0f,
                homeY = getTerrainHeight(0f, -12f) + 1.15f,
                homeZ = -12f,
                targetX = 6.8f,
                targetZ = -12f,
                radius = 2.0f,
            ),
            BoulderObstacle(
                id = "b_east_pass",
                homeX = 16f,
                homeY = getTerrainHeight(16f, -3f) + 1.15f,
                homeZ = -3f,
                targetX = 16f,
                targetZ = 3.6f,
                radius = 1.85f,
            ),
        )
    }

    val energyGates: List<EnergyGate> by lazy {
        listOf(
            EnergyGate(
                id = "g_sanctuary",
                x = 0f,
                y = getTerrainHeight(0f, -15.5f),
                z = -15.5f,
                width = 6.8f,
                linkedClueId = "c_north",
            )
        )
    }

    val props: List<WorldProp> by lazy {
        val list = mutableListOf<WorldProp>()
        val treeColor = when (biome) {
            WorldBiome.SUNSPIRE -> "#216E3F"
            WorldBiome.AMBER_CANYON -> "#B25E28"
            WorldBiome.AURORA_PEAKS -> "#3D6C7E"
        }
        val shrubColor = when (biome) {
            WorldBiome.SUNSPIRE -> "#2D8247"
            WorldBiome.AMBER_CANYON -> "#8F5A2E"
            WorldBiome.AURORA_PEAKS -> "#5A8D9E"
        }
        val pillarColor = when (biome) {
            WorldBiome.SUNSPIRE -> "#C0B8A4"
            WorldBiome.AMBER_CANYON -> "#CC824D"
            WorldBiome.AURORA_PEAKS -> "#8BB2C9"
        }
        val rockColor = when (biome) {
            WorldBiome.SUNSPIRE -> "#6E6E66"
            WorldBiome.AMBER_CANYON -> "#944930"
            WorldBiome.AURORA_PEAKS -> "#4E5F73"
        }

        // Starting Explorer Camp Platform + welcoming lanterns
        list.add(WorldProp(PropType.CAMP_PLATFORM, 0f, getTerrainHeight(0f, 24f), 24f, scale = 1.1f, rotY = 0f, colorHex = "#8A6240", castShadow = false))
        listOf(-3.2f to 21.5f, 3.2f to 21.5f, -3.2f to 26.5f, 3.2f to 26.5f).forEach { (lx, lz) ->
            list.add(WorldProp(PropType.LANTERN_POST, lx, getTerrainHeight(lx, lz), lz, scale = 1f, colorHex = "#F5A623"))
        }

        // Broken bridge stubs framing the central chasm crossing (strong visual cue to invent a BRIDGE or FLYER!)
        list.add(WorldProp(PropType.BRIDGE_STUB, 0f, getTerrainHeight(0f, 10.6f).coerceAtLeast(waterLevel + 0.45f), 10.6f, scale = 1.1f, rotY = 0f, colorHex = "#8E6947"))
        list.add(WorldProp(PropType.BRIDGE_STUB, 0f, getTerrainHeight(0f, -0.6f).coerceAtLeast(waterLevel + 0.45f), -0.6f, scale = 1.1f, rotY = 180f, colorHex = "#8E6947"))
        list.add(WorldProp(PropType.LANTERN_POST, -2.8f, getTerrainHeight(-2.8f, 11.2f), 11.2f, scale = 1.05f, colorHex = "#38BDF8"))
        list.add(WorldProp(PropType.LANTERN_POST, 2.8f, getTerrainHeight(2.8f, 11.2f), 11.2f, scale = 1.05f, colorHex = "#38BDF8"))

        // Sanctuary Temple Pillars & Ruin Walls
        listOf(-5f to -16f, 5f to -16f, -7.2f to -22f, 7.2f to -22f, -16f to 16f, 15f to 22f, -10f to -18f, 10f to -18f).forEach { (px, pz) ->
            list.add(WorldProp(PropType.PILLAR, px, getTerrainHeight(px, pz), pz, scale = 1.08f, colorHex = pillarColor))
        }
        list.add(WorldProp(PropType.RUIN_WALL, -11.5f, getTerrainHeight(-11.5f, -20.5f), -20.5f, scale = 1.1f, rotY = 22f, colorHex = pillarColor))
        list.add(WorldProp(PropType.RUIN_WALL, 11.5f, getTerrainHeight(11.5f, -20.5f), -20.5f, scale = 1.1f, rotY = -22f, colorHex = pillarColor))

        // Grand Archways framing key crossings
        list.add(WorldProp(PropType.ARCH, 0f, getTerrainHeight(0f, 12.6f), 12.6f, scale = 1.25f, rotY = 0f, colorHex = pillarColor))
        list.add(WorldProp(PropType.ARCH, 0f, getTerrainHeight(0f, -15.5f), -15.5f, scale = 1.32f, rotY = 0f, colorHex = pillarColor))
        list.add(WorldProp(PropType.ARCH, 16f, getTerrainHeight(16f, 17f), 17f, scale = 1.1f, rotY = 50f, colorHex = pillarColor))

        // Lantern beacons guiding the way to clues and sanctuary
        listOf(-5f to -14.2f, 5f to -14.2f, 12.5f to 19.5f, -10.5f to 16.5f).forEach { (lx, lz) ->
            list.add(WorldProp(PropType.LANTERN_POST, lx, getTerrainHeight(lx, lz), lz, scale = 0.96f, colorHex = "#F5A623"))
        }

        // Dense forest / canyon rock / crystal landmarks
        val coords = listOf(
            -18f to 24f, -24f to 18f, -14f to 13f, -26f to 6f, -29f to -4f,
            14f to 26f, 24f to 24f, 27f to 16f, 28f to 4f, 26f to -14f,
            -14f to -20f, -18f to -26f, 12f to -22f, 18f to -25f, -6f to 27f,
            9f to 27f, -20f to -18f, 20f to -18f, -30f to 18f, 30f to -4f,
            -27f to -22f, 29f to -20f, -8f to -29f, 8f to -28f,
            -19f to 14f, -9f to 21f, 8f to 20f, 19f to 12f, -24f to -8f,
            24f to -18f, -32f to -14f, 32f to 10f, -16f to 29f, 19f to 29f,
        )
        coords.forEachIndexed { idx, (px, pz) ->
            val h = getTerrainHeight(px, pz)
            if (h > waterLevel + 0.35f) {
                val type = when (biome) {
                    WorldBiome.SUNSPIRE -> if (idx % 3 == 0) PropType.ROUND_TREE else PropType.PINE_TREE
                    WorldBiome.AMBER_CANYON -> if (idx % 3 == 0) PropType.CRYSTAL else PropType.ROCK
                    WorldBiome.AURORA_PEAKS -> if (idx % 3 == 0) PropType.CRYSTAL else PropType.PINE_TREE
                }
                val color = when (type) {
                    PropType.CRYSTAL -> if (biome == WorldBiome.AMBER_CANYON) "#F5A623" else "#38BDF8"
                    PropType.ROCK -> rockColor
                    else -> treeColor
                }
                list.add(
                    WorldProp(
                        type = type,
                        x = px,
                        y = h,
                        z = pz,
                        scale = 0.85f + (idx % 4) * 0.24f,
                        rotY = (idx * 53f) % 360f,
                        colorHex = color,
                    )
                )
            }
        }

        // Low-lying foliage shrubs, rocks & crystal accents for ground clutter richness
        val clutter = listOf(
            -5f to 20f, -7f to 24f, 6f to 22f, 8f to 25f, -9f to 14f, -15f to 19f,
            10f to 14f, 15f to 16f, 19f to 23f, -19f to 10f, -12f to -10f, 11f to -11f,
            -16f to -15f, 16f to -14f, -6f to -24f, 6f to -25f, -22f to 1f, 22f to 0f,
            -4f to 16f, 4f to 18f, -13f to 25f, 12f to 23f, 23f to 12f, -23f to 22f,
        )
        clutter.forEachIndexed { idx, (px, pz) ->
            val h = getTerrainHeight(px, pz)
            if (h > waterLevel + 0.25f) {
                val isRock = idx % 3 == 1
                list.add(
                    WorldProp(
                        type = if (isRock) PropType.ROCK else PropType.SHRUB,
                        x = px,
                        y = h,
                        z = pz,
                        scale = if (isRock) 0.42f + (idx % 3) * 0.14f else 0.78f + (idx % 3) * 0.2f,
                        rotY = (idx * 71f) % 360f,
                        colorHex = if (isRock) rockColor else shrubColor,
                        castShadow = false,
                    )
                )
            }
        }
        list
    }

    fun getNormal(x: Float, z: Float): Vec3 {
        val e = 0.5f
        val hL = getTerrainHeight(x - e, z)
        val hR = getTerrainHeight(x + e, z)
        val hD = getTerrainHeight(x, z - e)
        val hU = getTerrainHeight(x, z + e)
        val nx = hL - hR
        val ny = 2f * e
        val nz = hD - hU
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
        return Vec3(nx / len, ny / len, nz / len)
    }

    private fun gaussian(dx: Float, dz: Float, radius: Float): Float {
        val d2 = dx * dx + dz * dz
        return exp(-d2 / (2f * radius * radius))
    }

    private fun rgb(r: Float, g: Float, b: Float) = floatArrayOf(r, g, b)
}
