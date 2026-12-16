package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.SubFeature
import com.anto.antoodin.utils.CountdownCues
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.MessageEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.render.textDim
import com.odtheking.odin.utils.skyblock.dungeon.DungeonUtils
import com.odtheking.odin.utils.toFixed

object NecronTimer : SubFeature(
    name = "Necron",
    description = "Counts down 4.45 seconds (server ticks) from Necron's first line, then shows SHOOT!."
) {
    private const val COUNTDOWN_TICKS = 89 // 4.45s
    private const val SHOOT_TICKS = CountdownCues.GO_TICKS // how long SHOOT! stays up
    private val beat by BooleanSetting("Necron Beat", false, desc = "Plays a rising beat over the last 1.5 s, then a sound 4 times while SHOOT! shows.")

    // Counts down from COUNTDOWN_TICKS + SHOOT_TICKS; server ticks arrive on the netty thread, the HUD reads on render
    @Volatile private var ticksLeft = 0

    private val hud by HUD("$name HUD", "Necron countdown, then SHOOT!.", false) { example ->
        val ticks = if (example) 50 else ticksLeft.takeIf { it > 0 } ?: return@HUD 0 to 0
        val text = if (ticks > SHOOT_TICKS) ((ticks - SHOOT_TICKS) / 20.0).toFixed(2) else "SHOOT!"
        textDim(text, 0, 0, Colors.MINECRAFT_RED)
    }

    init {
        on<MessageEvent.Chat> {
            // Same line Odin's splits start the Necron split on
            if (message == "[BOSS] Necron: You went further than any human before, congratulations." &&
                DungeonUtils.inBoss && DungeonUtils.floor?.floorNumber == 7) ticksLeft = COUNTDOWN_TICKS + SHOOT_TICKS
        }

        on<TickEvent.Server> {
            if (ticksLeft <= 0) return@on
            ticksLeft--
            if (beat) CountdownCues.play(ticksLeft - SHOOT_TICKS)
        }

        on<LevelEvent.Load> { ticksLeft = 0 }
    }
}
