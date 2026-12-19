package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.InventionBlueprint
import com.example.model.SavedInvention
import com.example.model.UiState
import com.example.model.WORKSHOP_IDEA_CHIPS
import com.example.ui.components.BlueprintSilhouettePreview
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.CoralFlare
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBlueprint
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBorder
import com.example.ui.theme.SkyObsidian
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TwilightNavy

/**
 * Compact, translucent in-world AI Invention overlay docked to the bottom (portrait)
 * or side (wide/landscape) so the live 3D world continues rendering and moving unobstructed.
 */
@Composable
fun InWorldInventionPanel(
    forgeState: UiState<InventionBlueprint>,
    savedInventionsState: UiState<List<SavedInvention>>,
    availableScrap: Int,
    isCreative: Boolean,
    isCruising: Boolean,
    onToggleCruise: () -> Unit,
    onForge: (String) -> Unit,
    onPreviewInWorld: (InventionBlueprint) -> Unit,
    onQuickDeploy: (InventionBlueprint) -> Unit,
    onSave: (InventionBlueprint) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var prompt by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(0) } // 0 = Forge, 1 = Saved

    Surface(
        modifier = modifier
            .imePadding()
            .navigationBarsPadding(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
        color = SkyObsidian.copy(alpha = 0.80f),
        border = BorderStroke(1.5.dp, EmeraldBlueprint.copy(alpha = 0.65f)),
        shadowElevation = 14.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header: Title + Live Momentum Cruise toggle + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Live Workshop",
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isCreative) "∞" else "$availableScrap⚡",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBlueprint,
                    )
                }

                // Auto-Run momentum toggle pill (so players control movement while inventing!)
                Surface(
                    modifier = Modifier
                        .clickable { onToggleCruise() }
                        .testTag("overlay_autorun_toggle"),
                    shape = RoundedCornerShape(999.dp),
                    color = if (isCruising) EmeraldBlueprint.copy(alpha = 0.24f) else SurfaceSlate.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, if (isCruising) EmeraldBlueprint else MistBorder.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (isCruising) Icons.Filled.DirectionsRun else Icons.Filled.Pause,
                            contentDescription = null,
                            tint = if (isCruising) EmeraldBlueprint else CoolSilver,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (isCruising) "CRUISE ON" else "CRUISE OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCruising) EmeraldBlueprint else CoolSilver,
                        )
                    }
                }

                IconButton(onClick = onClose, modifier = Modifier.testTag("close_live_workshop")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close workshop", tint = IceWhite)
                }
            }

            // Tab Strip: Forge / Saved Blueprints
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayTabChip(
                    label = "AI FORGE",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier.weight(1f),
                )
                val savedCount = (savedInventionsState as? UiState.Success)?.data?.size ?: 0
                OverlayTabChip(
                    label = "SAVED ($savedCount)",
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier.weight(1f),
                )
            }

            if (activeTab == 0) {
                // Quick prompt input row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it.take(300) },
                        placeholder = {
                            Text(
                                "Helicopter, bridge, pusher, robot...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolSilver.copy(alpha = 0.75f),
                                maxLines = 1,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_workshop_prompt"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldBlueprint,
                            unfocusedBorderColor = MistBorder.copy(alpha = 0.5f),
                            focusedTextColor = IceWhite,
                            unfocusedTextColor = IceWhite,
                            focusedContainerColor = TwilightNavy.copy(alpha = 0.7f),
                            unfocusedContainerColor = TwilightNavy.copy(alpha = 0.55f),
                        ),
                    )
                    Button(
                        onClick = { onForge(prompt) },
                        enabled = forgeState !is UiState.Loading && forgeState !is UiState.Streaming,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("live_forge_button"),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("FORGE", style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Idea chips carousel
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WORKSHOP_IDEA_CHIPS) { idea ->
                        Surface(
                            modifier = Modifier.clickable { prompt = idea },
                            shape = RoundedCornerShape(999.dp),
                            color = SurfaceSlate.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = idea.take(26) + if (idea.length > 26) "…" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = IceWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Forge Status / Inline Preview Card
                when (forgeState) {
                    UiState.Idle -> Unit
                    UiState.Loading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = SolarGold, strokeWidth = 2.dp)
                            Text("Master Engineer AI is designing...", style = MaterialTheme.typography.bodyMedium, color = IceWhite)
                        }
                    }
                    is UiState.Streaming -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = EmeraldBlueprint, strokeWidth = 2.dp)
                            Text(forgeState.progressText, style = MaterialTheme.typography.bodyMedium, color = EmeraldBlueprint)
                        }
                    }
                    is UiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DangerRed.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = forgeState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IceWhite,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                    is UiState.Success -> {
                        val bp = forgeState.data
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = TwilightNavy.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, SolarGold.copy(alpha = 0.78f)),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    BlueprintSilhouettePreview(
                                        blueprint = bp,
                                        modifier = Modifier.size(56.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bp.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = IceWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${bp.category.displayName} • ${bp.scrapCost} Scrap • SPD +${bp.speedBonus.toInt()} • SPAN ${bp.bridgeSpan.toInt()}m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SolarGold,
                                        )
                                        Text(
                                            text = bp.feasibilityNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CoolSilver,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { onSave(bp) }) {
                                        Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save blueprint", tint = EmeraldBlueprint)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { onQuickDeploy(bp) },
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        border = BorderStroke(1.dp, MistBorder),
                                    ) {
                                        Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp), tint = IceWhite)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Quick Drop", style = MaterialTheme.typography.labelMedium, color = IceWhite)
                                    }
                                    Button(
                                        onClick = { onPreviewInWorld(bp) },
                                        modifier = Modifier.weight(1.25f).height(44.dp).testTag("preview_place_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldBlueprint, contentColor = SkyObsidian),
                                    ) {
                                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Preview & Place", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Saved Blueprints quick picker
                when (savedInventionsState) {
                    is UiState.Loading, UiState.Idle, is UiState.Streaming -> {
                        CircularProgressIndicator(Modifier.size(24.dp), color = EmeraldBlueprint)
                    }
                    is UiState.Error -> Text(savedInventionsState.message, color = CoralFlare)
                    is UiState.Success -> {
                        val saved = savedInventionsState.data
                        if (saved.isEmpty()) {
                            Text(
                                "Forge an invention in AI FORGE and tap the bookmark icon to reuse it anytime.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolSilver,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 175.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(saved, key = { it.id }) { item ->
                                    val bp = item.toBlueprint()
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = SurfaceSlate.copy(alpha = 0.9f),
                                        border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.45f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            BlueprintSilhouettePreview(blueprint = bp, modifier = Modifier.size(44.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(bp.name, style = MaterialTheme.typography.labelLarge, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${bp.category.displayName} • ${bp.scrapCost} Scrap", style = MaterialTheme.typography.labelSmall, color = SolarGold)
                                            }
                                            Button(
                                                onClick = { onPreviewInWorld(bp) },
                                                contentPadding = PaddingValues(horizontal = 12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBlueprint, contentColor = SkyObsidian),
                                                modifier = Modifier.height(38.dp),
                                            ) {
                                                Text("Place", style = MaterialTheme.typography.labelMedium)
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
}

/**
 * Minimal floating bottom control bar during Direct 3D Holographic Placement Mode.
 * Leaves >80% of the live 3D world open so players see exact positioning against terrain/chasm/boulders.
 */
@Composable
fun InWorldPlacementBar(
    blueprintName: String,
    statusText: String,
    valid: Boolean,
    distance: Float,
    rotationDeg: Float,
    dragMovesPlacement: Boolean,
    onToggleDragMode: () -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onDistanceChange: (Float) -> Unit,
    onConfirmDeploy: () -> Unit,
    onBackToWorkshop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(22.dp),
        color = SkyObsidian.copy(alpha = 0.84f),
        border = BorderStroke(1.5.dp, if (valid) EmeraldBlueprint else CoralFlare),
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        if (valid) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (valid) EmeraldBlueprint else CoralFlare,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "PLACING: $blueprintName",
                            style = MaterialTheme.typography.labelLarge,
                            color = IceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$statusText • ${rotationDeg.toInt()}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (valid) EmeraldBlueprint else CoralFlare,
                        )
                    }
                }
                // Drag mode toggle: Slide hologram vs Orbit camera
                Surface(
                    modifier = Modifier
                        .clickable { onToggleDragMode() }
                        .testTag("placement_drag_mode_toggle"),
                    shape = RoundedCornerShape(999.dp),
                    color = SurfaceSlate,
                    border = BorderStroke(1.dp, SolarGold.copy(alpha = 0.7f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            if (dragMovesPlacement) Icons.Filled.OpenWith else Icons.Filled.Explore,
                            contentDescription = null,
                            tint = SolarGold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (dragMovesPlacement) "DRAG: MOVE" else "DRAG: ORBIT",
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarGold,
                        )
                    }
                }
            }

            // Distance Slider + Rotate buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = onRotateLeft) {
                    Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Rotate left", tint = IceWhite)
                }
                Text("DIST", style = MaterialTheme.typography.labelSmall, color = CoolSilver)
                Slider(
                    value = distance.coerceIn(1.8f, 15f),
                    onValueChange = onDistanceChange,
                    valueRange = 1.8f..15f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = SolarGold,
                        activeTrackColor = EmeraldBlueprint,
                        inactiveTrackColor = SurfaceSlate,
                    ),
                )
                IconButton(onClick = onRotateRight) {
                    Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate right", tint = IceWhite)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onBackToWorkshop,
                    modifier = Modifier.weight(1f).height(46.dp),
                    border = BorderStroke(1.dp, MistBorder),
                ) {
                    Text("Back", color = IceWhite)
                }
                Button(
                    onClick = onConfirmDeploy,
                    enabled = valid,
                    modifier = Modifier.weight(1.7f).height(46.dp).testTag("confirm_deploy_here_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                ) {
                    Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("DEPLOY HERE", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OverlayTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldBlueprint.copy(alpha = 0.24f) else SurfaceSlate.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, if (selected) EmeraldBlueprint else MistBorder.copy(alpha = 0.4f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) EmeraldBlueprint else CoolSilver,
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 10.dp),
        )
    }
}
