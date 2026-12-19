package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.WorldDefinition
import com.example.model.HatStyle
import com.example.model.InventionBlueprint
import com.example.model.InventionCategory
import com.example.model.RoomPlayer
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.EmeraldBlueprint
import com.example.ui.theme.MistBorder
import com.example.ui.theme.SkyObsidian
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TwilightNavy
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

fun parseComposeColor(hex: String, fallback: Color = EmeraldBlueprint): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}

fun categoryIcon(cat: InventionCategory): ImageVector = when (cat) {
    InventionCategory.FLYER -> Icons.Filled.Flight
    InventionCategory.VEHICLE -> Icons.Filled.DirectionsCar
    InventionCategory.BRIDGE -> Icons.Filled.SwapHoriz
    InventionCategory.ROBOT -> Icons.Filled.SmartToy
    InventionCategory.PUSHER -> Icons.Filled.Build
    InventionCategory.DISTRACTOR -> Icons.Filled.GraphicEq
}

@Composable
fun StatBadge(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = SurfaceSlate.copy(alpha = 0.9f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MistBorder.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = CoolSilver,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun CharacterPreviewBadge(
    colorHex: String,
    hatStyle: HatStyle,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier,
) {
    val outfit = parseComposeColor(colorHex, EmeraldBlueprint)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(TwilightNavy)
            .border(2.dp, outfit.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.14f)) {
            val w = this.size.width
            val h = this.size.height
            // Shoulders / torso
            drawRoundRect(
                color = outfit,
                topLeft = Offset(w * 0.2f, h * 0.54f),
                size = Size(w * 0.6f, h * 0.42f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f),
            )
            // Head
            drawCircle(
                color = Color(0xFFF5CCA8),
                radius = w * 0.24f,
                center = Offset(w * 0.5f, h * 0.38f),
            )
            // Eyes
            drawCircle(color = SkyObsidian, radius = w * 0.03f, center = Offset(w * 0.42f, h * 0.39f))
            drawCircle(color = SkyObsidian, radius = w * 0.03f, center = Offset(w * 0.58f, h * 0.39f))
            // Hat
            when (hatStyle) {
                HatStyle.EXPLORER -> {
                    drawRoundRect(color = SolarGold, topLeft = Offset(w * 0.24f, h * 0.12f), size = Size(w * 0.52f, h * 0.14f))
                    drawRoundRect(color = SolarGold, topLeft = Offset(w * 0.3f, h * 0.22f), size = Size(w * 0.54f, h * 0.06f))
                }
                HatStyle.AVIATOR -> {
                    drawRoundRect(color = Color(0xFF38BDF8), topLeft = Offset(w * 0.26f, h * 0.22f), size = Size(w * 0.48f, h * 0.11f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f))
                }
                HatStyle.HELMET -> {
                    drawArc(color = SolarGold, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(w * 0.22f, h * 0.08f), size = Size(w * 0.56f, h * 0.32f))
                }
                HatStyle.VISOR -> {
                    drawRoundRect(color = EmeraldBlueprint, topLeft = Offset(w * 0.25f, h * 0.31f), size = Size(w * 0.5f, h * 0.09f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f))
                }
                HatStyle.CROWN -> {
                    val path = Path().apply {
                        moveTo(w * 0.28f, h * 0.22f)
                        lineTo(w * 0.32f, h * 0.06f)
                        lineTo(w * 0.44f, h * 0.16f)
                        lineTo(w * 0.50f, h * 0.04f)
                        lineTo(w * 0.56f, h * 0.16f)
                        lineTo(w * 0.68f, h * 0.06f)
                        lineTo(w * 0.72f, h * 0.22f)
                        close()
                    }
                    drawPath(path, color = Color(0xFFFFD166))
                }
            }
        }
    }
}

