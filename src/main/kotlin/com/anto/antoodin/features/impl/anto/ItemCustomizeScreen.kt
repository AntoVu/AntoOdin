// Feature idea from NotEnoughUpdates (LGPL-3.0). Written from scratch for AntoOdin, no NEU code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.utils.MINECRAFT_COLOR_LINES
import com.anto.antoodin.utils.COLOR_HELP
import com.anto.antoodin.utils.parseColor
import com.anto.antoodin.features.impl.anto.ItemCustomizer.Glint
import com.anto.antoodin.utils.ItemIcons
import com.anto.antoodin.utils.legacyText
import com.odtheking.odin.OdinMod.mc
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.CycleButton
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

private val NAME_HELP = "§lShortcuts\n§7** §f→ ✪ §7(dungeon star)\n§7*1 §fto §7*5 §f→ ➊ to ➎ §7(master stars)\n" +
    "§7&l §lbold§r§7, &o §oitalic§r§7, &n §nunderline§r§7, &m §mstrike§r§7, &k obfuscated, &r reset\n" +
    "§7& only counts before a valid code, so other & stay as typed.\n\n§lColors\n§7&#FF8800 §fany hex color\n$MINECRAFT_COLOR_LINES"

private val DYE_HELP = "§lDye Color\n§7one color §f(below)\n§7FF0000, &9 §fblends through the colors (1 s each)\n" +
    "§7Necron, Aurora, ... §fa dye by name; animated ones change color like on Hypixel\n§7Dyes §fopens the dye list, and imports new ones.\n\n$COLOR_HELP"

private val GLINT_HELP = "§lEnchant Glint\n§7Default §fkeeps the item's own glint\n§7On §fforces it, in the color you type:\n" +
    "§7  one color §f(below), §7FF0000, &9 §fblends through them (1 s each)\n" +
    "§7  blank §fkeeps vanilla's purple (about ${ItemCustomizer.VANILLA_GLINT})\n§7Off §fhides it\n\n$COLOR_HELP"

private const val PANEL_WIDTH = 190

private enum class DyeFilter(val label: String) { All("All"), Static("Static"), Animated("Animated") }

/** Edits one item's looks. [stack] is the held stack itself, so the preview goes through the same restyle as the real item. */
class ItemCustomizeScreen(private val stack: ItemStack, private val uuid: String) : Screen(Component.literal("Item Customizer")) {
    private val custom = ItemCustomizer.customs.getOrPut(uuid) { ItemCustomizer.Custom() }
    private val realName = stack.hoverName
    private var dyesOpen = false
    private var importError: String? = null
    private var dyeFilter = DyeFilter.All
    private var closestTo = ""

    private val mainWidth get() = if (dyesOpen) width - PANEL_WIDTH - 8 else width

    override fun init() {
        super.init()
        val list = RowList(mainWidth, height - 96, 92, 360)
        addRenderableWidget(list)

        val model = textBox(custom.model, "Any item id (diamond_sword, minecraft:chest) or skull:<texture hash>. Leave blank to keep the real model.") {}
        model.setResponder { custom.model = it; edited(); model.setTextColor(validColor(it.isBlank(), !ItemIcons.parse(it).isEmpty)) }
        model.setTextColor(validColor(custom.model.isBlank(), !ItemIcons.parse(custom.model).isEmpty))

        val dye = colorBox(custom.dye, true, "A color, a dye name, or several colors. Only dyeable items (leather armor) change color.") { custom.dye = it }
        val glintColor = colorBox(custom.glintColor, false, "Glint color while On: a color, or several to blend through. Blank keeps vanilla's purple.") { custom.glintColor = it }
        glintColor.setHint(Component.literal("§8${ItemCustomizer.VANILLA_GLINT}"))
        glintColor.setEditable(custom.glint == Glint.On)

        val name = textBox(custom.name, "Shown instead of the real name. See the ? for color codes and star shortcuts. Leave blank to keep the real name.") { custom.name = it; edited() }
        val realNameButton = Button.builder(Component.literal("Real Name")) {
            name.value = realName.legacyText().replace('§', '&')
        }.width(60).tooltip(Tooltip.create(Component.literal("Fills in the item's real name (with its colors) to edit from."))).build()

        val glint = CycleButton.builder<Glint>({ Component.literal(it.name) }, custom.glint)
            .withValues(Glint.entries)
            .displayOnlyValue()
            .create(0, 0, 60, 20, Component.literal("Enchant Glint")) { _, value ->
                custom.glint = value
                glintColor.setEditable(value == Glint.On)
                edited()
            }

        val dyesButton = Button.builder(Component.literal(if (dyesOpen) "Dyes ◀" else "Dyes ▶")) {
            dyesOpen = !dyesOpen
            rebuildWidgets()
        }.width(50).tooltip(Tooltip.create(Component.literal("Hypixel's dyes and your imported ones."))).build()

        list.show(listOf(
            Row("Name", null, name, listOf(realNameButton, infoButton(NAME_HELP))),
            Row("Enchant Glint", "Default keeps the item's own glint. On forces it in the color typed here, Off hides it.", glintColor, listOf(glint, infoButton(GLINT_HELP))),
            Row("Model", null, model, listOf(Button.builder(Component.literal("Hotbar 1")) {
                model.value = ItemIcons.textOf(mc.player?.inventory?.getItem(0) ?: return@builder)
            }.width(56).tooltip(Tooltip.create(Component.literal("Copies the model (or head skin) of the item in your first hotbar slot."))).build())),
            Row("Dye Color", null, dye, listOf(dyesButton, infoButton(DYE_HELP))),
            Row(null, null, Button.builder(Component.literal("§cReset All")) {
                ItemCustomizer.customs[uuid] = ItemCustomizer.Custom()
                ItemCustomizer.changed()
                mc.gui.setScreen(ItemCustomizeScreen(stack, uuid))
            }.build())
        ))

        if (dyesOpen) addDyePanel(dye)
    }

