package com.anto.antoodin.features.impl.anto

import com.mojang.blaze3d.platform.InputConstants
import com.odtheking.odin.clickgui.settings.impl.KeybindSetting
import com.odtheking.odin.clickgui.settings.impl.KeybindSetting.Companion.isDown
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.MessageEvent
import com.odtheking.odin.events.core.on
import com.anto.antoodin.features.SubFeature
import com.odtheking.odin.utils.skyblock.dungeon.DungeonUtils
import com.odtheking.odin.utils.skyblock.dungeon.M7Phases

object DropGuard : SubFeature(
    name = "Drop Guard",
    description = "Prevents dropping items outside of GUIs during the F7/M7 terminals phase and 3 seconds after the core opens. Hold the override key to drop."
) {
    private val overrideKey by KeybindSetting("Override Key", InputConstants.KEY_LALT, desc = "Hold this key to allow dropping items.")

    // Terminals phase boundaries, same messages Odin's TickTimers/TerminalTimes use
    private val terminalsStartRegex = Regex("^\\[BOSS] Goldor: Who dares trespass into my domain\\?$")
    private val terminalsEndRegex = Regex("^The Core entrance is opening!$")

    private var inTerminals = false
    // Stays on a little past the core opening, while players still leap and swap items
    private var graceUntil = 0L

    init {
        on<MessageEvent.Chat> {
            when {
                terminalsStartRegex.matches(message) -> inTerminals = true
                terminalsEndRegex.matches(message) -> {
                    inTerminals = false
                    graceUntil = System.currentTimeMillis() + 3000
                }
            }
        }

        on<LevelEvent.Load> {
            inTerminals = false
            graceUntil = 0L
        }
    }

    override fun onDisable() {
        inTerminals = false
        graceUntil = 0L
        super.onDisable()
    }

    fun shouldBlockDrop(): Boolean {
        if (!enabled || (!inTerminals && System.currentTimeMillis() > graceUntil)) return false
        if (mc.gui.screen() != null) return false
        // Unknown means not in the F7/M7 boss, so a stale flag can never block elsewhere
        if (DungeonUtils.getF7Phase() == M7Phases.Unknown) return false
        return !overrideKey.isDown()
    }

}
