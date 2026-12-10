// Feature idea from NotEnoughUpdates (LGPL-3.0). Written from scratch for AntoOdin, no NEU code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.events.FrameEvent
import com.anto.antoodin.mixin.accessors.CustomDataAccessor
import com.anto.antoodin.utils.GlintTint
import com.anto.antoodin.utils.ItemIcons
import com.anto.antoodin.utils.Skit
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.odtheking.odin.OdinMod
import com.odtheking.odin.events.core.on
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.UUID_STRING
import com.odtheking.odin.utils.modMessage
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.minecraft.ChatFormatting
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.DyedItemColor
import java.io.File

/**
 * Per-item looks keyed by the SkyBlock item UUID: name, enchant glint and its color, model (any item, or a head skin)
 * and leather dye (hex, a Hypixel dye preset, or several hex colors to animate through).
 * Edited with [ItemCustomizeScreen] (/ao customize while holding the item).
 *
 * Display only: the real stack is untouched, so other mods still read the real name and item.
 * The model, glint and dye come from a restyled copy handed to the item renderer.
 *
 * Worn armor reads its dye and glint apart from the item model, through EquipmentLayerRendererMixin.
 *
 * @see com.anto.antoodin.mixin.mixins.ItemModelResolverMixin
 * @see com.anto.antoodin.mixin.mixins.EquipmentLayerRendererMixin
 * @see GlintTint
 */
