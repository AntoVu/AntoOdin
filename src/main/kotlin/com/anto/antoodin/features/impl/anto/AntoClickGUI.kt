package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.AntoOdin
import com.anto.antoodin.features.HudEditorFilter
import com.anto.antoodin.utils.AwtText
import com.anto.antoodin.utils.Skit
import com.anto.antoodin.utils.SystemFonts
import com.odtheking.odin.clickgui.settings.AlwaysActive
import com.odtheking.odin.clickgui.settings.impl.MapSetting
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.clickgui.settings.impl.StringSetting
import com.odtheking.odin.features.Module
import com.odtheking.odin.features.impl.render.ClickGUIModule.PanelData
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.util.FormattedCharSequence
import java.awt.Font
import kotlin.math.ceil

/**
 * Odin 0.4.2's ClickGUI only lists Odin's own modules, so AntoOdin has its own ([AntoOdin.clickGUI], `/ao`).
 * Holds its keybind and panel positions, saved to AntoOdin.json.
 *
 * Also swaps the text font of every Odin ClickGUI (Odin's and ours) for a system font drawn by [AwtText], which stays
 * sharp at fractional Click GUI Sizes. `ClickGUIMixin` marks the render, `GuiGraphicsExtractorMixin` and `FontMixin`
 * redirect text draws and widths during it, so layout, centering and text box cursors use the same widths.
 */
@AlwaysActive
object AntoClickGUI : Module(
    name = "AntoOdin GUI",
    category = Skit.GENERAL,
    description = "Opens the AntoOdin Click GUI when the keybind is pressed (also /ao), and sets the Click GUI font."
) {
    val panelSetting by MapSetting("Panel Data", mutableMapOf<String, PanelData>())
    /** Addons unchecked in the HUD editor, see [HudEditorFilter]. */
    val hiddenHudAddons by MapSetting("Hidden HUD Addons", mutableMapOf<String, Boolean>())
    private val fontName by StringSetting("GUI Font", "SegoeUI", 64, desc = "Installed font for Odin's and AntoOdin's Click GUI, without spaces (/ao mapfont suggests names). Minecraft for the vanilla font.", placeholder = "Minecraft")
    private val fontSize by NumberSetting("GUI Font Size", 10f, 6.0..14.0, 0.5f, desc = "Size of the Click GUI font.")

    init {
        HudEditorFilter.register()
    }

    override fun onKeybind() {
        mc.setScreenAndShow(AntoOdin.clickGUI)
    }

    private var loadedName: String? = null
    private var loadedFont: Font? = null
    /** The font while a ClickGUI renders, null otherwise (and for the vanilla font). */
    private var active: Font? = null
    private var size = 10f
    private var shift = 0f
    private val widths = HashMap<String, Float>()
    private var cacheKey: Pair<Font?, Float>? = null

    @JvmStatic
    fun beginGui() {
        if (loadedName != fontName) {
            loadedName = fontName
            loadedFont = SystemFonts.find(fontName)
        }
        size = fontSize
        if (cacheKey != loadedFont to size) {
            cacheKey = loadedFont to size
            widths.clear()
            shift = loadedFont?.let { AwtText.baselineShift(it, size) } ?: 0f
        }
        active = loadedFont
    }

    @JvmStatic
    fun endGui() {
        if (active == null) return
        active = null
        AwtText.sweep()
    }

    private fun widthOf(text: String, font: Font) = widths.getOrPut(text) { AwtText.width(text, font, size) }

    /** Width for Font.width while a ClickGUI renders, -1 to keep vanilla's. */
    @JvmStatic
    fun width(text: String): Int {
        val font = active ?: return -1
        return ceil(widthOf(ChatFormatting.stripFormatting(text) ?: text, font)).toInt()
    }

    @JvmStatic
    fun width(text: FormattedCharSequence): Int = if (active == null) -1 else width(plain(text))

    private fun plain(text: FormattedCharSequence) = StringBuilder().also { sb -> text.accept { _, _, cp -> sb.appendCodePoint(cp); true } }.toString()

    /** Draws [text] like GuiGraphicsExtractor.text does (top left at x, y), split into runs of one color. False keeps vanilla's draw. */
    @JvmStatic
    fun drawText(g: GuiGraphicsExtractor, text: FormattedCharSequence, x: Int, y: Int, color: Int, shadow: Boolean): Boolean {
        val font = active ?: return false
        if (color ushr 24 == 0) return true // vanilla skips fully transparent text too

        val runs = ArrayList<Pair<String, Int>>()
        val sb = StringBuilder()
        var runColor = color
        text.accept { _, style, cp ->
            val c = style.color?.let { (color and 0xFF000000.toInt()) or it.value } ?: color
            if (sb.isNotEmpty() && c != runColor) {
                runs += sb.toString() to runColor
                sb.setLength(0)
            }
            runColor = c
            sb.appendCodePoint(cp)
            true
        }
        if (sb.isNotEmpty()) runs += sb.toString() to runColor

        // Vanilla's baseline sits 7 px below y
        val centerY = y + 7f - shift
        var left = x.toFloat()
        val style = if (shadow) AwtText.Shadow.DROP else AwtText.Shadow.NONE
        for ((run, c) in runs) {
            val w = widthOf(run, font)
            AwtText.draw(g, run, font, size, left + w / 2, centerY, c, style)
            left += w
        }
        return true
    }
}
