package com.example.update

import android.content.Context
import android.os.Build
import com.example.BuildConfig

/**
 * Centralized version metadata and Play Store install-source detection.
 *
 * Update strategy thresholds:
 * - Play Developer API `inAppUpdatePriority` >= [IMMEDIATE_UPDATE_PRIORITY_THRESHOLD] (4 or 5)
 *   requests an Immediate update flow (critical compatibility or security fix).
 * - Updates that remain unapplied for >= [FLEXIBLE_STALENESS_DAYS_FOR_IMMEDIATE] days escalate
 *   from Flexible to Immediate when allowed by Google Play.
 */
object AppVersionInfo {
    const val PLAY_STORE_PACKAGE = "com.android.vending"
    const val IMMEDIATE_UPDATE_PRIORITY_THRESHOLD = 4
    const val FLEXIBLE_STALENESS_DAYS_FOR_IMMEDIATE = 14

    val versionCode: Int get() = BuildConfig.VERSION_CODE
    val versionName: String get() = BuildConfig.VERSION_NAME
    val applicationId: String get() = BuildConfig.APPLICATION_ID
    val displayVersion: String get() = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"

    /**
     * Checks whether the currently installed APK/AAB was delivered by Google Play.
     * Automatic Google Play in-app updates only apply when this returns `true`.
     */
    fun isPlayStoreInstall(context: Context): Boolean {
        return runCatching {
            val pm = context.packageManager
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
            installer == PLAY_STORE_PACKAGE
        }.getOrDefault(false)
    }

    /**
     * Pure policy helper used by [PlayUpdateManager] and unit tests to choose between
     * Immediate and Flexible flows based on Play priority, staleness, and allowed flags.
     */
    fun chooseUpdateMode(
        priority: Int,
        clientVersionStalenessDays: Int?,
        immediateAllowed: Boolean,
        flexibleAllowed: Boolean,
    ): PreferredUpdateMode {
        val wantsImmediate =
            priority >= IMMEDIATE_UPDATE_PRIORITY_THRESHOLD ||
                (clientVersionStalenessDays != null &&
                    clientVersionStalenessDays >= FLEXIBLE_STALENESS_DAYS_FOR_IMMEDIATE)

        return when {
            wantsImmediate && immediateAllowed -> PreferredUpdateMode.IMMEDIATE
            flexibleAllowed -> PreferredUpdateMode.FLEXIBLE
            immediateAllowed -> PreferredUpdateMode.IMMEDIATE
            else -> PreferredUpdateMode.NONE
        }
    }
}

enum class PreferredUpdateMode {
    NONE,
    FLEXIBLE,
    IMMEDIATE,
}
