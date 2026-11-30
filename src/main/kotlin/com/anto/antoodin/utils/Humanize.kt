// Delay shapes based on NoammAddons' TermAutoClicker by Noamm9 (CC0-1.0)
package com.anto.antoodin.utils

import com.anto.antoodin.events.FrameEvent
import com.odtheking.odin.events.core.on
import java.util.Random
import kotlin.math.roundToLong

/**
 * Human-looking random delays. People react around a typical time with a long tail toward slow and few very fast
 * outliers, so delays come from a skewed bell curve instead of an even spread.
 */
object Humanize {
    private val rng = Random()

    /** base..base+variety ms. Peaks 40% into the range with a longer slow side, never leaves the range. */
    fun ms(base: Number, variety: Number): Long {
        val b = base.toDouble().coerceAtLeast(0.0)
        val v = variety.toDouble().coerceAtLeast(0.0)
        if (v == 0.0) return b.roundToLong()
        val peak = v * 0.4
        while (true) {
            val g = rng.nextGaussian()
            // 3 sigma reaches each end; resampled instead of clamped so the edges don't pile up
            val x = peak + g * (if (g < 0) peak else v - peak) / 3
            if (x in 0.0..v) return (b + x).roundToLong()
        }
    }

    /** [ms] as whole ticks for `schedule`, at least 1. Only for in-world actions (hotbar swaps), which a player's own input also does on the tick. */
    fun ticks(base: Number, variety: Number): Int = ((ms(base, variety) / 1000.0) * 20).toInt().coerceAtLeast(1)

    private class Task(val at: Long, val run: () -> Unit)
    private val tasks = ArrayList<Task>()

    init {
        on<FrameEvent> { runDue() }
    }

    /**
     * Runs [task] [base]..[base]+[variety] ms from now (curve as [ms]), checked every frame instead of on a tick.
     * For menu clicks, menu closes and commands: a player's own sends those the moment they click or press Enter,
     * at any point between two ticks, so they shouldn't all sit right next to a tick's movement packet.
     */
    fun later(base: Number, variety: Number, task: () -> Unit) = after(ms(base, variety), task)

    fun after(ms: Long, task: () -> Unit) {
        synchronized(tasks) { tasks += Task(now() + ms, task) }
    }

    // Monotonic: unaffected by system clock changes
    private fun now() = System.nanoTime() / 1_000_000

    private fun runDue() {
        if (tasks.isEmpty()) return
        val now = now()
        val due = synchronized(tasks) { tasks.filter { it.at <= now }.also { tasks.removeAll(it.toSet()) } }
        // One failing task doesn't drop the others
        due.forEach { runCatching(it.run).onFailure(Throwable::printStackTrace) }
    }

    /**
     * Delays for a repeating clicker, one per clicker (each keeps its own drift). The rate drifts a little every
     * second, each click is off by up to ±variance (late more often than early), about 1 in 100 clicks hesitates
     * 100-250 ms and about 2 in 100 come right after the last. Averages to the set CPS; variance 0 is exact.
     */
    class Rhythm {
        private var drift = 1.0
        private var driftAt = 0L

        fun delay(cps: Float, variance: Int, now: Long): Double {
            val base = 1000.0 / cps
            if (variance <= 0) return base
            if (now - driftAt > 1000) {
                drift = 1 + (rng.nextGaussian() * 0.033).coerceIn(-0.1, 0.1)
                driftAt = now
            }
            val v = variance.toDouble()
            val g = rng.nextGaussian()
            // Early side sigma v/3, late side 5v/6 (Noamm's 10/25 ms at the default 30); minus the mean that adds
            val offset = (g * if (g < 0) v / 3 else v * 5 / 6).coerceIn(-v, 2.5 * v) - 0.2 * v
            val roll = rng.nextDouble()
            return when {
                roll < 0.01 -> base / drift + offset + 100 + rng.nextInt(151)
                roll < 0.03 -> 5.0 + rng.nextInt(11)
                else -> base / drift + offset
            }
        }
    }
}
