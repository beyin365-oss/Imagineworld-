package com.example.update

/**
 * Represents the lifecycle state of Google Play In-App Updates.
 */
sealed class AppUpdateState {
    data object Idle : AppUpdateState()
    data object Checking : AppUpdateState()
    data class UpToDate(val lastCheckedEpochMs: Long) : AppUpdateState()
    data class UpdateAvailable(
        val availableVersionCode: Int,
        val isImmediate: Boolean,
        val priority: Int,
        val stalenessDays: Int?,
    ) : AppUpdateState()
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytesToDownload: Long,
    ) : AppUpdateState()
    data class Downloaded(val availableVersionCode: Int) : AppUpdateState()
    data object SideloadedNotSupported : AppUpdateState()
    data class Cancelled(val availableVersionCode: Int? = null) : AppUpdateState()
    data class Failed(val reason: String? = null) : AppUpdateState()
}