    // Right side: import boxes on top, then every dye (yours first) in a scrolling list
    private fun addDyePanel(dye: EditBox) {
        val x = width - PANEL_WIDTH - 4
        val importName = EditBox(font, x, 22, PANEL_WIDTH, 18, Component.literal("Name")).apply {
            setHint(Component.literal("§8Name"))
            setTooltip(Tooltip.create(Component.literal("Name for the imported dye. Use it in Dye Color like any other dye.")))
        }
        val importColors = EditBox(font, x, 44, PANEL_WIDTH - 54, 18, Component.literal("Colors")).apply {
            setMaxLength(8192)
            setHint(Component.literal("§8#40D6DE → #40D0E4 → ..."))
            setTooltip(Tooltip.create(Component.literal("Paste a dye's color list from the Hypixel SkyBlock Wiki. Every #RRGGBB is a frame, in order.")))
        }
        val importButton = Button.builder(Component.literal("Import")) {
            importError = ItemCustomizer.importDye(importName.value, importColors.value)
            if (importError == null) {
                dye.value = importName.value.trim()
                rebuildWidgets()
            }
        }.bounds(x + PANEL_WIDTH - 50, 43, 50, 20).build()
        addRenderableWidget(importName)
        addRenderableWidget(importColors)
        addRenderableWidget(importButton)

        // Same top as the editor's list, so the two separator lines line up
        val list = RowList(PANEL_WIDTH + 8, height - 96, 92, PANEL_WIDTH - 8)
        list.updateSizeAndPosition(PANEL_WIDTH + 8, height - 96, x - 4, 92)
        fun refresh() {
            list.show(filteredDyes().map { (entry, imported) -> dyeRow(entry, dye, imported) })
            list.setScrollAmount(0.0)
        }

        // Filter row: kind, then an optional color to sort by
        val kind = CycleButton.builder<DyeFilter>({ Component.literal(it.label) }, dyeFilter)
            .withValues(DyeFilter.entries)
            .displayOnlyValue()
            .withTooltip { Tooltip.create(Component.literal("Show all dyes, only static ones or only animated ones.")) }
            .create(x, 66, 64, 20, Component.literal("Kind")) { _, value -> dyeFilter = value; refresh() }
        val closest = EditBox(font, x + 68, 67, PANEL_WIDTH - 68, 18, Component.literal("Closest to")).apply {
            value = closestTo
            setHint(Component.literal("§8Closest to color..."))
            setTooltip(Tooltip.create(Component.literal("Type a color (FF8800 or &c) to sort dyes by how close they are. Animated dyes count their closest color.")))
            setTextColor(validColor(closestTo.isBlank(), parseColor(closestTo) != null))
            setResponder {
                closestTo = it
                setTextColor(validColor(it.isBlank(), parseColor(it) != null))
                refresh()
            }
        }
        addRenderableWidget(kind)
        addRenderableWidget(closest)

        refresh()
        addRenderableWidget(list)
    }

