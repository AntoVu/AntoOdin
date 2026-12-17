package com.anto.antoodin.utils

import com.odtheking.odin.OdinMod
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.playSoundAtPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents

/**
 * Sound cues and the HIT!/SHOOT! window for server-tick countdowns (Demon Invul Timer, Shoot Timer).
 * Beats every [beatInterval] ticks over the last [BEATS] * [beatInterval] ticks and the first go sound at 0 follow
 * server ticks, like the countdown. The rest of the go sounds and the go text then run on real time from that 0,
 * so a lagging server can't make them stutter.
 * The values are vars so `/ao dev cues` can tune them live; they reset on restart.
 */
object CountdownCues {
    // ponytail: tuning values live only in memory; bake the chosen ones in here once settled
    @Volatile var sound: SoundEvent = SoundEvents.NOTE_BLOCK_PLING.value()
    /** How long HIT!/SHOOT! stays up, in real ms. */
    @Volatile var goMs = 750L
    /** Real ms between the go sounds after the first. */
    @Volatile var goIntervalMs = 250L
    @Volatile var goCount = 3
    /** Server ticks between beats: 2, 1.5, 1 and 0.5 s left at 10. */
    @Volatile var beatInterval = 10
    /** Shifts the server-tick cues, in ticks: negative plays earlier than the display. */
    @Volatile var offset = 0

    private const val BEATS = 4

    /** One countdown's go window. */
    class Timer {
        @Volatile private var goAt = 0L

        /**
         * Call once per server tick with the ticks left (0 on the tick the countdown ends), and once with the full
         * length when it starts if no server tick will report that value. Netty-safe.
         */
        fun tick(left: Int, sounds: Boolean) {
            if (left == 0) goAt = System.currentTimeMillis()
            if (!sounds) return
            val t = left + offset
            when {
                t == 0 -> OdinMod.scope.launch {
                    repeat(goCount) { i ->
                        if (i > 0) delay(goIntervalMs)
                        playSoundAtPlayer(sound, 1f, 2f)
                    }
                }
                t in 1..BEATS * beatInterval && t % beatInterval == 0 ->
                    playSoundAtPlayer(sound, 1f, 0.5f + 0.375f * (BEATS - t / beatInterval) / (BEATS - 1))
            }
        }

        /** True while HIT!/SHOOT! should show. */
        fun going() = System.currentTimeMillis() - goAt < goMs

        fun reset() { goAt = 0L }
    }

    /** /ao dev cues: no args prints the values; otherwise sets them (sound id without "minecraft:"). */
    fun command(id: String?, display: Int?, interval: Int?, shift: Int?, beat: Int?): Boolean {
        if (id != null) {
            sound = SoundEvent.createVariableRangeEvent(Identifier.tryParse(id) ?: return false.also { modMessage("§cBad sound id: $id") })
            display?.let { goMs = it.coerceIn(50, 5000).toLong() }
            interval?.let { goIntervalMs = it.coerceIn(10, 2000).toLong() }
            shift?.let { offset = it.coerceIn(-20, 20) }
            beat?.let { beatInterval = it.coerceIn(1, 40) }
        }
        modMessage("Cues: sound §e${sound.location()}§r, display §e${goMs}ms§r, go every §e${goIntervalMs}ms§r (x$goCount), " +
            "offset §e${offset}t§r, beats every §e${beatInterval}t§r.")
        return true
    }
}
