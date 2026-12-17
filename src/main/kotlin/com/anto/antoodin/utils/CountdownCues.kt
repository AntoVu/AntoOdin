package com.anto.antoodin.utils

import com.odtheking.odin.OdinMod
import com.odtheking.odin.utils.playSoundAtPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.minecraft.sounds.SoundEvents
import kotlin.math.ceil

/**
 * Sound cues and the HIT!/SHOOT! window for server-tick countdowns (Demon Invul Timer, Shoot Timer).
 * Beats at 2, 1.5, 1 and 0.5 s left and the first go sound at 0 follow server ticks, like the countdown. The other
 * go sounds and the go text then run on real time from that 0, so a lagging server can't make them stutter.
 */
object CountdownCues {
    private val sound get() = SoundEvents.NOTE_BLOCK_CHIME.value()
    /** How long HIT!/SHOOT! stays up, in real ms. */
    private const val GO_MS = 750L
    private const val GO_INTERVAL_MS = 250L
    private const val GO_COUNT = 3
    private const val BEAT_INTERVAL = 10 // server ticks
    private const val BEATS = 4

    /** Top of the timers' volume sliders: past 1 plays extra copies (see [playLoud]). */
    const val MAX_VOLUME = 3.0

    /** One countdown's go window. */
    class Timer {
        @Volatile private var goAt = 0L

        /**
         * Call once per server tick with the ticks left (0 on the tick the countdown ends), and once with the full
         * length when it starts if no server tick will report that value. [volume] 0 plays nothing. Netty-safe.
         */
        fun tick(left: Int, volume: Float) {
            if (left == 0) goAt = System.currentTimeMillis()
            if (volume <= 0f) return
            when {
                left == 0 -> OdinMod.scope.launch {
                    repeat(GO_COUNT) { i ->
                        if (i > 0) delay(GO_INTERVAL_MS)
                        playLoud(2f, volume)
                    }
                }
                left in 1..BEATS * BEAT_INTERVAL && left % BEAT_INTERVAL == 0 ->
                    playLoud(0.5f + 0.375f * (BEATS - left / BEAT_INTERVAL) / (BEATS - 1), volume)
            }
        }

        /** True while HIT!/SHOOT! should show. */
        fun going() = System.currentTimeMillis() - goAt < GO_MS

        fun reset() { goAt = 0L }
    }

    // Minecraft caps a sound's loudness at volume 1, so louder means several copies at once, each at volume / copies
    private fun playLoud(pitch: Float, volume: Float) {
        val copies = ceil(volume).toInt().coerceAtLeast(1)
        repeat(copies) { playSoundAtPlayer(sound, volume / copies, pitch) }
    }
}
