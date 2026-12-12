package com.retro.vfdlauncher

import com.retro.vfdlauncher.data.media.ResumeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeRuleTest {

    private val off = 1_000_000_000L

    @Test
    fun playingWhenSwitchedOffResumes() {
        assertTrue(ResumeRule.wasPlayingAtOff(lastPlayingAt = off - 5_000, offAt = off))
    }

    @Test
    fun theUnitsOwnPauseJustBeforeSleepStillCounts() {
        // The unit pauses the player as the ignition goes off: 10 s before the screen goes dark.
        assertTrue(ResumeRule.wasPlayingAtOff(lastPlayingAt = off - 10_000, offAt = off))
    }

    @Test
    fun pausedByTheDriverEarlierDoesNotResume() {
        assertFalse(ResumeRule.wasPlayingAtOff(lastPlayingAt = off - 5 * 60_000, offAt = off))
        assertFalse(ResumeRule.wasPlayingAtOff(lastPlayingAt = 0, offAt = off))
        assertFalse(ResumeRule.wasPlayingAtOff(lastPlayingAt = off, offAt = 0))
    }

    @Test
    fun sleepIsAGapInTheHeartbeat() {
        assertFalse(ResumeRule.slept(lastBeat = off, now = off + 20_000))
        assertTrue(ResumeRule.slept(lastBeat = off, now = off + 10 * 60_000))
        assertFalse(ResumeRule.slept(lastBeat = 0, now = off))
    }
}
