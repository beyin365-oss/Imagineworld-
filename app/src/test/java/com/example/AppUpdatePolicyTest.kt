package com.example

import com.example.update.AppVersionInfo
import com.example.update.PreferredUpdateMode
import org.junit.Assert.assertEquals
import org.junit.Test

class AppUpdatePolicyTest {

    @Test
    fun lowPriorityFreshUpdateUsesFlexible() {
        val mode = AppVersionInfo.chooseUpdateMode(
            priority = 2,
            clientVersionStalenessDays = 3,
            immediateAllowed = true,
            flexibleAllowed = true,
        )
        assertEquals(PreferredUpdateMode.FLEXIBLE, mode)
    }

    @Test
    fun highPriorityUpdateUsesImmediateWhenAllowed() {
        val mode = AppVersionInfo.chooseUpdateMode(
            priority = AppVersionInfo.IMMEDIATE_UPDATE_PRIORITY_THRESHOLD,
            clientVersionStalenessDays = 0,
            immediateAllowed = true,
            flexibleAllowed = true,
        )
        assertEquals(PreferredUpdateMode.IMMEDIATE, mode)
    }

    @Test
    fun staleUpdateEscalatesToImmediate() {
        val mode = AppVersionInfo.chooseUpdateMode(
            priority = 1,
            clientVersionStalenessDays = AppVersionInfo.FLEXIBLE_STALENESS_DAYS_FOR_IMMEDIATE,
            immediateAllowed = true,
            flexibleAllowed = true,
        )
        assertEquals(PreferredUpdateMode.IMMEDIATE, mode)
    }

    @Test
    fun highPriorityFallsBackToFlexibleIfImmediateNotAllowed() {
        val mode = AppVersionInfo.chooseUpdateMode(
            priority = 5,
            clientVersionStalenessDays = 30,
            immediateAllowed = false,
            flexibleAllowed = true,
        )
        assertEquals(PreferredUpdateMode.FLEXIBLE, mode)
    }

    @Test
    fun lowPriorityFallsBackToImmediateIfOnlyImmediateAllowed() {
        val mode = AppVersionInfo.chooseUpdateMode(
            priority = 0,
            clientVersionStalenessDays = 1,
            immediateAllowed = true,
            flexibleAllowed = false,
        )
        assertEquals(PreferredUpdateMode.IMMEDIATE, mode)
    }

    @Test
    fun returnsNoneWhenNeitherFlowIsAllowed() {
        val mode = AppVersionInfo.chooseUpdateMode(
            priority = 5,
            clientVersionStalenessDays = 20,
            immediateAllowed = false,
            flexibleAllowed = false,
        )
        assertEquals(PreferredUpdateMode.NONE, mode)
    }
}