object ItemCustomizer : Module(
    name = "Item Customizer",
    description = "Change an item's name, glint, model and dye color, only for you. Hold the item and use /ao customize.",
    category = Skit.RENDER
) {
    enum class Glint { Default, On, Off }

    data class Custom(
        var name: String = "",
        var glint: Glint = Glint.Default,
        var model: String = "",
        var dye: String = "",
        var glintColor: String = ""
    ) {
        fun isEmpty() = name.isBlank() && glint == Glint.Default && model.isBlank() && dye.isBlank() && glintColor.isBlank()
    }

    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val customsType = object : TypeToken<MutableMap<String, Custom>>() {}.type
    private val customsFile = File(OdinMod.configFile, "addons/antoodin-item-customizer.json")

    /** Item UUID → custom looks. */
    val customs: MutableMap<String, Custom> = runCatching {
        gson.fromJson<MutableMap<String, Custom>>(customsFile.readText(), customsType).onEach { (_, c) -> sanitize(c) }
    }.getOrNull() ?: mutableMapOf()

    // Gson bypasses Kotlin's null checks, so an unknown or missing glint arrives as null
    @Suppress("SENSELESS_COMPARISON")
    private fun sanitize(custom: Custom) {
        if (custom.glint == null) custom.glint = Glint.Default
        if (custom.glintColor == null) custom.glintColor = ""
    }

    // Dyes imported from the wiki's color lists (/ao customize → Dyes → Import), shown with Hypixel's
    private val dyesType = object : TypeToken<MutableList<Dye>>() {}.type
    private val dyesFile = File(OdinMod.configFile, "addons/antoodin-custom-dyes.json")
    val customDyes: MutableList<Dye> = runCatching {
        gson.fromJson<MutableList<Dye>>(dyesFile.readText(), dyesType).filterTo(mutableListOf()) { it.name != null && it.frames != null && it.frames.isNotEmpty() }
    }.getOrNull() ?: mutableListOf()

    /** A custom dye by name first, then Hypixel's. */
    fun findDye(name: String): Dye? = customDyes.firstOrNull { it.name.equals(name.trim(), true) } ?: DyePresets.byName(name)

    private val wikiColor = Regex("#([0-9A-Fa-f]{6})")

    /** Adds (or replaces) a custom dye from text holding #RRGGBB colors in order; returns why it failed, null on success. */
    fun importDye(name: String, text: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "Name it first"
        if (DyePresets.byName(trimmed) != null) return "Hypixel already has $trimmed"
        val frames = wikiColor.findAll(text).map { it.groupValues[1].toInt(16) }.toList()
        if (frames.isEmpty()) return "No #RRGGBB colors found"
        customDyes.removeIf { it.name.equals(trimmed, true) }
        customDyes += Dye(trimmed, frames.toIntArray(), if (frames.size == 1) DyeAnimation.Static else DyeAnimation.Cycle)
        saveDyes()
        return null
    }

    fun deleteDye(dye: Dye) {
        customDyes.remove(dye)
        saveDyes()
    }

    private fun saveDyes() {
        changed()
        runCatching {
            dyesFile.parentFile.mkdirs()
            dyesFile.writeText(gson.toJson(customDyes, dyesType))
        }.onFailure { modMessage("§cCouldn't save custom dyes: ${it.message}") }
    }

    fun save() {
        customs.values.removeIf(Custom::isEmpty)
        changed()
        runCatching {
            customsFile.parentFile.mkdirs()
            customsFile.writeText(gson.toJson(customs, customsType))
        }.onFailure { modMessage("§cCouldn't save item customizations: ${it.message}") }
    }

    init {
        on<FrameEvent> { GlintTint.newFrame() }

        // Line 0 is the item's name
        ItemTooltipCallback.EVENT.register { stack, _, _, lines ->
            if (lines.isNotEmpty()) customName(stack)?.let { lines[0] = it }
        }
    }

    fun uuid(stack: ItemStack): String? {
        val data = stack.get(DataComponents.CUSTOM_DATA) ?: return null
        return (data as CustomDataAccessor).tag.getString(UUID_STRING).orElse(null)?.takeIf { it.isNotEmpty() }
    }

    private fun customFor(stack: ItemStack): Custom? {
        if (!enabled || customs.isEmpty() || stack.isEmpty) return null
        return customs[uuid(stack) ?: return null]
    }

    fun customName(stack: ItemStack): Component? =
        customFor(stack)?.name?.takeIf { it.isNotBlank() }?.let { formatName(it) }

    // &#RRGGBB or & before a valid legacy code
    private val colorCode = Regex("&(#[0-9a-fA-F]{6}|[0-9a-fk-orA-FK-OR])")
    private val masterStar = Regex("\\*([1-5])")

    /**
     * Name shortcuts: *1 to *5 become master stars, ** a dungeon star, & before a valid code a color/format code
     * (so "R&D" stays), and &#RRGGBB any color. Codes follow vanilla rules: a color (hex too) clears bold etc., &r resets.
     */
    fun formatName(text: String): Component {
        val starred = text
            .replace(masterStar) { "➊➋➌➍➎"[it.groupValues[1].toInt() - 1].toString() }
            .replace("**", "✪")
        val out = Component.empty()
        var style = Style.EMPTY
        var from = 0
        for (match in colorCode.findAll(starred)) {
            if (match.range.first > from) out.append(Component.literal(starred.substring(from, match.range.first)).withStyle(style))
            val code = match.groupValues[1]
            style = if (code[0] == '#') Style.EMPTY.withColor(code.substring(1).toInt(16))
            else style.applyLegacyFormat(ChatFormatting.getByCode(code[0].lowercaseChar()) ?: ChatFormatting.RESET)
            from = match.range.last + 1
        }
        if (from < starred.length) out.append(Component.literal(starred.substring(from)).withStyle(style))
        return out
    }

    // Last restyled copy per UUID, reused while the renderer keeps getting the same stack object and the dye hasn't moved on
    private class Display(val original: ItemStack, val dye: Int, val copy: ItemStack)
    private val displayCache = HashMap<String, Display>()

    /** Clears the restyled copies, so the next frame picks up an edit. */
    fun changed() {
        displayCache.clear()
        colorSpecs.clear()
    }

    override fun onDisable() {
        super.onDisable()
        GlintTint.newFrame()
    }

    /** The stack the renderer should draw: a restyled copy for customized items, otherwise [stack] itself. */
    fun displayStack(stack: ItemStack): ItemStack {
        val custom = customFor(stack) ?: return stack
        if (custom.glint == Glint.Default && custom.model.isBlank() && custom.dye.isBlank()) return stack
        val uuid = uuid(stack) ?: return stack
        val dye = colorNow(custom.dye)
        displayCache[uuid]?.let { if (it.original === stack && it.dye == dye) return it.copy }
        return restyle(stack, custom, dye).also { displayCache[uuid] = Display(stack, dye, it) }
    }

    /** Custom glint color for [stack] right now, -1 for none. Only with the glint forced On. */
    fun glintColor(stack: ItemStack): Int {
        val custom = customFor(stack) ?: return -1
        return if (custom.glint == Glint.On) colorNow(custom.glintColor, dyes = false) else -1
    }

    /** Hex that looks like vanilla's purple glint through GlintTint (measured from the item glint texture). */
    const val VANILLA_GLINT = "6217FF"

    // A color setting: one hex color, a dye name (dye field only), or several hex colors to blend through
    private class ColorSpec(val frames: IntArray, val animation: DyeAnimation, val frameMs: Long)
    private val colorSpecs = HashMap<String, ColorSpec?>()

    /** How long each color of a typed list lasts, blended into the next. */
    private const val CUSTOM_FRAME_MS = 1000L

    private fun parseColorSpec(text: String, dyes: Boolean): ColorSpec? = colorSpecs.getOrPut(if (dyes) "d$text" else "h$text") {
        if (text.isBlank()) return@getOrPut null
        if (dyes) findDye(text)?.let { return@getOrPut ColorSpec(it.frames, it.animation, DyePresets.FRAME_MS) }
        val colors = text.split(',', ' ').filter { it.isNotBlank() }.map { parseHex(it) ?: return@getOrPut null }
        when (colors.size) {
            0 -> null
            1 -> ColorSpec(intArrayOf(colors[0]), DyeAnimation.Static, CUSTOM_FRAME_MS)
            else -> ColorSpec(colors.toIntArray(), DyeAnimation.Cycle, CUSTOM_FRAME_MS)
        }
    }

    fun isValidColor(text: String, dyes: Boolean) = text.isBlank() || parseColorSpec(text, dyes) != null

    /** The color [text] shows at this moment, -1 when blank or invalid. Presets step frame by frame like Hypixel, typed lists blend. */
    fun colorNow(text: String, dyes: Boolean = true): Int {
        val spec = parseColorSpec(text, dyes) ?: return -1
        val frames = spec.frames
        if (frames.size == 1 || spec.animation == DyeAnimation.Static) return frames[0]
        val step = System.currentTimeMillis() / spec.frameMs
        return when (spec.animation) {
            DyeAnimation.Bounce -> {
                val period = 2 * (frames.size - 1)
                val i = (step % period).toInt()
                frames[if (i < frames.size) i else period - i]
            }
            else -> if (spec.frameMs == DyePresets.FRAME_MS) frames[(step % frames.size).toInt()] else {
                val i = (step % frames.size).toInt()
                val t = (System.currentTimeMillis() % spec.frameMs) / spec.frameMs.toFloat()
                blend(frames[i], frames[(i + 1) % frames.size], t)
            }
        }
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        fun channel(shift: Int) = ((a shr shift and 0xFF) + ((b shr shift and 0xFF) - (a shr shift and 0xFF)) * t).toInt() shl shift
        return channel(16) or channel(8) or channel(0)
    }

    private fun restyle(stack: ItemStack, custom: Custom, dye: Int): ItemStack {
        val copy = stack.copy()
        when (custom.glint) {
            Glint.On -> copy.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
            Glint.Off -> copy.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false)
            Glint.Default -> {}
        }
        val model = ItemIcons.parse(custom.model)
        if (!model.isEmpty) {
            copy.set(DataComponents.ITEM_MODEL, model.get(DataComponents.ITEM_MODEL))
            model.get(DataComponents.PROFILE)?.let { copy.set(DataComponents.PROFILE, it) }
        }
        if (dye >= 0) copy.set(DataComponents.DYED_COLOR, DyedItemColor(dye))
        return copy
    }

    /** "RRGGBB" (with or without #) → RGB int, null when blank or invalid. */
    fun parseHex(text: String): Int? = text.trim().removePrefix("#").takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }?.toInt(16)
}
