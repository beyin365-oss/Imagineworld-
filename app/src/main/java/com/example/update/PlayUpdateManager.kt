package com.example.update

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.ActivityResult
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages real Google Play In-App Updates (both Flexible and Immediate flows).
 *
 * Important guarantees:
 * - Never wipes or overwrites user accounts, saved inventions, achievements, or game progress.
 * - Never claims automatic updates work on sideloaded APK installs; reports [AppUpdateState.SideloadedNotSupported].
 * - Gracefully handles cancelled, interrupted, offline, and failed update attempts.
 */
class PlayUpdateManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(appContext)

    val isPlayStoreInstall: Boolean = AppVersionInfo.isPlayStoreInstall(appContext)

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private val _bannerDismissed = MutableStateFlow(false)
    val bannerDismissed: StateFlow<Boolean> = _bannerDismissed.asStateFlow()

    private var cachedUpdateInfo: AppUpdateInfo? = null
    private var cachedMode: PreferredUpdateMode = PreferredUpdateMode.NONE
    private var lastAvailableVersionCode: Int? = null

    private val installStateListener = InstallStateUpdatedListener { installState ->
        when (installState.installStatus()) {
            InstallStatus.PENDING,
            InstallStatus.DOWNLOADING -> {
                _bannerDismissed.value = false
                _state.value = AppUpdateState.Downloading(
                    bytesDownloaded = installState.bytesDownloaded(),
                    totalBytesToDownload = installState.totalBytesToDownload(),
                )
            }
            InstallStatus.DOWNLOADED -> {
                _bannerDismissed.value = false
                val versionCode = lastAvailableVersionCode
                    ?: cachedUpdateInfo?.availableVersionCode()
                    ?: AppVersionInfo.versionCode
                _state.value = AppUpdateState.Downloaded(versionCode)
            }
            InstallStatus.CANCELED -> {
                _state.value = AppUpdateState.Cancelled(lastAvailableVersionCode)
            }
            InstallStatus.FAILED -> {
                Log.w(TAG, "Play in-app update failed with errorCode=${installState.installErrorCode()}")
                _state.value = AppUpdateState.Failed("Install error ${installState.installErrorCode()}")
            }
            InstallStatus.INSTALLED -> {
                cachedUpdateInfo = null
                cachedMode = PreferredUpdateMode.NONE
                _state.value = AppUpdateState.UpToDate(System.currentTimeMillis())
            }
            else -> Unit
        }
    }

    init {
        runCatching { appUpdateManager.registerListener(installStateListener) }
            .onFailure { Log.w(TAG, "Could not register Play update listener", it) }
    }

    /**
     * Checks Google Play for an available update.
     *
     * @param isManual true when initiated by the user from Profile (shows explicit status for
     * sideloaded installs, up-to-date, or errors); false for silent startup checks.
     */
    fun checkForUpdate(
        isManual: Boolean,
        immediateResumeLauncher: ActivityResultLauncher<IntentSenderRequest>? = null,
    ) {
        if (!isPlayStoreInstall) {
            if (isManual) {
                _state.value = AppUpdateState.SideloadedNotSupported
            }
            return
        }

        if (isManual) {
            _state.value = AppUpdateState.Checking
        }

        runCatching {
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { info ->
                    handleAppUpdateInfo(
                        info = info,
                        isManual = isManual,
                        immediateResumeLauncher = immediateResumeLauncher,
                    )
                }
                .addOnFailureListener { error ->
                    Log.w(TAG, "Play update check failed", error)
                    if (isManual) {
                        _state.value = AppUpdateState.Failed(error.localizedMessage)
                    }
                }
        }.onFailure { error ->
            Log.w(TAG, "Unable to query Play AppUpdateManager", error)
            if (isManual) {
                _state.value = AppUpdateState.Failed(error.localizedMessage)
            }
        }
    }

    private fun handleAppUpdateInfo(
        info: AppUpdateInfo,
        isManual: Boolean,
        immediateResumeLauncher: ActivityResultLauncher<IntentSenderRequest>?,
    ) {
        cachedUpdateInfo = info
        val availability = info.updateAvailability()

        // 1. If a flexible update finished downloading in the background, prompt to restart.
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
            lastAvailableVersionCode = info.availableVersionCode()
            _bannerDismissed.value = false
            _state.value = AppUpdateState.Downloaded(info.availableVersionCode())
            return
        }

        // 2. If an immediate update was interrupted earlier, resume it right away.
        if (availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
            lastAvailableVersionCode = info.availableVersionCode()
            cachedMode = PreferredUpdateMode.IMMEDIATE
            _bannerDismissed.value = false
            _state.value = AppUpdateState.UpdateAvailable(
                availableVersionCode = info.availableVersionCode(),
                isImmediate = true,
                priority = info.updatePriority(),
                stalenessDays = info.clientVersionStalenessDays(),
            )
            if (immediateResumeLauncher != null) {
                startUpdate(immediateResumeLauncher)
            }
            return
        }

        // 3. New update available on Google Play.
        if (availability == UpdateAvailability.UPDATE_AVAILABLE) {
            val priority = info.updatePriority()
            val staleness = info.clientVersionStalenessDays()
            val mode = AppVersionInfo.chooseUpdateMode(
                priority = priority,
                clientVersionStalenessDays = staleness,
                immediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
                flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
            )
            cachedMode = mode
            if (mode != PreferredUpdateMode.NONE) {
                lastAvailableVersionCode = info.availableVersionCode()
                _bannerDismissed.value = false
                _state.value = AppUpdateState.UpdateAvailable(
                    availableVersionCode = info.availableVersionCode(),
                    isImmediate = mode == PreferredUpdateMode.IMMEDIATE,
                    priority = priority,
                    stalenessDays = staleness,
                )
            } else if (isManual) {
                _state.value = AppUpdateState.UpToDate(System.currentTimeMillis())
            }
            return
        }

        // 4. Up to date.
        if (isManual) {
            _state.value = AppUpdateState.UpToDate(System.currentTimeMillis())
        }
    }

    /**
     * Launches the Google Play update sheet (Flexible or Immediate) using the cached [AppUpdateInfo].
     */
    fun startUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val info = cachedUpdateInfo
        if (info == null) {
            checkForUpdate(isManual = true, immediateResumeLauncher = launcher)
            return
        }

        val appUpdateType = when (cachedMode) {
            PreferredUpdateMode.IMMEDIATE -> AppUpdateType.IMMEDIATE
            PreferredUpdateMode.FLEXIBLE -> AppUpdateType.FLEXIBLE
            PreferredUpdateMode.NONE -> {
                _state.value = AppUpdateState.Failed("No compatible update flow is available.")
                return
            }
        }

        runCatching {
            val options = AppUpdateOptions.newBuilder(appUpdateType).build()
            appUpdateManager.startUpdateFlowForResult(info, launcher, options)
        }.onFailure { error ->
            Log.w(TAG, "Failed to launch Play in-app update flow", error)
            _state.value = AppUpdateState.Failed(error.localizedMessage)
        }
    }

    /**
     * Processes the result returned by Google Play's update confirmation dialog.
     */
    fun handleActivityResult(resultCode: Int) {
        when (resultCode) {
            Activity.RESULT_OK -> {
                // Play handles download & installation progress via InstallStateUpdatedListener.
            }
            Activity.RESULT_CANCELED -> {
                _bannerDismissed.value = true
                _state.value = AppUpdateState.Cancelled(lastAvailableVersionCode)
            }
            ActivityResult.RESULT_IN_APP_UPDATE_FAILED -> {
                _state.value = AppUpdateState.Failed("Google Play reported update failure.")
            }
        }
    }

    /**
     * Finishes installing a downloaded Flexible update. Android restarts the app safely
     * without clearing user data.
     */
    fun completeFlexibleUpdate() {
        runCatching { appUpdateManager.completeUpdate() }
            .onFailure { error ->
                Log.w(TAG, "Failed to complete downloaded Play update", error)
                _state.value = AppUpdateState.Failed(error.localizedMessage)
            }
    }

    /**
     * Called on `ON_RESUME` to catch downloaded flexible updates or interrupted immediate updates.
     */
    fun resumeIfNeeded(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        if (!isPlayStoreInstall) return
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                cachedUpdateInfo = info
                when {
                    info.installStatus() == InstallStatus.DOWNLOADED -> {
                        lastAvailableVersionCode = info.availableVersionCode()
                        _bannerDismissed.value = false
                        _state.value = AppUpdateState.Downloaded(info.availableVersionCode())
                    }
                    info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                        lastAvailableVersionCode = info.availableVersionCode()
                        cachedMode = PreferredUpdateMode.IMMEDIATE
                        startUpdate(launcher)
                    }
                }
            }
        }
    }

    fun dismissBanner() {
        _bannerDismissed.value = true
    }

    fun release() {
        runCatching { appUpdateManager.unregisterListener(installStateListener) }
    }

    private companion object {
        const val TAG = "PlayUpdateManager"
    }
}
