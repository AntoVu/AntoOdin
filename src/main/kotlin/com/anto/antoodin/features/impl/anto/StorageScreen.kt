// Feature idea from Chest Tracker by JackFred (LGPL-3.0). Written from scratch for AntoOdin, no Chest Tracker code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.impl.anto.StorageData.Category
import com.anto.antoodin.features.impl.anto.StorageData.Container
import com.anto.antoodin.features.impl.anto.StorageData.Entry
import com.anto.antoodin.features.impl.anto.StorageData.Source
import com.anto.antoodin.utils.Prices
import com.mojang.blaze3d.platform.InputConstants
import com.odtheking.odin.OdinMod.mc
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import java.util.IdentityHashMap
import kotlin.math.roundToInt

/**
 * A container-style window: source checkboxes on the left, the item grid in the middle, item info on the right.
 * Left click an item for where it is and how old that is; right click to go to it (highlight its chests, or open its menu).
 * Right click a place in the info panel to ignore that container (coop loot): it leaves search and value until shown again.
 */
class StorageScreen(
    private val previous: Screen?, private val initialText: String, private var exactKey: String?
) : Screen(Component.literal("Storage Tracker")) {
    /** Match: name or SkyBlock id matches first, lore-only matches after, each by value. */
    private enum class Sort { Value, Count, Name, Match }

    /** One item kind across all containers, or one unique item (see Item.cellKey). */
    private class Group(val entry: Entry) {
        var count = 0L
        var value = 0.0
        val placeCounts = LinkedHashMap<Container, Int>()
        /** One line per container, most first (a container can hold several stacks of it). */
        var places: List<Pair<Container, Int>> = emptyList()
    }

    companion object {
        // Kept between openings
        private val shown = Source.entries.toMutableSet()
        private val types = Category.entries.toMutableSet()
        private var showIgnored = false
        private var sort = Sort.Value

        private const val CELL = 18
        private const val PAD = 7
        private const val FILTER_W = 118
        private const val INFO_W = 180
        private const val LINE = 11
        // Filter checkbox rows (an 11 px box and a gap)
        private const val ROW = 12

        // Vanilla container colors
        private const val BODY = 0xFFC6C6C6.toInt()
        private const val LIGHT = 0xFFFFFFFF.toInt()
        private const val SHADOW = 0xFF555555.toInt()
        private const val BORDER = 0xFF000000.toInt()
        private const val SLOT = 0xFF8B8B8B.toInt()
        private const val SLOT_DARK = 0xFF373737.toInt()
        private const val TEXT = 0xFF404040.toInt()
        private const val HOVER_TEXT = 0xFF1E1E8C.toInt()
        // Darker than §6 so it reads on the gray panel
        private const val COIN = 0xFF9A6000.toInt()
    }

    private lateinit var search: EditBox
    private var builtVersion = -1
    private var builtPrices = -1
    private var groups: List<Group> = emptyList()
    private var info: Group? = null
    private var scroll = 0

    private var filterX = 0
    private var mainX = 0
    private var infoX = 0
    private var top = 0
    // Grid size from the module settings, shrunk to what fits the screen
    private var cols = 12
    private var rows = 7
    private val mainW get() = PAD + cols * CELL + 4 + 12 + PAD
    private val mainH get() = PAD + 10 + 20 + rows * CELL + 4 + 22 + PAD
    // Each panel keeps its own height, but near-equal ones (max rows) snap together instead of ending 2 px apart
    private val snap get() = kotlin.math.abs(mainH - filterH) < CELL
    private val panelH get() = if (snap) maxOf(mainH, filterH) else mainH
    private val filterPanelH get() = if (snap) maxOf(mainH, filterH) else filterH
    // Filter rows: the sources, "Ignored", then the item types under their own title
    private val ignoredRow = Source.entries.size
    private val filterRows = ignoredRow + 1 + Category.entries.size
    private val typeTitleY get() = top + PAD + 14 + (ignoredRow + 1) * ROW + 6
    private fun rowY(i: Int) = if (i <= ignoredRow) top + PAD + 14 + i * ROW else typeTitleY + 14 + (i - ignoredRow - 1) * ROW
    private val filterH get() = rowY(filterRows) - top + PAD
    private var dragging = false
    // Bottom of the main panel: the two value checkboxes, then the totals
    private val footY get() = top + panelH - PAD - 22
    private val toggleLabels = listOf("Full Value", "No Soulbound")
    private fun toggleX(i: Int) = mainX + PAD + if (i == 0) 0 else 15 + font.width(toggleLabels[0]) + 10
    private fun toggleOn(i: Int) = if (i == 0) StorageData.estimate else StorageData.excludeSoulbound
    private fun toggleAt(x: Double, y: Double) = toggleLabels.indices.firstOrNull {
        x >= toggleX(it) && x < toggleX(it) + 15 + font.width(toggleLabels[it]) && y >= footY - 2 && y < footY + 10
    }
    private val gridX get() = mainX + PAD
    private val gridY get() = top + PAD + 30

    override fun init() {
        super.init()
        cols = StorageTracker.columns.coerceAtMost((width - FILTER_W - INFO_W - 4 - PAD * 2 - 16) / CELL).coerceAtLeast(9)
        rows = StorageTracker.rows.coerceAtMost((height - (PAD * 2 + 60)) / CELL).coerceAtLeast(6)
        val total = FILTER_W + 2 + mainW + 2 + INFO_W
        filterX = ((width - total) / 2).coerceAtLeast(0)
        mainX = filterX + FILTER_W + 2
        infoX = mainX + mainW + 2
        top = ((height - maxOf(mainH, filterH)) / 2).coerceAtLeast(0)

        search = textBox(initialText, "Search by name, lore or SkyBlock ID.") {
            // Typing replaces the exact match a hovered-item search starts with
            if (it != initialText) exactKey = null
            rebuild()
        }.also {
            it.setPosition(gridX, top + PAD + 11)
            it.width = cols * CELL - 66
            it.height = 16
            it.setHint(Component.literal("§7Search..."))
            it.setTooltip(null)
        }
        addRenderableWidget(search)
        addRenderableWidget(Button.builder(sortText()) { b ->
            sort = Sort.entries[(sort.ordinal + 1) % Sort.entries.size]
            b.message = sortText()
            rebuild()
        }.bounds(gridX + cols * CELL - 62, top + PAD + 10, 62 + 16, 18).build())

        // Select all / none, next to the "Show" title
        val small = { text: String, x: Int, action: () -> Unit ->
            addRenderableWidget(Button.builder(Component.literal(text)) { action(); rebuild() }.bounds(x, top + PAD - 3, 32, 13).build())
        }
        small("All", filterX + FILTER_W - PAD - 66) { shown.addAll(Source.entries) }
        small("None", filterX + FILTER_W - PAD - 32) { shown.clear() }
        addRenderableWidget(Button.builder(Component.literal("All")) { types.addAll(Category.entries); rebuild() }
            .bounds(filterX + FILTER_W - PAD - 66, typeTitleY - 3, 32, 13).build())
        addRenderableWidget(Button.builder(Component.literal("None")) { types.clear(); rebuild() }
            .bounds(filterX + FILTER_W - PAD - 32, typeTitleY - 3, 32, 13).build())

        setInitialFocus(search)
        rebuild()
    }

    private fun sortText() = Component.literal("Sort: ${sort.name}")

    /** [keepScroll] for rebuilds the user didn't cause (data loaded, prices arrived). */
    private fun rebuild(keepScroll: Boolean = false) {
        val query = search.value.trim().lowercase()
        val byKey = LinkedHashMap<String, Group>()
        // Each shared item is tested once, however many containers hold it
        val matches = IdentityHashMap<StorageData.Item, Boolean>()
        builtVersion = StorageData.version
        builtPrices = Prices.version
        for (c in StorageData.containers.values) {
            if (c.source !in shown || !showIgnored && c.key in StorageData.ignored) continue
            for (e in c.entries) {
                val match = matches.getOrPut(e.item) {
                    if (StorageData.excludeSoulbound && e.item.soulbound) false
                    // A hovered-item search ignores the type filter
                    else if (exactKey != null) e.key == exactKey else e.item.category in types && (query.isEmpty() || query in e.searchText)
                }
                if (!match) continue
                val g = byKey.getOrPut(e.cellKey) { Group(e) }
                g.count += e.count
                g.value += StorageData.value(e)
                g.placeCounts.merge(c, e.count, Int::plus)
            }
        }
        groups = when (sort) {
            Sort.Value -> byKey.values.sortedByDescending { it.value }
            Sort.Count -> byKey.values.sortedByDescending { it.count }
            Sort.Name -> byKey.values.sortedBy { it.entry.name.lowercase() }
            Sort.Match -> byKey.values.sortedWith(
                compareBy<Group> { query !in it.entry.name.lowercase() && query !in it.entry.id.lowercase() }.thenByDescending { it.value }
            )
        }.let { sorted ->
            // Armor alone: each set together, helmet to boots, sets in the order the sort puts their first piece
            if (types == setOf(Category.ARMOR)) sorted.groupBy { it.entry.item.set }.values.flatMap { set -> set.sortedBy { it.entry.item.piece } }
            else sorted
        }
        groups.forEach { g -> g.places = g.placeCounts.map { it.key to it.value }.sortedByDescending { it.second } }
        info = groups.firstOrNull { it.entry.cellKey == info?.entry?.cellKey } ?: groups.singleOrNull()
        scroll = if (keepScroll) scroll.coerceIn(0, maxScroll) else 0
    }

    private val maxScroll get() = ((groups.size + cols - 1) / cols - rows).coerceAtLeast(0)

    private fun groupAt(x: Double, y: Double): Group? {
        if (x < gridX || y < gridY || x >= gridX + cols * CELL || y >= gridY + rows * CELL) return null
        return groups.getOrNull((((y - gridY) / CELL).toInt() + scroll) * cols + ((x - gridX) / CELL).toInt())
    }

    /** The checkbox row under the mouse, or null. */
    private fun filterAt(x: Double, y: Double): Int? {
        if (x < filterX || x >= filterX + FILTER_W) return null
        return (0 until filterRows).firstOrNull { y >= rowY(it) && y < rowY(it) + ROW }
    }

    // Bottom of the info panel: the "Ignore value" checkbox; places stop above it
    private val ignoreValueY get() = top + panelH - PAD - 10
    private val placesEnd get() = ignoreValueY - 4

    private fun ignoreValueAt(x: Double, y: Double) = info != null &&
        x >= infoX + PAD && x < infoX + PAD + 15 + font.width("Ignore value") && y >= ignoreValueY - 2 && y < ignoreValueY + 10

    private fun placeAt(x: Double, y: Double): Container? {
        val g = info ?: return null
        if (x < infoX || x >= infoX + INFO_W) return null
        val first = top + PAD + 36
        if (y < first || y >= placesEnd) return null
        return g.places.getOrNull(((y - first) / (LINE * 2)).toInt())?.first
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        val x = event.x()
        val y = event.y()
        val right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT

        if (x >= barX && x < barX + 12 && y >= gridY && y < gridY + rows * CELL) {
            dragging = true
            dragTo(y)
            return true
        }
        groupAt(x, y)?.let { g ->
            if (!right) { info = g; return true }
            // Island chests first; otherwise the menu holding the most of it (places are sorted by count)
            val chests = g.places.map { it.first }.filter { it.source == Source.ISLAND_CHEST }
            if (chests.isNotEmpty()) StorageTracker.highlight(chests, g.entry.key)
            else g.places.firstOrNull()?.let { StorageTracker.goTo(it.first, g.entry.key) }
            return true
        }
        if (ignoreValueAt(x, y)) {
            info?.let { StorageData.toggleIgnoredItem(it.entry.cellKey) }
            return true
        }
        toggleAt(x, y)?.let {
            if (it == 0) StorageData.estimate = !StorageData.estimate else StorageData.excludeSoulbound = !StorageData.excludeSoulbound
            rebuild()
            return true
        }
        filterAt(x, y)?.let { row ->
            when {
                row < ignoredRow -> Source.entries[row].let { if (!shown.remove(it)) shown.add(it) }
                row == ignoredRow -> showIgnored = !showIgnored
                else -> Category.entries[row - ignoredRow - 1].let { if (!types.remove(it)) types.add(it) }
            }
            rebuild()
            return true
        }
        placeAt(x, y)?.let {
            if (right) StorageData.toggleIgnored(it.key) else StorageTracker.goTo(it, info?.entry?.key)
            return true
        }
        return super.mouseClicked(event, doubleClick)
    }

    private val barX get() = gridX + cols * CELL + 4

    // Scrollbar drag: the thumb's center follows the mouse
    private fun dragTo(y: Double) {
        val track = rows * CELL - 15
        scroll = if (maxScroll == 0) 0 else (((y - gridY - 7.5) / track) * maxScroll).roundToInt().coerceIn(0, maxScroll)
    }

    override fun mouseDragged(event: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        if (dragging) { dragTo(event.y()); return true }
        return super.mouseDragged(event, dx, dy)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        dragging = false
        return super.mouseReleased(event)
    }

    override fun mouseScrolled(x: Double, y: Double, dx: Double, dy: Double): Boolean {
        scroll = (scroll - dy.toInt()).coerceIn(0, maxScroll)
        return true
    }

    // Panels go over the blurred background and under the widgets
    override fun extractBackground(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(g, mouseX, mouseY, delta)
        panel(g, filterX, top, FILTER_W, filterPanelH)
        panel(g, mainX, top, mainW, panelH)
        info?.let { panel(g, infoX, top, INFO_W, panelH) }
    }

    override fun extractRenderState(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        // The profile's file can finish loading, and prices arrive, while this is open
        if (builtVersion != StorageData.version || builtPrices != Prices.version) rebuild(keepScroll = true)
        super.extractRenderState(g, mouseX, mouseY, delta)

        g.text(font, "Storage Tracker", mainX + PAD, top + PAD, TEXT, false)
        drawFilters(g, mouseX, mouseY)
        val hovered = drawGrid(g, mouseX, mouseY)

        // Pinned to the panel's bottom
        toggleLabels.forEachIndexed { i, label ->
            val x = toggleX(i)
            slot(g, x, footY - 2, 11, 11)
            if (toggleOn(i)) g.text(font, "✔", x + 2, footY, 0xFF2E7D32.toInt(), false)
            val over = toggleAt(mouseX.toDouble(), mouseY.toDouble()) == i
            g.text(font, label, x + 15, footY, if (over) HOVER_TEXT else TEXT, false)
            if (over) g.setTooltipForNextFrame(font, font.split(Component.literal(
                if (i == 0) "Adds what's applied to items: enchants, potato books, recomb, stars, gemstones and slots, scrolls and upgrades."
                else "Leaves out soulbound and co-op soulbound items."
            ), 200), mouseX, mouseY)
        }
        when {
            StorageData.profile == null -> g.text(font, "§4No profile yet: join SkyBlock once.", mainX + PAD, footY + LINE, TEXT, false)
            else -> {
                val end = valueText(g, "Shown: ", coins(groups.sumOf { it.value }), mainX + PAD, footY + LINE)
                g.text(font, "§8  ·  ${StorageData.containers.size} recorded", end, footY + LINE, TEXT, false)
            }
        }

        info?.let { drawInfo(g, it, mouseX, mouseY) }

        hovered?.let { h ->
            val lines = getTooltipFromItem(mc, h.entry.stack).toMutableList()
            lines += Component.literal("")
            lines += Component.literal("§7Stored: §f${"%,d".format(h.count)}  §7Value: §6${coins(h.value)}" +
                if (h.entry.cellKey in StorageData.ignoredItems) " §8(ignored)" else "")
            lines += Component.literal("§eLeft click§7 to see where it is")
            lines += Component.literal("§eRight click§7 to go to it")
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY)
        }
    }

    private fun drawFilters(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) {
        val x = filterX + PAD
        g.text(font, "Show", x, top + PAD, TEXT, false)
        g.text(font, "Type", x, typeTitleY, TEXT, false)
        for (i in 0 until filterRows) {
            val y = rowY(i)
            val (label, on) = when {
                i < ignoredRow -> Source.entries[i].let { it.label to (it in shown) }
                i == ignoredRow -> "§8Ignored" to showIgnored
                else -> Category.entries[i - ignoredRow - 1].let { it.label to (it in types) }
            }
            slot(g, x, y, 11, 11)
            if (on) g.text(font, "✔", x + 2, y + 2, 0xFF2E7D32.toInt(), false)
            val over = mouseX in filterX until filterX + FILTER_W && mouseY in y until y + ROW
            g.text(font, label, x + 15, y + 2, if (over) HOVER_TEXT else TEXT, false)
            if (!over) continue
            val tip = when {
                i < ignoredRow -> Source.entries[i].let { "${it.label}: §6${coins(StorageData.value(it))}" }
                i == ignoredRow -> "Containers you ignored (${StorageData.ignored.size})"
                else -> null
            }
            tip?.let { g.setTooltipForNextFrame(font, Component.literal(it), mouseX, mouseY) }
        }
    }

    private fun drawGrid(g: GuiGraphicsExtractor, mouseX: Int, mouseY: Int): Group? {
        var hovered: Group? = null
        for (row in 0 until rows) for (col in 0 until cols) {
            val x = gridX + col * CELL
            val y = gridY + row * CELL
            slot(g, x, y, CELL, CELL)
            val group = groups.getOrNull((row + scroll) * cols + col) ?: continue
            if (group === info) g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0x80FFD700.toInt())
            g.item(group.entry.stack, x + 1, y + 1)
            if (group.count > 1) count(g, compact(group.count), x + CELL - 1, y + CELL - 1)
            if (mouseX in x until x + CELL && mouseY in y until y + CELL) {
                g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0x80FFFFFF.toInt())
                hovered = group
            }
        }
        if (groups.isEmpty()) g.text(font, "Nothing found.", gridX + 4, gridY + 5, LIGHT, true)

        // Scrollbar: a sunken track with a raised thumb
        val barH = rows * CELL
        slot(g, barX, gridY, 12, barH)
        val thumbH = 15
        val thumbY = gridY + if (maxScroll == 0) 0 else (barH - thumbH) * scroll / maxScroll
        panel(g, barX + 1, thumbY + 1, 10, thumbH - 2, border = false)
        return hovered
    }

    private fun drawInfo(g: GuiGraphicsExtractor, group: Group, mouseX: Int, mouseY: Int) {
        val x = infoX + PAD
        g.item(group.entry.stack, x, top + PAD)
        g.text(font, font.plainSubstrByWidth(group.entry.name, INFO_W - PAD * 2 - 20), x + 20, top + PAD, TEXT, false)
        valueText(g, "${"%,d".format(group.count)}x  ", coins(group.value), x + 20, top + PAD + LINE)
        val first = top + PAD + 36
        group.places.forEachIndexed { i, (c, count) ->
            val y = first + i * LINE * 2
            if (y + LINE * 2 > placesEnd) return@forEachIndexed
            val over = mouseX in infoX until infoX + INFO_W && mouseY in y until y + LINE * 2
            val ignored = c.key in StorageData.ignored
            g.text(font, "${if (ignored) "§8" else ""}${c.where()} §8x$count", x, y, if (over) HOVER_TEXT else TEXT, false)
            g.text(font, "§8updated ${ago(c.seenAt)}${if (ignored) " · ignored" else ""}", x + 6, y + LINE - 1, TEXT, false)
            if (over) g.setComponentTooltipForNextFrame(font, listOf(
                Component.literal(if (c.source == Source.ISLAND_CHEST) "§eLeft click§7 to highlight this chest" else "§eLeft click§7 to open it"),
                Component.literal(if (ignored) "§eRight click§7 to stop ignoring it" else "§eRight click§7 to ignore it")
            ), mouseX, mouseY)
        }

        val ignoredValue = group.entry.cellKey in StorageData.ignoredItems
        slot(g, x, ignoreValueY - 2, 11, 11)
        if (ignoredValue) g.text(font, "✔", x + 2, ignoreValueY, 0xFF2E7D32.toInt(), false)
        val over = ignoreValueAt(mouseX.toDouble(), mouseY.toDouble())
        g.text(font, "Ignore value", x + 15, ignoreValueY, if (over) HOVER_TEXT else TEXT, false)
        if (over) g.setTooltipForNextFrame(font, Component.literal("Counts this item as worth nothing, e.g. glitched items."), mouseX, mouseY)
    }

    /** Label in the panel's text color, then the coin value; returns the x after it. */
    private fun valueText(g: GuiGraphicsExtractor, label: String, value: String, x: Int, y: Int): Int {
        g.text(font, label, x, y, TEXT, false)
        val vx = x + font.width(label)
        g.text(font, value, vx, y, COIN, false)
        return vx + font.width(value)
    }

    /** Vanilla container panel: black outline, light top-left edge, dark bottom-right edge. */
    private fun panel(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, border: Boolean = true) {
        val i = if (border) 1 else 0
        if (border) g.fill(x, y, x + w, y + h, BORDER)
        g.fill(x + i, y + i, x + w - i, y + h - i, SHADOW)
        g.fill(x + i, y + i, x + w - i - 2, y + h - i - 2, LIGHT)
        g.fill(x + i + 2, y + i + 2, x + w - i - 2, y + h - i - 2, BODY)
    }

    /** Vanilla slot: dark top-left edge, light bottom-right edge. */
    private fun slot(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int) {
        g.fill(x, y, x + w, y + h, LIGHT)
        g.fill(x, y, x + w - 1, y + h - 1, SLOT_DARK)
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, SLOT)
    }

    override fun onClose() = mc.gui.setScreen(previous)

    override fun isPauseScreen(): Boolean = false

    /** Stack count at 3/4 size, right-aligned to the slot's bottom-right corner, so 4 characters still fit. */
    private fun count(g: GuiGraphicsExtractor, text: String, right: Int, bottom: Int) {
        g.pose().pushMatrix()
        g.pose().translate(right.toFloat(), bottom.toFloat())
        g.pose().scale(0.75f)
        g.text(font, text, -font.width(text), -font.lineHeight + 1, LIGHT, true)
        g.pose().popMatrix()
    }

    // At most 4 characters: 999, 1.2k, 12k, 999k, 1.2m
    private fun compact(n: Long): String = when {
        n >= 10_000_000 -> "${n / 1_000_000}m"
        n >= 1_000_000 -> "%.1fm".format(n / 1_000_000.0)
        n >= 10_000 -> "${n / 1000}k"
        n >= 1_000 -> "%.1fk".format(n / 1000.0)
        else -> n.toString()
    }

    private fun coins(v: Double): String = when {
        v >= 1e9 -> "%.2fB".format(v / 1e9)
        v >= 1e6 -> "%.2fM".format(v / 1e6)
        v >= 1e3 -> "%.1fk".format(v / 1e3)
        else -> "%.0f".format(v)
    }

    // Ender chest, backpacks and sacks can change without being opened, so their age matters
    private fun ago(time: Long): String {
        val minutes = (System.currentTimeMillis() - time) / 60_000
        return when {
            minutes < 1 -> "just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 48 * 60 -> "${minutes / 60}h ago"
            else -> "${minutes / 1440}d ago"
        }
    }
}
