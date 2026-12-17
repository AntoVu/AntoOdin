// Idea from blade-addons' Storm LB Timer by BladeMasterGabe (CC0-1.0)
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.utils.CountdownCues
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.ColorSetting
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.MessageEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.render.textDim
import com.odtheking.odin.utils.skyblock.dungeon.DungeonClass
import com.odtheking.odin.utils.skyblock.dungeon.DungeonUtils
import com.odtheking.odin.utils.toFixed
import kotlin.math.roundToInt

object StormShootTimer : SubFeature(
    name = "Storm",
    description = "Counts down the last 3 seconds before the purple/yellow last breath release, then shows SHOOT!."
) {
    private const val BASE_SECONDS = 11.0 // after Storm's lightning line
    private const val SHOWN_TICKS = 60 // countdown shown for the last 3s

    private val offset by NumberSetting("Storm Offset", 0.0, -1.0..1.0, 0.05, desc = "Added to the 11s after Storm's lightning line. Recommended: +0.5.", unit = "s")
    private val archerOnly by BooleanSetting("Storm Archer Only", true, desc = "Only shows when you're Archer.")
    private val beat by BooleanSetting("Storm Beat", false, desc = "Plays a rising beat at 2, 1.5, 1 and 0.5 s left, then 3 sounds 0.25 s apart from 0.")
    private val cues = CountdownCues.Timer()
    private val color by ColorSetting("Storm Color", Color(255, 182, 213), desc = "Countdown and SHOOT! color.")

    // Counts down to 0 (then a little past, for late-shifted cues); server ticks arrive on the netty thread, the HUD reads on render
    @Volatile private var ticksLeft = Int.MIN_VALUE

    private val hud by HUD("$name HUD", "Storm last breath countdown, then SHOOT!.", false) { example ->
        val ticks = if (example) 50 else ticksLeft
        if (!example && archerOnly && DungeonUtils.currentDungeonPlayer.clazz != DungeonClass.ARCHER) return@HUD 0 to 0
        val text = if (ticks in 1..SHOWN_TICKS) (ticks / 20.0).toFixed(2) else if (ticks <= 0 && cues.going()) "SHOOT!" else return@HUD 0 to 0
        textDim(text, 0, 0, color)
    }

    /** /ao dev cuetest storm: starts the last 3 s of the countdown (the part that shows). */
    fun test() {
        if (!enabled || !beat) modMessage("§eTurn on Shoot Timer > Storm, Storm Beat and its HUD to see and hear the full test.")
        if (archerOnly) modMessage("§eStorm Archer Only is on: the test only shows and plays as Archer.")
        ticksLeft = SHOWN_TICKS
    }

    init {
        on<MessageEvent.Chat> {
            if (message == "[BOSS] Storm: The power of lightning is quite phenomenal. A single strike can vaporize a person whole." &&
                DungeonUtils.inBoss && DungeonUtils.floor?.floorNumber == 7) ticksLeft = ((BASE_SECONDS + offset) * 20).roundToInt()
        }

        on<TickEvent.Server> {
            if (ticksLeft <= -20) return@on
            ticksLeft--
            cues.tick(ticksLeft, beat && (!archerOnly || DungeonUtils.currentDungeonPlayer.clazz == DungeonClass.ARCHER))
        }

        on<LevelEvent.Load> { ticksLeft = Int.MIN_VALUE; cues.reset() }
    }
}
