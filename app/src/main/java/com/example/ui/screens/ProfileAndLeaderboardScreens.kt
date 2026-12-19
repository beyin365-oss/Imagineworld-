package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ALL_ACHIEVEMENTS
import com.example.model.LeaderboardEntry
import com.example.model.MatchRecord
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.safeBiome
import com.example.model.safeHat
import com.example.model.safeMode
import com.example.ui.components.AppVersionUpdateCard
import com.example.ui.components.CharacterPreviewBadge
import com.example.update.AppUpdateState
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.CoralFlare
import com.example.ui.theme.EmeraldBlueprint
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBorder
import com.example.ui.theme.SkyObsidian
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TwilightNavy

@Composable
fun LeaderboardScreen(
    leaderboardState: UiState<List<LeaderboardEntry>>,
    currentUid: String,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Box(
        modifier = Modifier.fillMaxSize().background(SkyObsidian).systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            ScreenTopBar("Global Leaderboard", onBack)
            when (leaderboardState) {
                is UiState.Loading, UiState.Idle, is UiState.Streaming -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = SolarGold)
                    }
                }
                is UiState.Error -> {
                    Text(leaderboardState.message, color = CoralFlare, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    val entries = leaderboardState.data
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (entries.isEmpty()) {
                            item {
                                Text("Play a match or forge an invention to appear on the board!", color = CoolSilver)
                            }
                        } else {
                            itemsIndexed(entries, key = { _, e -> e.userId }) { idx, entry ->
                                val isMe = entry.userId == currentUid
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isMe) EmeraldBlueprint.copy(alpha = 0.14f) else SurfaceSlate,
                                    border = BorderStroke(
                                        1.dp,
                                        if (idx == 0) SolarGold else if (isMe) EmeraldBlueprint else MistBorder.copy(alpha = 0.4f),
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (idx < 3) SolarGold else CoolSilver,
                                            modifier = Modifier.width(34.dp),
                                        )
                                        CharacterPreviewBadge(entry.characterColor, safeHat(entry.hatStyle), size = 44.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.displayName + if (isMe) " (You)" else "", style = MaterialTheme.typography.titleMedium, color = IceWhite)
                                            Text(
                                                "LVL ${entry.level} • ${entry.treasuresFound} relics • ${entry.inventionsCreated} builds",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CoolSilver,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("${entry.xp}", style = MaterialTheme.typography.titleLarge, color = SolarGold)
                                            Text("XP", style = MaterialTheme.typography.labelSmall, color = CoolSilver)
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
fun ProfileScreen(
    profile: UserProfile?,
    matchHistoryState: UiState<List<MatchRecord>>,
    isPlayStoreInstall: Boolean,
    updateState: AppUpdateState,
    onCheckForUpdate: () -> Unit,
    onStartUpdate: () -> Unit,
    onCompleteUpdate: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val xp = profile?.xp ?: 0L
    val level = profile?.level ?: 1L
    val xpInLevel = (xp % 200L) / 200f
    val unlocked = profile?.achievements?.toSet() ?: emptySet()

    Box(
        modifier = Modifier.fillMaxSize().background(SkyObsidian).systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
            ScreenTopBar("Profile & Achievements", onBack)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = TwilightNavy,
                        border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.6f)),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                CharacterPreviewBadge(profile?.characterColor ?: "#2EC4B6", safeHat(profile?.hatStyle), size = 68.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile?.displayName ?: "Explorer", style = MaterialTheme.typography.headlineMedium, color = IceWhite)
                                    Text("Level $level Explorer • $xp XP", style = MaterialTheme.typography.labelLarge, color = SolarGold)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { xpInLevel },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = SolarGold,
                                trackColor = SurfaceSlate,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                ProfileStat("MATCHES", "${profile?.matchesPlayed ?: 0}")
                                ProfileStat("WINS", "${profile?.matchesWon ?: 0}")
                                ProfileStat("RELICS", "${profile?.treasuresFound ?: 0}")
                                ProfileStat("BUILDS", "${profile?.inventionsCreated ?: 0}")
                            }
                        }
                    }
                }

                item {
                    Text("ACHIEVEMENTS (${unlocked.size}/${ALL_ACHIEVEMENTS.size})", style = MaterialTheme.typography.labelMedium, color = CoolSilver)
                }

                items(ALL_ACHIEVEMENTS, key = { it.id }) { badge ->
                    val earned = badge.id in unlocked
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (earned) SolarGold.copy(alpha = 0.14f) else SurfaceSlate,
                        border = BorderStroke(1.dp, if (earned) SolarGold else MistBorder.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (earned) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (earned) SolarGold else CoolSilver,
                                modifier = Modifier.size(24.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(badge.title, style = MaterialTheme.typography.titleMedium, color = if (earned) IceWhite else CoolSilver)
                                Text(badge.description, style = MaterialTheme.typography.bodyMedium, color = CoolSilver)
                            }
                        }
                    }
                }

                item {
                    Text("RECENT MATCH HISTORY", style = MaterialTheme.typography.labelMedium, color = CoolSilver)
                }

                when (matchHistoryState) {
                    is UiState.Loading, UiState.Idle, is UiState.Streaming -> {
                        item { CircularProgressIndicator(color = EmeraldBlueprint, modifier = Modifier.size(26.dp)) }
                    }
                    is UiState.Error -> {
                        item { Text(matchHistoryState.message, color = CoralFlare) }
                    }
                    is UiState.Success -> {
                        val matches = matchHistoryState.data
                        if (matches.isEmpty()) {
                            item { Text("No completed matches yet. Jump into a Treasure Hunt!", color = CoolSilver) }
                        } else {
                            items(matches, key = { it.id }) { m ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = SurfaceSlate,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(
                                                "${safeBiome(m.biome).displayName} • ${safeMode(m.mode).label}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = IceWhite,
                                            )
                                            Text(
                                                "${m.treasuresCollected} relics • ${m.inventionsDeployed} inventions • ${m.durationSec}s",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CoolSilver,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(if (m.won) "WIN" else "#${m.placement}", style = MaterialTheme.typography.labelLarge, color = if (m.won) SolarGold else CoolSilver)
                                            Text("+${m.xpEarned} XP", style = MaterialTheme.typography.labelSmall, color = EmeraldBlueprint)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.update_section_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = CoolSilver,
                    )
                    Spacer(Modifier.height(8.dp))
                    AppVersionUpdateCard(
                        isPlayStoreInstall = isPlayStoreInstall,
                        updateState = updateState,
                        onCheckForUpdate = onCheckForUpdate,
                        onStartUpdate = onStartUpdate,
                        onCompleteUpdate = onCompleteUpdate,
                    )
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CoralFlare)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", color = CoralFlare, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = IceWhite)
        Text(label, style = MaterialTheme.typography.labelSmall, color = CoolSilver)
    }
}
