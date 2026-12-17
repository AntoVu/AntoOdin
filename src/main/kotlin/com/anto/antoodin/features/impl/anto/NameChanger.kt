// Based on OdinLegacy's NameChanger (Copyright (c) 2023-2025, odtheking, BSD 3-Clause)
// Caching based on skies-starred's library (Copyright (c) 2026, Starred, BSD 3-Clause)
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.utils.Skit
import com.odtheking.odin.clickgui.settings.impl.StringSetting
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.features.Module
import net.minecraft.client.gui.Font
import net.minecraft.locale.Language
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence
import java.util.Optional

/**
 * Replaces your own name with a nick wherever text is drawn: chat, tab, nametags, scoreboard, lore.
 * Runs before [LevelColors] in the same hook, so level recoloring still applies to renamed lines.
 *
 * @see com.anto.antoodin.mixin.mixins.ClientLanguageMixin
 */
object NameChanger : Module(
    name = "Name Changer",
    description = "Replaces your name everywhere with a nick. Color codes work (&a, &l, &#RRGGBB).",
    category = Skit.RENDER
) {
    private val nick by StringSetting("Nick", "Anto", 64, desc = "Your new name. & color codes, &#RRGGBB hex, &r keeps the original color.", placeholder = "Nick")

    // Nick as codepoints with their styles; uncolored parts keep the original name's style
    private var nickChars = IntArray(0)
    private var nickStyles = emptyArray<Style>()
    private var appliedNick: String? = null

    // Renamed lines by text and style. A null result means the line doesn't contain the name.
    private class Entry(@JvmField val text: String, @JvmField val styleHash: Int, @JvmField val result: FormattedCharSequence?)
    private val cache = arrayOfNulls<Entry>(4096)

    init {
        // Settings have no change listener, so pick up an edited nick on the next tick
        on<TickEvent.End> { if (nick != appliedNick) changed() }
    }

    override fun onEnable() {
        super.onEnable()
        changed()
    }

    override fun onDisable() {
        super.onDisable()
        changed()
    }

    private fun changed() {
        appliedNick = nick
        val chars = ArrayList<Int>()
        val styles = ArrayList<Style>()
        ItemCustomizer.formatName(nick).visit<Unit>({ style, str ->
            str.codePoints().forEach { chars += it; styles += style }
            Optional.empty()
        }, Style.EMPTY)
        nickChars = chars.toIntArray()
        nickStyles = styles.toTypedArray()
        cache.fill(null)
        LevelColors.clearCache() // its cache holds lines renamed with the old nick
        mc.execute { mc.gui.hud.chat.rescaleChat() } // chat lines are converted once, when added
    }

    @JvmStatic
    fun replace(original: FormattedCharSequence?, text: FormattedText?): FormattedCharSequence? {
        if (original == null || text == null || !enabled || nickChars.isEmpty()) return original
        val name = mc.user.name

        val builder = StringBuilder()
        var styleHash = 0
        text.visit<Unit>({ style, str ->
            builder.append(str)
            styleHash = 31 * styleHash + style.hashCode()
            Optional.empty()
        }, Style.EMPTY)
        val string = builder.toString()
        if (!string.contains(name)) return original

        val slot = (string.hashCode() * 31 + styleHash) and (cache.size - 1)
        val hit = cache[slot]
        if (hit != null && hit.styleHash == styleHash && hit.text == string) return hit.result ?: original

        val result = rename(original, name)
        cache[slot] = Entry(string, styleHash, result)
        return result ?: original
    }

    /** Width of [text] as drawn after renaming, or -1 if it has no name. Name tags center on this width. */
    @JvmStatic
    fun width(font: Font, text: FormattedText): Int {
        if (!enabled || nickChars.isEmpty() || !text.string.contains(mc.user.name)) return -1
        return font.width(Language.getInstance().getVisualOrder(text))
    }

    private fun isNameChar(cp: Int) = cp == '_'.code || Character.isLetterOrDigit(cp)

    // Swaps every whole-word match of the name for the nick, keeping the name's own style where the nick has no code
    private fun rename(original: FormattedCharSequence, name: String): FormattedCharSequence? {
        val codepoints = ArrayList<Int>()
        val styles = ArrayList<Style>()
        original.accept { _, style, cp ->
            codepoints += cp
            styles += style
            true
        }

        val target = name.codePoints().toArray()
        val outChars = ArrayList<Int>(codepoints.size)
        val outStyles = ArrayList<Style>(codepoints.size)
        var changed = false
        var i = 0
        while (i < codepoints.size) {
            val match = i + target.size <= codepoints.size &&
                target.indices.all { codepoints[i + it] == target[it] } &&
                (i == 0 || !isNameChar(codepoints[i - 1])) &&
                (i + target.size == codepoints.size || !isNameChar(codepoints[i + target.size]))
            if (!match) {
                outChars += codepoints[i]
                outStyles += styles[i]
                i++
                continue
            }
            val base = styles[i]
            for (k in nickChars.indices) {
                outChars += nickChars[k]
                outStyles += nickStyles[k].applyTo(base)
            }
            changed = true
            i += target.size
        }
        if (!changed) return null

        val cps = outChars.toIntArray()
        val finalStyles = outStyles.toTypedArray()
        return FormattedCharSequence { sink ->
            for (k in cps.indices) if (!sink.accept(k, finalStyles[k], cps[k])) return@FormattedCharSequence false
            true
        }
    }
}
