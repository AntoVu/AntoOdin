package com.anto.antoodin.features

import com.anto.antoodin.features.impl.anto.AntoClickGUI
import com.mojang.blaze3d.platform.InputConstants
import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.clickgui.HudManager
import com.odtheking.odin.clickgui.settings.impl.HUDSetting
import com.odtheking.odin.config.ModuleConfig
import com.odtheking.odin.features.ModuleManager
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.Colors
import com.odtheking.odin.utils.render.hollowFill
import com.odtheking.odin.utils.render.text
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.io.File

/**
 * Checkboxes at the bottom of Odin's HUD editor, one per addon with HUDs (any Odin addon, told apart by its config file).
 * Unchecking one hides its HUDs in the editor only. The choice is saved in [AntoClickGUI.hiddenHudAddons].
 */
object HudEditorFilter {
    private const val BOX = 9
    private const val TEXT_GAP = 4
    private const val ENTRY_GAP = 12
    private const val PADDING = 5
    private val BACKGROUND = Color(0, 0, 0, 0.7f)

    private class Entry(val addon: String, val x: Int, val width: Int)

    private val names = HashMap<ModuleConfig, String>()

    /** "Odin", or an addon's config file name. ModuleConfig keeps its file private, but prints it. */
    private fun addonOf(hud: HUDSetting): String {
        val config = hud.module.config ?: return "Other"
        return names.getOrPut(config) {
            if (config === ModuleManager.odinConfig) "Odin"
            else config.toString().substringAfterLast(File.separatorChar).substringBeforeLast(".json")
        }
    }

    @JvmStatic
    fun shows(hud: HUDSetting): Boolean {
        if (SubFeature.isHudOff(hud)) return false
        return mc.gui.screen() !== HudManager || AntoClickGUI.hiddenHudAddons[addonOf(hud)] != true
    }

    fun register() = ScreenEvents.AFTER_INIT.register { _, screen, width, height ->
        if (screen !== HudManager) return@register
        val addons = ModuleManager.hudSettingsCache.map(::addonOf).distinct()
        if (addons.size < 2) return@register

        val widths = addons.map { BOX + TEXT_GAP + mc.font.width(it) }
        val total = widths.sum() + ENTRY_GAP * (addons.size - 1)
        var x = (width - total) / 2
        val entries = addons.zip(widths) { addon, w -> Entry(addon, x, w).also { x += w + ENTRY_GAP } }
        // Over the hotbar, where HUDs rarely are
        val y = height - BOX - PADDING - 2

        ScreenEvents.afterExtract(screen).register { _, graphics, mouseX, mouseY, _ ->
            graphics.fill(entries.first().x - PADDING, y - PADDING, entries.first().x + total + PADDING, y + BOX + PADDING, BACKGROUND.rgba)
            for (entry in entries) draw(graphics, entry, y, hit(entry, y, mouseX.toDouble(), mouseY.toDouble()))
        }
        // Returning false keeps the click from grabbing a HUD underneath
        ScreenMouseEvents.allowMouseClick(screen).register { _, event ->
            val entry = entries.find { hit(it, y, event.x(), event.y()) } ?: return@register true
            if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                val hidden = AntoClickGUI.hiddenHudAddons
                if (hidden.remove(entry.addon) == null) hidden[entry.addon] = true
            }
            false
        }
    }

    private fun hit(entry: Entry, y: Int, mouseX: Double, mouseY: Double) =
        mouseX >= entry.x - 2 && mouseX < entry.x + entry.width + 2 && mouseY >= y - 2 && mouseY < y + BOX + 2

    private fun draw(graphics: GuiGraphicsExtractor, entry: Entry, y: Int, hovered: Boolean) {
        val shown = AntoClickGUI.hiddenHudAddons[entry.addon] != true
        val color = if (shown) Colors.WHITE else Colors.MINECRAFT_GRAY
        graphics.hollowFill(entry.x, y, BOX, BOX, 1, if (hovered) Colors.MINECRAFT_AQUA else color)
        if (shown) graphics.fill(entry.x + 2, y + 2, entry.x + BOX - 2, y + BOX - 2, Colors.MINECRAFT_GREEN.rgba)
        graphics.text(entry.addon, entry.x + BOX + TEXT_GAP, y + 1, color)
    }
}