@Composable
fun BlueprintSilhouettePreview(
    blueprint: InventionBlueprint,
    modifier: Modifier = Modifier,
) {
    val primary = parseComposeColor(blueprint.primaryColorHex, SolarGold)
    val accent = parseComposeColor(blueprint.accentColorHex, EmeraldBlueprint)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SkyObsidian.copy(alpha = 0.85f))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val w = size.width
            val h = size.height
            // Blueprint grid lines
            val step = 18.dp.toPx()
            var gx = 0f
            while (gx < w) {
                drawLine(Color(0x222EC4B6), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                gx += step
            }
            var gy = 0f
            while (gy < h) {
                drawLine(Color(0x222EC4B6), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                gy += step
            }
            val cx = w * 0.5f
            val cy = h * 0.62f
            val scale = minOf(w, h) * 0.13f
            blueprint.parts.forEach { part ->
                val c = parseComposeColor(part.colorHex, primary)
                val px = cx + (part.ox + part.oz * 0.35f) * scale
                val py = cy - (part.oy + part.oz * 0.18f) * scale
                val pw = (part.sx * scale * 0.72f).coerceAtLeast(8f)
                val ph = (part.sy * scale * 0.72f).coerceAtLeast(6f)
                if (part.shape == "SPHERE" || part.shape == "WHEEL") {
                    drawCircle(color = c, radius = (pw + ph) * 0.35f, center = Offset(px, py))
                } else {
                    drawRoundRect(
                        color = c,
                        topLeft = Offset(px - pw * 0.5f, py - ph * 0.5f),
                        size = Size(pw, ph),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f),
                    )
                }
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            shape = RoundedCornerShape(8.dp),
            color = accent.copy(alpha = 0.2f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                Text(blueprint.category.displayName, style = MaterialTheme.typography.labelSmall, color = accent)
            }
        }
    }
}

@Composable
fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val baseRadiusPx = 128f

    Box(
        modifier = modifier
            .size(124.dp)
            .clip(CircleShape)
            .background(SkyObsidian.copy(alpha = 0.48f))
            .border(2.dp, MistBorder.copy(alpha = 0.65f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val next = knobOffset + dragAmount
                        val len = hypot(next.x, next.y)
                        val clamped = if (len > baseRadiusPx) {
                            Offset(next.x / len * baseRadiusPx, next.y / len * baseRadiusPx)
                        } else next
                        knobOffset = clamped
                        onMove(
                            (clamped.x / baseRadiusPx).coerceIn(-1f, 1f),
                            (-clamped.y / baseRadiusPx).coerceIn(-1f, 1f),
                        )
                    }
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = EmeraldBlueprint.copy(alpha = 0.25f),
                radius = size.minDimension * 0.28f,
                center = center,
                style = Stroke(width = 2f),
            )
            val knobCenter = Offset(
                center.x + knobOffset.x * 0.48f,
                center.y + knobOffset.y * 0.48f,
            )
            drawCircle(
                color = SolarGold.copy(alpha = 0.9f),
                radius = size.minDimension * 0.21f,
                center = knobCenter,
            )
            drawCircle(
                color = SkyObsidian.copy(alpha = 0.6f),
                radius = size.minDimension * 0.09f,
                center = knobCenter,
            )
        }
    }
}

@Composable
fun RadarMinimap(
    world: WorldDefinition,
    playerX: Float,
    playerZ: Float,
    playerYaw: Float,
    claimedIds: Set<String>,
    remotePlayers: List<RoomPlayer>,
    localUid: String,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clip(CircleShape)
            .background(SkyObsidian.copy(alpha = 0.78f))
            .border(1.5.dp, EmeraldBlueprint.copy(alpha = 0.7f), CircleShape)
    ) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = w * 0.46f
        val scale = r / world.worldHalfSize

        // Grid rings
        drawCircle(EmeraldBlueprint.copy(alpha = 0.16f), r * 0.5f, Offset(cx, cy), style = Stroke(1f))
        drawCircle(EmeraldBlueprint.copy(alpha = 0.16f), r * 0.95f, Offset(cx, cy), style = Stroke(1f))

        // Clues
        world.clues.forEach { c ->
            drawCircle(
                color = Color(0xFF2EC4B6),
                radius = 3.5f,
                center = Offset(cx + c.x * scale, cy + c.z * scale),
            )
        }
        // Treasures
        world.treasures.forEach { t ->
            if (t.id !in claimedIds) {
                drawCircle(
                    color = SolarGold,
                    radius = 5f,
                    center = Offset(cx + t.x * scale, cy + t.z * scale),
                )
            }
        }
        // Remote players
        remotePlayers.forEach { rp ->
            if (rp.userId != localUid) {
                drawCircle(
                    color = parseComposeColor(rp.characterColor, Color(0xFFFF6B4A)),
                    radius = 4.5f,
                    center = Offset(cx + rp.x.toFloat() * scale, cy + rp.z.toFloat() * scale),
                )
            }
        }
        // Local player arrow
        val px = cx + playerX * scale
        val py = cy + playerZ * scale
        val rad = (playerYaw * PI / 180.0).toFloat()
        drawCircle(Color.White, 5.5f, Offset(px, py))
        drawLine(
            color = SolarGold,
            start = Offset(px, py),
            end = Offset(px + sin(rad) * 10f, py + cos(rad) * 10f),
            strokeWidth = 3f,
        )
    }
}

@Composable
fun GlowActionButton(
    text: String,
    icon: ImageVector,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(54.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = color,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
}
