package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CoolSilver
import com.example.ui.theme.CoralFlare
import com.example.ui.theme.EmeraldBlueprint
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistBorder
import com.example.ui.theme.SkyObsidian
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceSlate
import com.example.ui.theme.TwilightNavy
import com.example.update.AppUpdateState
import com.example.update.AppVersionInfo

/**
 * Floating non-blocking update notification shown when Google Play reports an available,
 * downloading, or ready-to-install update.
 */
@Composable
fun AppUpdateBanner(
    state: AppUpdateState,
    onStartUpdate: () -> Unit,
    onCompleteUpdate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        is AppUpdateState.UpdateAvailable -> {
            Surface(
                color = TwilightNavy.copy(alpha = 0.97f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (state.isImmediate) SolarGold else EmeraldBlueprint),
                shadowElevation = 8.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("app_update_banner"),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = if (state.isImmediate) SolarGold else EmeraldBlueprint,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.update_available_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (state.isImmediate) {
                                    stringResource(R.string.update_available_immediate_desc, state.availableVersionCode)
                                } else {
                                    stringResource(R.string.update_available_desc, state.availableVersionCode)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = CoolSilver,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!state.isImmediate) {
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("update_later_button"),
                            ) {
                                Text(stringResource(R.string.update_later_button), color = CoolSilver)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Button(
                            onClick = onStartUpdate,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isImmediate) SolarGold else EmeraldBlueprint,
                                contentColor = SkyObsidian,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("update_now_button"),
                        ) {
                            Text(stringResource(R.string.update_now_button), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        is AppUpdateState.Downloading -> {
            val progress = if (state.totalBytesToDownload > 0L) {
                (state.bytesDownloaded.toFloat() / state.totalBytesToDownload.toFloat()).coerceIn(0f, 1f)
            } else null
            Surface(
                color = TwilightNavy.copy(alpha = 0.96f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, EmeraldBlueprint.copy(alpha = 0.7f)),
                shadowElevation = 6.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("app_update_downloading_banner"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            tint = EmeraldBlueprint,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (progress != null) {
                                stringResource(R.string.update_downloading, (progress * 100).toInt())
                            } else {
                                stringResource(R.string.update_downloading_indeterminate)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = IceWhite,
                        )
                    }
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = EmeraldBlueprint,
                            trackColor = SurfaceSlate,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = EmeraldBlueprint,
                            trackColor = SurfaceSlate,
                        )
                    }
                }
            }
        }

        is AppUpdateState.Downloaded -> {
            Surface(
                color = TwilightNavy.copy(alpha = 0.97f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, SuccessGreen),
                shadowElevation = 8.dp,
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("app_update_ready_banner"),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.update_downloaded_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.update_downloaded_desc, state.availableVersionCode),
                                style = MaterialTheme.typography.bodySmall,
                                color = CoolSilver,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onCompleteUpdate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuccessGreen,
                            contentColor = SkyObsidian,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("update_restart_button"),
                    ) {
                        Text(stringResource(R.string.update_restart_button), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        else -> Unit
    }
}

/**
 * Profile card displaying installed `versionName`, `versionCode`, distribution channel
 * (Google Play vs Direct APK), and update check/install actions.
 */
@Composable
fun AppVersionUpdateCard(
    isPlayStoreInstall: Boolean,
    updateState: AppUpdateState,
    onCheckForUpdate: () -> Unit,
    onStartUpdate: () -> Unit,
    onCompleteUpdate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_version_update_card"),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceSlate,
        border = BorderStroke(1.dp, MistBorder.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = AppVersionInfo.displayVersion,
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = AppVersionInfo.applicationId,
                        style = MaterialTheme.typography.labelSmall,
                        color = CoolSilver,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isPlayStoreInstall) {
                        EmeraldBlueprint.copy(alpha = 0.16f)
                    } else {
                        SolarGold.copy(alpha = 0.16f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isPlayStoreInstall) EmeraldBlueprint else SolarGold,
                    ),
                ) {
                    Text(
                        text = stringResource(
                            if (isPlayStoreInstall) R.string.update_channel_play
                            else R.string.update_channel_sideload
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPlayStoreInstall) EmeraldBlueprint else SolarGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            when (updateState) {
                AppUpdateState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = EmeraldBlueprint,
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(R.string.update_checking),
                            style = MaterialTheme.typography.bodySmall,
                            color = CoolSilver,
                        )
                    }
                }
                is AppUpdateState.UpToDate -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.update_up_to_date),
                            style = MaterialTheme.typography.bodySmall,
                            color = SuccessGreen,
                        )
                    }
                }
                is AppUpdateState.UpdateAvailable -> {
                    Text(
                        text = if (updateState.isImmediate) {
                            stringResource(R.string.update_available_immediate_desc, updateState.availableVersionCode)
                        } else {
                            stringResource(R.string.update_available_desc, updateState.availableVersionCode)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SolarGold,
                    )
                }
                is AppUpdateState.Downloading -> {
                    val pct = if (updateState.totalBytesToDownload > 0L) {
                        ((updateState.bytesDownloaded * 100L) / updateState.totalBytesToDownload).toInt().coerceIn(0, 100)
                    } else null
                    Text(
                        text = if (pct != null) {
                            stringResource(R.string.update_downloading, pct)
                        } else {
                            stringResource(R.string.update_downloading_indeterminate)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldBlueprint,
                    )
                }
                is AppUpdateState.Downloaded -> {
                    Text(
                        text = stringResource(R.string.update_downloaded_desc, updateState.availableVersionCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = SuccessGreen,
                    )
                }
                AppUpdateState.SideloadedNotSupported -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Info, null, tint = SolarGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.update_sideload_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = CoolSilver,
                        )
                    }
                }
                is AppUpdateState.Cancelled -> {
                    Text(
                        text = stringResource(R.string.update_cancelled),
                        style = MaterialTheme.typography.bodySmall,
                        color = CoolSilver,
                    )
                }
                is AppUpdateState.Failed -> {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.ErrorOutline, null, tint = CoralFlare, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.update_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralFlare,
                        )
                    }
                }
                AppUpdateState.Idle -> {
                    if (!isPlayStoreInstall) {
                        Text(
                            text = stringResource(R.string.update_sideload_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = CoolSilver,
                        )
                    }
                }
            }

            when (updateState) {
                is AppUpdateState.UpdateAvailable -> {
                    Button(
                        onClick = onStartUpdate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (updateState.isImmediate) SolarGold else EmeraldBlueprint,
                            contentColor = SkyObsidian,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_update_now_button"),
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.update_now_button), fontWeight = FontWeight.Bold)
                    }
                }
                is AppUpdateState.Downloaded -> {
                    Button(
                        onClick = onCompleteUpdate,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuccessGreen,
                            contentColor = SkyObsidian,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_restart_update_button"),
                    ) {
                        Text(stringResource(R.string.update_restart_button), fontWeight = FontWeight.Bold)
                    }
                }
                else -> {
                    OutlinedButton(
                        onClick = onCheckForUpdate,
                        enabled = updateState !is AppUpdateState.Checking && updateState !is AppUpdateState.Downloading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_check_update_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.update_check_button),
                            color = EmeraldBlueprint,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