    // Imported dyes first, then Hypixel's; sorted by distance to the typed color when there is one
    private fun filteredDyes(): List<Pair<Dye, Boolean>> {
        val all = ItemCustomizer.customDyes.map { it to true } + DyePresets.all.map { it to false }
        val kept = all.filter { (entry, _) ->
            when (dyeFilter) {
                DyeFilter.All -> true
                DyeFilter.Static -> entry.frames.size == 1
                DyeFilter.Animated -> entry.frames.size > 1
            }
        }
        val target = parseColor(closestTo) ?: return kept
        return kept.sortedBy { (entry, _) -> entry.frames.minOf { colorDistance(it, target) } }
    }

    // "Redmean" RGB distance: cheap, and much closer to how different two colors look than plain RGB
    private fun colorDistance(a: Int, b: Int): Double {
        val r1 = a shr 16 and 0xFF; val g1 = a shr 8 and 0xFF; val b1 = a and 0xFF
        val r2 = b shr 16 and 0xFF; val g2 = b shr 8 and 0xFF; val b2 = b and 0xFF
        val rMean = (r1 + r2) / 2.0
        val dr = (r1 - r2).toDouble(); val dg = (g1 - g2).toDouble(); val db = (b1 - b2).toDouble()
        return (2 + rMean / 256) * dr * dr + 4 * dg * dg + (2 + (255 - rMean) / 256) * db * db
    }

    private fun dyeRow(entry: Dye, box: EditBox, imported: Boolean): Row {
        val label = Component.literal("■ ").withColor(entry.frames[0]).append(Component.literal(entry.name).withColor(if (imported) 0x55FFFF else -1))
        val pick = Button.builder(label) { box.value = entry.name }
            .tooltip(Tooltip.create(hexTooltip(entry, imported)))
            .build()
        if (!imported) return Row(null, null, pick)
        val delete = Button.builder(Component.literal("§c✕")) {
            ItemCustomizer.deleteDye(entry)
            rebuildWidgets()
        }.width(20).tooltip(Tooltip.create(Component.literal("Deletes this imported dye."))).build()
        return Row(null, null, pick, listOf(delete))
    }

    // The dye's hex, or first → last for animated ones like the wiki, each drawn in its own color
    private fun hexTooltip(entry: Dye, imported: Boolean): Component {
        fun hex(rgb: Int) = Component.literal("#%06X".format(rgb)).withColor(rgb)
        val text = hex(entry.frames[0])
        if (entry.frames.size > 1) text.append(Component.literal(" → ").withColor(-1)).append(hex(entry.frames.last()))
        if (imported) text.append(Component.literal("\nImported").withColor(0xAAAAAA))
        return text
    }

    private fun colorBox(value: String, dyes: Boolean, tip: String, set: (String) -> Unit) = textBox(value, tip) {}.apply {
        setResponder { set(it); edited(); setTextColor(validColor(it.isBlank(), ItemCustomizer.isValidColor(it, dyes))) }
        setTextColor(validColor(value.isBlank(), ItemCustomizer.isValidColor(value, dyes)))
    }

    private fun validColor(blank: Boolean, valid: Boolean) = if (blank) WHITE else if (valid) GREEN else RED

    private fun edited() = ItemCustomizer.changed()

    override fun extractRenderState(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, delta)
        val center = mainWidth / 2
        guiGraphics.centeredText(font, "§lItem Customizer §r§7(only you see this)", center, 8, -1)

        // Preview at 3x, then the name as it will show
        guiGraphics.pose().pushMatrix()
        guiGraphics.pose().translate(center - 24f, 22f)
        guiGraphics.pose().scale(3f, 3f)
        guiGraphics.item(stack, 0, 0)
        guiGraphics.pose().popMatrix()
        guiGraphics.centeredText(font, ItemCustomizer.customName(stack) ?: realName, center, 76, -1)
        if (!ItemCustomizer.enabled) guiGraphics.centeredText(font, "§cItem Customizer is disabled in the ClickGUI", center, height - 14, -1)

        if (dyesOpen) {
            val x = width - PANEL_WIDTH - 4
            guiGraphics.text(font, importError?.let { "§c$it" } ?: "§lDyes §r§7(import from the wiki)", x, 9, -1)
        }
    }

    override fun onClose() {
        ItemCustomizer.save()
        mc.gui.setScreen(null)
    }

    override fun isPauseScreen(): Boolean = false
}
