package com.retro.vfdlauncher.data.media

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pure decision for resuming media after the car is switched back on; unit-tested. */
object ResumeRule {
    /**
     * A pause this close before switching off still counts as playing: the head unit pauses the
     * player itself when the ignition goes off, just before it sleeps.
     */
    const val GRACE_MS = 15_000L

    /** Heartbeats are 20 s apart while awake; a longer gap in wall-clock time means the unit slept. */
    const val SLEEP_GAP_MS = 90_000L

    /** A screen that was off for less than this was only blanked, not switched off with the car. */
    const val MIN_OFF_MS = 30_000L

    fun wasPlayingAtOff(lastPlayingAt: Long, offAt: Long): Boolean =
        lastPlayingAt > 0L && offAt > 0L && lastPlayingAt >= offAt - GRACE_MS

    fun slept(lastBeat: Long, now: Long): Boolean = lastBeat > 0L && now - lastBeat > SLEEP_GAP_MS
}

/**
 * Remembers which source was playing and when, so the home screen can start it again when the car
 * is switched back on: after the unit's sleep (screen on again, or a gap in the heartbeat) or after
 * a full boot. Kept in preferences so it survives the process being killed.
 */
class ResumeKeeper(context: Context) {

    private val prefs = context.getSharedPreferences("resume", Context.MODE_PRIVATE)

    /** Source name (Source.RADIO / Source.MUSIC) last heard playing, or null. */
    val lastSource: String? get() = prefs.getString(KEY_SOURCE, null)
    val lastPlayingAt: Long get() = prefs.getLong(KEY_PLAYING_AT, 0L)
    val lastBeat: Long get() = prefs.getLong(KEY_BEAT, 0L)

    /** Something is playing now from [source]. */
    fun markPlaying(source: String, now: Long = System.currentTimeMillis()) {
        prefs.edit().putString(KEY_SOURCE, source).putLong(KEY_PLAYING_AT, now).apply()
    }

    /** Heartbeat; returns the time the unit went to sleep if this beat comes after a sleep, else null. */
    fun beat(now: Long = System.currentTimeMillis()): Long? {
        val last = lastBeat
        prefs.edit().putLong(KEY_BEAT, now).apply()
        return if (ResumeRule.slept(last, now)) last else null
    }

    fun markScreenOff(now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_SCREEN_OFF, now).putLong(KEY_BEAT, now).apply()
    }

    /** Screen back on: the time it went off if that was a real switch-off, else null. */
    fun takeScreenOff(now: Long = System.currentTimeMillis()): Long? {
        val off = prefs.getLong(KEY_SCREEN_OFF, 0L)
        prefs.edit().remove(KEY_SCREEN_OFF).apply()
        return off.takeIf { it > 0L && now - it >= ResumeRule.MIN_OFF_MS }
    }

    /** One wake is handled once, whichever signal sees it first. */
    fun claimWake(offAt: Long): Boolean {
        val handled = prefs.getLong(KEY_HANDLED_OFF, 0L)
        if (kotlin.math.abs(handled - offAt) < ResumeRule.SLEEP_GAP_MS) return false
        prefs.edit().putLong(KEY_HANDLED_OFF, offAt).apply()
        return true
    }

    /** What the last wake did, for the session inspector. */
    fun report(text: String) {
        val at = SimpleDateFormat("dd/MM HH:mm:ss", Locale.ROOT).format(Date())
        prefs.edit().putString(KEY_REPORT, "$at $text").apply()
    }

    fun describe(): String = buildString {
        val f = SimpleDateFormat("dd/MM HH:mm:ss", Locale.ROOT)
        fun t(ms: Long) = if (ms <= 0L) "never" else f.format(Date(ms))
        appendLine("RESUME ON START")
        appendLine("  last playing: ${lastSource ?: "-"} at ${t(lastPlayingAt)}")
        appendLine("  last heartbeat: ${t(lastBeat)}")
        appendLine("  last wake: ${prefs.getString(KEY_REPORT, null) ?: "none yet"}")
    }

    private companion object {
        const val KEY_SOURCE = "source"
        const val KEY_PLAYING_AT = "playingAt"
        const val KEY_BEAT = "beat"
        const val KEY_SCREEN_OFF = "screenOff"
        const val KEY_HANDLED_OFF = "handledOff"
        const val KEY_REPORT = "report"
    }
}
