package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppScreen
import com.example.model.GameMode
import com.example.model.UserProfile
import com.example.model.WorldBiome
import com.example.model.safeHat
import com.example.ui.components.CharacterPreviewBadge
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.CoralFlare
import com.example.ui.theme.EmeraldBlueprint
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBorder
import com.example.ui.theme.SkyObsidian
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TwilightNavy
import com.example.ui.theme.VioletSpark

fun biomeImageRes(biome: WorldBiome): Int = when (biome) {
    WorldBiome.SUNSPIRE -> R.drawable.img_biome_ruins_1797667666897
    WorldBiome.AMBER_CANYON -> R.drawable.img_biome_canyon_1797667666273
    WorldBiome.AURORA_PEAKS -> R.drawable.img_biome_frost_1797667666796
}

@Composable
fun HomeHubScreen(
    profile: UserProfile?,
    selectedBiome: WorldBiome,
    selectedMode: GameMode,
    isMuted: Boolean,
    isBusy: Boolean,
    onPlayNow: () -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onToggleMute: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SkyObsidian)
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: Player Profile chip + Sound toggle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onNavigate(AppScreen.PROFILE) }
                            .background(SurfaceSlate)
                            .padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CharacterPreviewBadge(
                            colorHex = profile?.characterColor ?: "#2EC4B6",
                            hatStyle = safeHat(profile?.hatStyle),
                            size = 42.dp,
                        )
                        Column {
                            Text(
                                text = profile?.displayName ?: "Explorer",
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite,
                            )
                            Text(
                                text = "LVL ${profile?.level ?: 1} • ${profile?.xp ?: 0} XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarGold,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { onNavigate(AppScreen.LEADERBOARD) }) {
                            Icon(Icons.Filled.Leaderboard, contentDescription = "Leaderboard", tint = SolarGold)
                        }
                        IconButton(onClick = onToggleMute) {
                            Icon(
                                imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                                tint = CoolSilver,
                            )
                        }
                    }
                }
            }

            // Hero World Banner + PLAY NOW
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(TwilightNavy),
                ) {
                    Image(
                        painter = painterResource(id = biomeImageRes(selectedBiome)),
                        contentDescription = selectedBiome.displayName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        SkyObsidian.copy(alpha = 0.15f),
                                        SkyObsidian.copy(alpha = 0.45f),
                                        SkyObsidian.copy(alpha = 0.92f),
                                    )
                                )
                            )
                    )
                    Surface(
                        modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = SkyObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, EmeraldBlueprint.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = selectedMode.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBlueprint,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                    ) {
                        Text(
                            text = selectedBiome.displayName,
                            style = MaterialTheme.typography.headlineLarge,
                            color = IceWhite,
                        )
                        Text(
                            text = selectedBiome.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoolSilver,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onPlayNow,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolarGold,
                                contentColor = SkyObsidian,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("play_now_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = SkyObsidian, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PLAY NOW", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Game Mode Selector Carousel
            item {
                Text("GAME MODES", style = MaterialTheme.typography.labelMedium, color = CoolSilver)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(GameMode.entries) { mode ->
                        val active = mode == selectedMode
                        Surface(
                            modifier = Modifier
                                .width(168.dp)
                                .clickable { onSelectMode(mode) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) EmeraldBlueprint.copy(alpha = 0.18f) else SurfaceSlate,
                            border = BorderStroke(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) EmeraldBlueprint else MistBorder.copy(alpha = 0.45f),
                            ),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (active) EmeraldBlueprint else IceWhite,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoolSilver,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }

            // Primary Navigation Grid
            item {
                Text("ADVENTURE HUB", style = MaterialTheme.typography.labelMedium, color = CoolSilver)
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HubActionTile(
                            title = "Multiplayer Lobby",
                            subtitle = "Create or join live rooms",
                            icon = Icons.Filled.Groups,
                            accent = EmeraldBlueprint,
                            onClick = { onNavigate(AppScreen.LOBBY) },
                            modifier = Modifier.weight(1f).testTag("open_lobby_tile"),
                        )
                        HubActionTile(
                            title = "AI Workshop",
                            subtitle = "Forge 3D inventions",
                            icon = Icons.Filled.AutoAwesome,
                            accent = SolarGold,
                            onClick = { onNavigate(AppScreen.WORKSHOP) },
                            modifier = Modifier.weight(1f).testTag("open_workshop_tile"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HubActionTile(
                            title = "World Select",
                            subtitle = "3 distinct 3D biomes",
                            icon = Icons.Filled.Public,
                            accent = VioletSpark,
                            onClick = { onNavigate(AppScreen.WORLD_SELECT) },
                            modifier = Modifier.weight(1f),
                        )
                        HubActionTile(
                            title = "Explorer Style",
                            subtitle = "Colors & unlocked hats",
                            icon = Icons.Filled.Person,
                            accent = CoralFlare,
                            onClick = { onNavigate(AppScreen.CHARACTER) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HubActionTile(
                            title = "Leaderboard",
                            subtitle = "Top global hunters",
                            icon = Icons.Filled.Leaderboard,
                            accent = SolarGold,
                            onClick = { onNavigate(AppScreen.LEADERBOARD) },
                            modifier = Modifier.weight(1f),
                        )
                        HubActionTile(
                            title = "Profile & Badges",
                            subtitle = "${profile?.achievements?.size ?: 0} unlocked • History",
                            icon = Icons.Filled.EmojiEvents,
                            accent = EmeraldBlueprint,
                            onClick = { onNavigate(AppScreen.PROFILE) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Stats Strip
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = TwilightNavy,
                    border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        MiniStat("TREASURES", "${profile?.treasuresFound ?: 0}", SolarGold)
                        MiniStat("INVENTIONS", "${profile?.inventionsCreated ?: 0}", EmeraldBlueprint)
                        MiniStat("WINS", "${profile?.matchesWon ?: 0}", CoralFlare)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HubActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(98.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceSlate,
        border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = IceWhite, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = CoolSilver, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = CoolSilver)
    }
}
