package com.anto.antoodin.utils

import com.odtheking.odin.utils.playSoundAtPlayer
import net.minecraft.sounds.SoundEvents

/**
 * Sound cues for server-tick countdowns (Demon Invul Timer, Shoot Timer): a rising beat every 0.5 s over the last
 * 1.5 s, then the "go" sound 4 times 0.25 s apart while HIT!/SHOOT! shows for [GO_TICKS].
 */
object CountdownCues {
    /** How long HIT!/SHOOT! stays up: 1 s, so the 4 go sounds fit in it. */
    const val GO_TICKS = 20

    /** Call once per server tick with the ticks left until 0 (0 and below while the go text shows). Netty-safe. */
    // ponytail: placeholder sounds and pitches, to be tuned in game
    fun play(left: Int) {
        val pling = SoundEvents.NOTE_BLOCK_PLING.value()
        when {
            left in -GO_TICKS + 1..0 && left % 5 == 0 -> playSoundAtPlayer(pling, 1f, 2f)
            left in 1..30 && left % 10 == 0 -> playSoundAtPlayer(pling, 1f, 0.5f + 0.5f * (1f - left / 40f))
        }
    }
}
