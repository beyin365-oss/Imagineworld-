package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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

@Composable
fun InventionWorkshopScreen(
    forgeState: UiState<InventionBlueprint>,
    savedInventionsState: UiState<List<SavedInvention>>,
    canDeployInWorld: Boolean,
    availableScrap: Int?,
    onForge: (String) -> Unit,
    onSave: (InventionBlueprint) -> Unit,
    onDeploy: (InventionBlueprint) -> Unit,
    onDeleteSaved: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var prompt by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SkyObsidian.copy(alpha = 0.96f))
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = SolarGold)
                    Column {
                        Text("AI Invention Workshop", style = MaterialTheme.typography.headlineMedium, color = IceWhite)
                        if (availableScrap != null) {
                            Text("Available Scrap: $availableScrap", style = MaterialTheme.typography.labelSmall, color = EmeraldBlueprint)
                        }
                    }
                }
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.Close, contentDescription = "Close Workshop", tint = IceWhite)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Prompt input + Forge button
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = TwilightNavy,
                        border = BorderStroke(1.dp, EmeraldBlueprint.copy(alpha = 0.55f)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Describe any machine, vehicle, bridge, robot, or decoy:",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolSilver,
                            )
                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it.take(360) },
                                placeholder = { Text("e.g. Build a small helicopter that can fly across the canyon...") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("workshop_prompt_input"),
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(WORKSHOP_IDEA_CHIPS) { idea ->
                                    Surface(
                                        modifier = Modifier.clickable { prompt = idea },
                                        shape = RoundedCornerShape(999.dp),
                                        color = SurfaceSlate,
                                        border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.6f)),
                                    ) {
                                        Text(
                                            text = idea.take(30) + if (idea.length > 30) "…" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IceWhite,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = { onForge(prompt) },
                                enabled = forgeState !is UiState.Loading && forgeState !is UiState.Streaming,
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("forge_invention_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("FORGE 3D INVENTION", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Live Forging / Result Card
                when (forgeState) {
                    is UiState.Idle -> Unit
                    is UiState.Loading -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = SurfaceSlate,
                            ) {
                                Row(
                                    modifier = Modifier.padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(Modifier.size(26.dp), color = SolarGold, strokeWidth = 2.5.dp)
                                    Text("Consulting Master Engineer AI...", style = MaterialTheme.typography.bodyLarge, color = IceWhite)
                                }
                            }
                        }
                    }
                    is UiState.Streaming -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = SurfaceSlate,
                                border = BorderStroke(1.dp, EmeraldBlueprint.copy(alpha = 0.5f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(Modifier.size(26.dp), color = EmeraldBlueprint, strokeWidth = 2.5.dp)
                                    Text(forgeState.progressText, style = MaterialTheme.typography.bodyMedium, color = EmeraldBlueprint)
                                }
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = DangerRed.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.55f)),
                            ) {
                                Text(
                                    text = forgeState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = IceWhite,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        val bp = forgeState.data
                        item {
                            BlueprintResultCard(
                                blueprint = bp,
                                canDeployInWorld = canDeployInWorld,
                                onSave = { onSave(bp) },
                                onDeploy = { onDeploy(bp) },
                            )
                        }
                    }
                }

                // Saved Blueprint Library
                item {
                    Text("SAVED BLUEPRINTS", style = MaterialTheme.typography.labelMedium, color = CoolSilver)
                }

                when (savedInventionsState) {
                    is UiState.Loading, UiState.Idle, is UiState.Streaming -> {
                        item { CircularProgressIndicator(color = EmeraldBlueprint, modifier = Modifier.size(28.dp)) }
                    }
                    is UiState.Error -> {
                        item { Text(savedInventionsState.message, color = CoralFlare) }
                    }
                    is UiState.Success -> {
                        val saved = savedInventionsState.data
                        if (saved.isEmpty()) {
                            item {
                                Text(
                                    "Your forged inventions saved here can be deployed instantly in any match!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoolSilver,
                                )
                            }
                        } else {
                            items(saved, key = { it.id }) { item ->
                                val bp = item.toBlueprint()
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = SurfaceSlate,
                                    border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.45f)),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        BlueprintSilhouettePreview(blueprint = bp, modifier = Modifier.size(64.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bp.name, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                                            Text(
                                                "${bp.category.displayName} • ${bp.scrapCost} Scrap • ${bp.energyCost} Energy",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SolarGold,
                                            )
                                            Text(bp.feasibilityNote, style = MaterialTheme.typography.bodyMedium, color = CoolSilver, maxLines = 1)
                                        }
                                        if (canDeployInWorld) {
                                            Button(
                                                onClick = { onDeploy(bp) },
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBlueprint, contentColor = SkyObsidian),
                                            ) {
                                                Text("Deploy")
                                            }
                                        }
                                        IconButton(onClick = { onDeleteSaved(item.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete blueprint", tint = CoolSilver)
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
private fun BlueprintResultCard(
    blueprint: InventionBlueprint,
    canDeployInWorld: Boolean,
    onSave: () -> Unit,
    onDeploy: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = TwilightNavy,
        border = BorderStroke(1.5.dp, SolarGold.copy(alpha = 0.8f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(blueprint.name, style = MaterialTheme.typography.headlineMedium, color = IceWhite)
                    Text(blueprint.category.roleHint, style = MaterialTheme.typography.bodyMedium, color = EmeraldBlueprint)
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (blueprint.feasible) EmeraldBlueprint.copy(alpha = 0.2f) else CoralFlare.copy(alpha = 0.2f),
                ) {
                    Text(
                        text = if (blueprint.feasible) "FEASIBLE" else "ADJUSTED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (blueprint.feasible) EmeraldBlueprint else CoralFlare,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            BlueprintSilhouettePreview(blueprint = blueprint, modifier = Modifier.fillMaxWidth().height(136.dp))

            Text(blueprint.feasibilityNote, style = MaterialTheme.typography.bodyMedium, color = CoolSilver)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniSpecChip("SPD", "+${blueprint.speedBonus.toInt()}", Modifier.weight(1f))
                MiniSpecChip("LIFT", "${blueprint.liftPower.toInt()}", Modifier.weight(1f))
                MiniSpecChip("SPAN", "${blueprint.bridgeSpan.toInt()}m", Modifier.weight(1f))
                MiniSpecChip("PUSH", "${blueprint.pushForce.toInt()}", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniSpecChip("SCRAP", "${blueprint.scrapCost}", Modifier.weight(1f))
                MiniSpecChip("ENERGY", "${blueprint.energyCost}", Modifier.weight(1f))
                MiniSpecChip("WEIGHT", "${blueprint.weight.toInt()}kg", Modifier.weight(1f))
                MiniSpecChip("HP", "${blueprint.durability}", Modifier.weight(1f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onSave,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_blueprint_button"),
                ) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save")
                }
                if (canDeployInWorld) {
                    Button(
                        onClick = onDeploy,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("deploy_blueprint_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = SkyObsidian),
                    ) {
                        Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Deploy Now", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniSpecChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = SurfaceSlate) {
        Column(modifier = Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = CoolSilver)
            Text(value, style = MaterialTheme.typography.labelLarge, color = IceWhite)
        }
    }
}
