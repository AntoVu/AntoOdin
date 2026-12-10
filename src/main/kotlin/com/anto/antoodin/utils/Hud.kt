package com.anto.antoodin.utils

import com.odtheking.odin.clickgui.settings.impl.HUDSetting
import com.odtheking.odin.clickgui.settings.impl.HudElement
import com.odtheking.odin.features.Module
import net.minecraft.client.gui.GuiGraphicsExtractor

/**
 * Odin 0.4.2 split a HUD into separate `example` (editor, returns size) and `render` lambdas.
 * This keeps the single `(example) -> width to height` block: called with true in the HUD editor, false in-game.
 */
@Suppress("FunctionName")
fun Module.HUD(
    name: String,
    desc: String,
    toggleable: Boolean = true,
    x: Float = HudElement.DEFAULT_POS,
    y: Float = HudElement.DEFAULT_POS,
    scale: Float = 1f,
    block: GuiGraphicsExtractor.(example: Boolean) -> Pair<Int, Int>,
): HUDSetting = HUD(name, desc, toggleable, x, y, scale, example = { block(true) }) { block(false) }
