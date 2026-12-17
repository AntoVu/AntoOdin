package com.anto.antoodin.utils

import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.playSoundAtPlayer
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents

/**
 * Sound cues for server-tick countdowns (Demon Invul Timer, Shoot Timer): 3 rising beats [beatInterval] apart before 0,
 * then the "go" sound every [goInterval] while HIT!/SHOOT! shows for [goTicks].
 * The values are vars so `/ao dev cues` can tune them live; they reset on restart.
 */
object CountdownCues {
    // ponytail: tuning values live only in memory; bake the chosen ones in here once settled
    @Volatile var sound: SoundEvent = SoundEvents.NOTE_BLOCK_PLING.value()
    /** How long HIT!/SHOOT! stays up, in ticks. */
    @Volatile var goTicks = 20
    @Volatile var goInterval = 5
    @Volatile var beatInterval = 10
    /** Shifts every cue, in ticks: negative plays earlier than the display. */
    @Volatile var offset = 0

    private const val BEATS = 3

    /** Call once per server tick with the ticks left until 0 (0 and below while the go text shows). Netty-safe. */
    fun play(left: Int) {
        val t = left + offset
        when {
            t in -goTicks + 1..0 && -t % goInterval == 0 -> playSoundAtPlayer(sound, 1f, 2f)
            t in 1..BEATS * beatInterval && t % beatInterval == 0 ->
                playSoundAtPlayer(sound, 1f, 0.5f + 0.375f * (BEATS - t / beatInterval) / (BEATS - 1))
        }
    }

    /** /ao dev cues: no args prints the values; otherwise sets them (sound id without "minecraft:"). */
    fun command(id: String?, display: Int?, interval: Int?, shift: Int?, beat: Int?): Boolean {
        if (id != null) {
            sound = SoundEvent.createVariableRangeEvent(Identifier.tryParse(id) ?: return false.also { modMessage("§cBad sound id: $id") })
            display?.let { goTicks = it.coerceIn(1, 100) }
            interval?.let { goInterval = it.coerceIn(1, 100) }
            shift?.let { offset = it.coerceIn(-20, 20) }
            beat?.let { beatInterval = it.coerceIn(1, 40) }
        }
        modMessage("Cues: sound §e${sound.location()}§r, display §e${goTicks}t§r, go every §e${goInterval}t§r, " +
            "offset §e${offset}t§r, beats every §e${beatInterval}t§r.")
        return true
    }
}
