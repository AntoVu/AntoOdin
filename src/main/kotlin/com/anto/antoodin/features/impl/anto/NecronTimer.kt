package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.utils.CountdownCues
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.MessageEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.render.textDim
import com.odtheking.odin.utils.skyblock.dungeon.DungeonUtils
import com.odtheking.odin.utils.toFixed

object NecronTimer : SubFeature(
    name = "Necron",
    description = "Counts down 4.45 seconds (server ticks) from Necron's first line, then shows SHOOT!."
) {
    private const val COUNTDOWN_TICKS = 89 // 4.45s
    private val beat by BooleanSetting("Necron Beat", false, desc = "Plays a rising beat at 2, 1.5, 1 and 0.5 s left, then 3 sounds 0.25 s apart from 0.")
    private val cues = CountdownCues.Timer()

    // Counts down to 0 (then a little past, for late-shifted cues); server ticks arrive on the netty thread, the HUD reads on render
    @Volatile private var ticksLeft = Int.MIN_VALUE

    private val hud by HUD("$name HUD", "Necron countdown, then SHOOT!.", false) { example ->
        val ticks = if (example) 50 else ticksLeft
        val text = if (ticks > 0) (ticks / 20.0).toFixed(2) else if (cues.going()) "SHOOT!" else return@HUD 0 to 0
        textDim(text, 0, 0, Colors.MINECRAFT_RED)
    }

    /** /ao dev cuetest necron: starts the countdown as if Necron's line just arrived. */
    fun test() {
        if (!enabled || !beat) modMessage("§eTurn on Shoot Timer > Necron, Necron Beat and its HUD to see and hear the full test.")
        ticksLeft = COUNTDOWN_TICKS
    }

    init {
        on<MessageEvent.Chat> {
            // Same line Odin's splits start the Necron split on
            if (message == "[BOSS] Necron: You went further than any human before, congratulations." &&
                DungeonUtils.inBoss && DungeonUtils.floor?.floorNumber == 7) ticksLeft = COUNTDOWN_TICKS
        }

        on<TickEvent.Server> {
            if (ticksLeft <= -20) return@on
            ticksLeft--
            cues.tick(ticksLeft, beat)
        }

        on<LevelEvent.Load> { ticksLeft = Int.MIN_VALUE; cues.reset() }
    }
}
