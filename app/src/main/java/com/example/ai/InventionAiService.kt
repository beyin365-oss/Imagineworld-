package com.example.ai

import android.util.Log
import com.example.model.InventionBlueprint
import com.example.model.InventionCategory
import com.example.model.InventionPart
import com.example.model.PartAnim
import com.example.model.PartShape
import com.example.model.sanitizeHex
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "InventionAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class InventionAiService {

    private val partSchema = Schema.obj(
        properties = mapOf(
            "shape" to Schema.enumeration(
                values = PartShape.entries.map { it.name },
                description = "3D primitive shape"
            ),
            "ox" to Schema.double(description = "Local X offset meters (-4 to 4)"),
            "oy" to Schema.double(description = "Local Y offset meters (0 to 3.5)"),
            "oz" to Schema.double(description = "Local Z offset meters (-6 to 6)"),
            "sx" to Schema.double(description = "Scale X meters (0.2 to 8)"),
            "sy" to Schema.double(description = "Scale Y meters (0.15 to 3.5)"),
            "sz" to Schema.double(description = "Scale Z meters (0.2 to 14)"),
            "rotX" to Schema.double(description = "Rotation X degrees"),
            "rotY" to Schema.double(description = "Rotation Y degrees"),
            "rotZ" to Schema.double(description = "Rotation Z degrees"),
            "colorHex" to Schema.string(description = "Hex color like #F5A623"),
            "anim" to Schema.enumeration(
                values = PartAnim.entries.map { it.name },
                description = "Real-time animation mode"
            ),
        )
    )

    private val blueprintSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Catchy short invention name (max 32 chars)"),
            "category" to Schema.enumeration(
                values = InventionCategory.entries.map { it.name },
                description = "Primary gameplay behavior category"
            ),
            "feasible" to Schema.boolean(description = "True if physically reasonable within ImagineWorld adventure mechanics"),
            "feasibilityNote" to Schema.string(description = "Short explanation of capabilities and resource trade-offs"),
            "primaryColorHex" to Schema.string(description = "Primary hex color like #F5A623"),
            "accentColorHex" to Schema.string(description = "Accent hex color like #2EC4B6"),
            "speedBonus" to Schema.double(description = "Speed boost 0 to 14"),
            "liftPower" to Schema.double(description = "Flight lift power 0 to 16 (higher for FLYER)"),
            "carryCapacity" to Schema.integer(description = "Treasure carry capacity 1 to 4"),
            "bridgeSpan" to Schema.double(description = "Bridge deck length meters 0 to 16 (higher for BRIDGE)"),
            "pushForce" to Schema.double(description = "Boulder pushing force 0 to 18 (higher for PUSHER)"),
            "distractRadius" to Schema.double(description = "Sonic decoy radius meters 0 to 14 (higher for DISTRACTOR)"),
            "energyCost" to Schema.integer(description = "Energy activation/drain cost 8 to 45"),
            "scrapCost" to Schema.integer(description = "Material scrap cost 15 to 70"),
            "durability" to Schema.integer(description = "Structural durability 60 to 200"),
            "weight" to Schema.double(description = "Weight in kg 2 to 60"),
            "parts" to Schema.array(
                items = partSchema,
                description = "4 to 12 assembled 3D primitive parts forming a recognizable silhouette"
            ),
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are the Master Engineer AI inside ImagineWorld, a stylized 3D multiplayer treasure-hunting adventure game.
            Convert a player's natural-language description into a structured, balanced, FUN, recognizable 3D invention JSON blueprint.
            Rules:
            - Pick the best gameplay category:
              * FLYER (helicopters, drones, jetpacks, gliders, hoverwings): high liftPower (8..15), ROTOR or WING parts with SPIN_Y animation.
              * VEHICLE (cars, buggies, hoverboards, bikes, boats): high speedBonus (6..13), 4 WHEEL parts with SPIN_X animation.
              * BRIDGE (bridges, ramps, walkways, pontoons): high bridgeSpan (8..15), wide flat DECK spanning Z axis (sz 8..14, sx 2.6..3.8, oy 0.15).
              * ROBOT (robots, walkers, drones that fetch treasure, golems): carryCapacity 2..4, speedBonus 4..7, 4-6 leg parts with LEG_SWING animation + glowing SPHERE/BOX head.
              * PUSHER (bulldozers, rams, cranes, plow trucks): high pushForce (10..18), sturdy front BOX/CONE blade + wheels.
              * DISTRACTOR (decoys, fireworks beacons, sonic traps, holograms): high distractRadius (8..14), CONE/SPHERE mast with PULSE or BOB animation.
            - If a request is impossible/unfair (e.g., "destroy the whole game", "instant win cheat"), set feasible=false, explain the playful engineering limitation in feasibilityNote, and still return a safe balanced prototype inspired by it.
            - Keep parts centered around (0, 0..2.5, 0) using 4 to 12 distinct parts so it looks awesome in 3D!
            - Balance costs meaningfully: stronger flying/pushing inventions cost more energy (20-40) and scrap (25-65).
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = blueprintSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateBlueprint(
        userPrompt: String,
        onStreamProgress: (String) -> Unit
    ): Result<InventionBlueprint> {
        val cleanPrompt = userPrompt.trim().take(380)
        if (cleanPrompt.length < 4) {
            return Result.failure(IllegalArgumentException("Describe your invention in at least a few words."))
        }

        return try {
            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream("Design a functional 3D invention for ImagineWorld: $cleanPrompt")
                    .collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            onStreamProgress(buffer.toString())
                        }
                    }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty blueprint. Please try again."))
            }

            val parsed = parseAndValidateBlueprint(rawJson, cleanPrompt)
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Blueprint generation timed out after fallback", e)
            Result.failure(Exception("Invention forge timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate invention blueprint", e)
            Result.failure(e)
        }
    }

    private fun parseAndValidateBlueprint(jsonString: String, originalPrompt: String): InventionBlueprint {
        val obj = JSONObject(jsonString)
        val rawName = obj.optString("name", "Custom Gizmo").trim().take(40).ifBlank { "Custom Gizmo" }
        val categoryRaw = obj.optString("category", InventionCategory.VEHICLE.name).uppercase()
        val category = enumValues<InventionCategory>().firstOrNull { it.name == categoryRaw }
            ?: InventionCategory.VEHICLE
        val feasible = obj.optBoolean("feasible", true)
        val feasibilityNote = obj.optString("feasibilityNote", "Balanced for ImagineWorld terrain.")
            .trim()
            .take(220)
            .ifBlank { "Balanced for ImagineWorld terrain." }
        val primaryColor = sanitizeHex(obj.optString("primaryColorHex", "#F5A623"), "#F5A623")
        val accentColor = sanitizeHex(obj.optString("accentColorHex", "#2EC4B6"), "#2EC4B6")

        // Strict server-safe numeric bounds — never trust raw AI output blindly
        val speedBonus = obj.optDouble("speedBonus", 2.0).toFloat().coerceIn(0f, 16f)
        val liftPower = obj.optDouble("liftPower", 0.0).toFloat().coerceIn(0f, 18f)
        val carryCapacity = obj.optInt("carryCapacity", 1).coerceIn(1, 5)
        val bridgeSpan = obj.optDouble("bridgeSpan", 0.0).toFloat().coerceIn(0f, 16f)
        val pushForce = obj.optDouble("pushForce", 0.0).toFloat().coerceIn(0f, 20f)
        val distractRadius = obj.optDouble("distractRadius", 0.0).toFloat().coerceIn(0f, 16f)
        val energyCost = obj.optInt("energyCost", 18).coerceIn(8, 55)
        val scrapCost = obj.optInt("scrapCost", 25).coerceIn(10, 80)
        val durability = obj.optInt("durability", 100).coerceIn(40, 250)
        val weight = obj.optDouble("weight", 12.0).toFloat().coerceIn(1f, 80f)

        val partsJson: JSONArray? = obj.optJSONArray("parts")
        val validatedParts = mutableListOf<InventionPart>()
        if (partsJson != null) {
            val count = partsJson.length().coerceAtMost(14)
            for (i in 0 until count) {
                val p = partsJson.optJSONObject(i) ?: continue
                val shapeRaw = p.optString("shape", PartShape.BOX.name).uppercase()
                val shape = enumValues<PartShape>().firstOrNull { it.name == shapeRaw } ?: PartShape.BOX
                val animRaw = p.optString("anim", PartAnim.NONE.name).uppercase()
                val anim = enumValues<PartAnim>().firstOrNull { it.name == animRaw } ?: PartAnim.NONE
                validatedParts.add(
                    InventionPart(
                        shape = shape.name,
                        ox = p.optDouble("ox", 0.0).toFloat().coerceIn(-5f, 5f),
                        oy = p.optDouble("oy", 0.5).toFloat().coerceIn(0f, 4f),
                        oz = p.optDouble("oz", 0.0).toFloat().coerceIn(-7f, 7f),
                        sx = p.optDouble("sx", 1.0).toFloat().coerceIn(0.15f, 6f),
                        sy = p.optDouble("sy", 0.5).toFloat().coerceIn(0.12f, 4f),
                        sz = p.optDouble("sz", 1.0).toFloat().coerceIn(0.15f, 15f),
                        rotX = p.optDouble("rotX", 0.0).toFloat().coerceIn(-180f, 180f),
                        rotY = p.optDouble("rotY", 0.0).toFloat().coerceIn(-180f, 180f),
                        rotZ = p.optDouble("rotZ", 0.0).toFloat().coerceIn(-180f, 180f),
                        colorHex = sanitizeHex(p.optString("colorHex", primaryColor), primaryColor),
                        anim = anim.name,
                    )
                )
            }
        }

        if (validatedParts.isEmpty()) {
            validatedParts.add(
                InventionPart(shape = PartShape.BOX.name, oy = 0.6f, sx = 1.6f, sy = 0.7f, sz = 2.0f, colorHex = primaryColor)
            )
            validatedParts.add(
                InventionPart(shape = PartShape.SPHERE.name, oy = 1.2f, sx = 0.6f, sy = 0.6f, sz = 0.6f, colorHex = accentColor, anim = PartAnim.PULSE.name)
            )
        }

        // Enforce category-minimum gameplay capability so every invention genuinely functions
        return InventionBlueprint(
            name = rawName,
            prompt = originalPrompt,
            category = category,
            feasible = feasible,
            feasibilityNote = feasibilityNote,
            primaryColorHex = primaryColor,
            accentColorHex = accentColor,
            parts = validatedParts,
            speedBonus = if (category == InventionCategory.VEHICLE) speedBonus.coerceAtLeast(6.5f) else speedBonus,
            liftPower = if (category == InventionCategory.FLYER) liftPower.coerceAtLeast(8.5f) else liftPower,
            carryCapacity = if (category == InventionCategory.ROBOT) carryCapacity.coerceAtLeast(2) else carryCapacity,
            bridgeSpan = if (category == InventionCategory.BRIDGE) bridgeSpan.coerceAtLeast(10f) else bridgeSpan,
            pushForce = if (category == InventionCategory.PUSHER) pushForce.coerceAtLeast(10f) else pushForce,
            distractRadius = if (category == InventionCategory.DISTRACTOR) distractRadius.coerceAtLeast(9f) else distractRadius,
            energyCost = energyCost,
            scrapCost = scrapCost,
            durability = durability,
            weight = weight,
        )
    }
}
