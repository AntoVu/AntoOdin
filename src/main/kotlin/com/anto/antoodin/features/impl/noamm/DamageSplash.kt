// Ported from NoammAddons by Noamm9 (CC0-1.0). Style modeled on NEU's damage indicator (own code, NEU is LGPL)
// Chat Log: feature idea from NwjnAddons' Damage Tracker by nwjn (MIT). Written for AntoOdin.
package com.anto.antoodin.features.impl.noamm

import com.anto.antoodin.utils.Skit
import com.anto.antoodin.utils.legacyText
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.events.LevelEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.skyblock.LocationUtils
import net.minecraft.network.chat.Component
import net.minecraft.network.syncher.EntityDataSerializer
import net.minecraft.network.syncher.SyncedDataHolder
import net.minecraft.network.syncher.SynchedEntityData.DataValue
import net.minecraft.world.entity.decoration.ArmorStand
import java.util.Optional
import kotlin.math.floor

/** Hiding damage splashes is left to SkyHanni. */
object DamageSplash : Module(
    name = "Damage Splash",
    description = "Shortens damage numbers (1,234,567 becomes 1.2m) and keeps Hypixel's crit colors.",
    category = Skit.RENDER
) {
    private val uppercase by BooleanSetting("Uppercase", false, desc = "Writes the suffix in uppercase, e.g. 1.2M.")
    private val chatLog by BooleanSetting("Chat Log", false, desc = "Prints every damage number to chat in full, with Hypixel's colors.")

    // Hypixel's own crit gradient, repeated over the characters
    private val critColors = listOf("§f", "§e", "§6", "§c", "§c", "§f")
    private const val SUFFIXES = "kmbt"

    // Legacy-formatted names: ✧ crits, ✯ overload crits, and plain colored numbers
    private val critRegex = Regex("^§f✧((?:§.|[\\d,])+)§.✧(.*)$")
    private val overloadRegex = Regex("^(§.)✯((?:§.|[\\d,])+)(§.)✯(.*)$")
    private val normalRegex = Regex("^(§.)([\\d,]+)(.*)$")
    private val formattingCode = Regex("§.")

    // Splashes already printed, so a name resent for the same stand isn't printed twice
    private val logged = HashSet<Int>()

    init {
        on<LevelEvent.Load> { logged.clear() }
    }

    /** @see com.anto.antoodin.mixin.mixins.SynchedEntityDataMixin */
    @JvmStatic
    fun rewrite(holder: SyncedDataHolder, items: List<DataValue<*>>): List<DataValue<*>> {
        if (!enabled || holder !is ArmorStand || !LocationUtils.isInSkyblock) return items
        return items.map { value ->
            // The custom name is an armor stand's only Optional<Component> field
            val name = (value.value() as? Optional<*>)?.orElse(null) as? Component ?: return@map value
            val original = name.legacyText()
            if (chatLog && isSplash(original) && logged.add(holder.id)) modMessage(original, prefix = "")
            val text = reformat(original) ?: return@map value
            @Suppress("UNCHECKED_CAST")
            DataValue(value.id(), value.serializer() as EntityDataSerializer<Optional<Component>>, Optional.of(Component.literal(text)))
        }
    }

    // Small hits too, which reformat leaves alone. No letters, like Nwjn's check, so other number tags don't count
    private fun isSplash(text: String) =
        (critRegex.matches(text) || overloadRegex.matches(text) || normalRegex.matches(text)) &&
            text.replace(formattingCode, "").none { it.isLetter() }

    private fun reformat(text: String): String? {
        critRegex.matchEntire(text)?.let { match ->
            val short = shorten(match.groupValues[1]) ?: return null
            return "§f✧${critColored(short)}§f✧${match.groupValues[2]}"
        }
        overloadRegex.matchEntire(text)?.let { match ->
            val short = shorten(match.groupValues[2]) ?: return null
            return "${match.groupValues[1]}✯${critColored(short)}${match.groupValues[3]}✯${match.groupValues[4]}"
        }
        normalRegex.matchEntire(text)?.let { match ->
            val short = shorten(match.groupValues[2]) ?: return null
            return "${match.groupValues[1]}$short§r${match.groupValues[3]}"
        }
        return null
    }

    // Small hits are left as they are
    private fun shorten(digits: String): String? {
        val value = digits.replace(formattingCode, "").replace(",", "").toLongOrNull() ?: return null
        if (value <= 999) return null
        return shortFormat(value).let { if (uppercase) it.uppercase() else it }
    }

    // One decimal below 10, none above: 1234 -> 1.2k, 12345 -> 12k, 1234567 -> 1.2m
    private fun shortFormat(value: Long): String {
        var number = value.toDouble()
        var index = 0
        while (true) {
            val truncated = floor(number / 100) / 10
            if (truncated < 1000 || index == SUFFIXES.lastIndex) {
                val text = if (truncated % 1 == 0.0 || truncated > 9.99) truncated.toLong().toString() else truncated.toString()
                return text + SUFFIXES[index]
            }
            number = truncated
            index++
        }
    }

    private fun critColored(text: String) = text.withIndex().joinToString("") { (i, char) -> critColors[i % critColors.size] + char }
}
