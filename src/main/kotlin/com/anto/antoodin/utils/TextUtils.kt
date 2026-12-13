package com.anto.antoodin.utils

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import java.util.Optional

// §0 to §f in order
private val legacyColors = listOf(
    TextColor.BLACK, TextColor.DARK_BLUE, TextColor.DARK_GREEN, TextColor.DARK_AQUA, TextColor.DARK_RED, TextColor.DARK_PURPLE,
    TextColor.GOLD, TextColor.GRAY, TextColor.DARK_GRAY, TextColor.BLUE, TextColor.GREEN, TextColor.AQUA, TextColor.RED,
    TextColor.LIGHT_PURPLE, TextColor.YELLOW, TextColor.WHITE
)
private const val CODES = "0123456789abcdef"
private val colorNames = listOf(
    "Black", "Dark Blue", "Dark Green", "Dark Aqua", "Dark Red", "Dark Purple", "Gold", "Gray",
    "Dark Gray", "Blue", "Green", "Aqua", "Red", "Light Purple", "Yellow", "White"
)

/** A typed color: FF8800, #FF8800, short #F80, or a Minecraft color code like &c. Null when invalid. */
fun parseColor(text: String): Int? {
    val t = text.trim()
    if (t.length == 2 && t[0] == '&') return CODES.indexOf(t[1].lowercaseChar()).takeIf { it >= 0 }?.let { legacyColors[it].value }
    val hex = t.removePrefix("#")
    if (hex.any { Character.digit(it, 16) < 0 }) return null
    return when (hex.length) {
        3 -> hex.map { "$it$it" }.joinToString("").toInt(16)
        6 -> hex.toInt(16)
        else -> null
    }
}

/** "&c Red #FF5555" lines for the 16 Minecraft colors, drawn in their own color. */
val MINECRAFT_COLOR_LINES: String = CODES.indices.joinToString("\n") { i ->
    "§7&${CODES[i]} §${CODES[i]}${colorNames[i]} §8#%06X".format(legacyColors[i].value)
}

/** The ? text of every color field ([parseColor]). */
val COLOR_HELP = "§lColors\n§7FF8800§f, §7#FF8800 §for §7#F80 §fany hex color\n§7&c §fa Minecraft color:\n$MINECRAFT_COLOR_LINES"

/** Rebuilds the § color codes from component styles, since Hypixel's names arrive as styled components. */
fun Component.legacyText(): String = buildString {
    visit({ style, text ->
        style.color?.let { color ->
            val code = legacyColors.indexOfFirst { it.value == color.value }
            if (code >= 0) append('§').append("0123456789abcdef"[code])
        }
        append(text)
        Optional.empty<Unit>()
    }, Style.EMPTY)
}
