package com.anto.antoodin.features.impl.anto

import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.utils.skyblock.dungeon.DungeonClass
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Per-class Fast Leap targets: one row per phase, class letter (A/B/M/H/T) or player name; Door Opener is on/off.
 * Left: presets for all classes at once (built-in HEE3/TEE3 and saved ones). Right: inputs (what can be typed).
 */
class FastLeapScreen(private val previous: Screen?, private val clazz: DungeonClass = DungeonClass.ARCHER) :
    Screen(Component.literal("Fast Leap")) {

    private val phases = FastLeap.Phase.entries
    private val rows = (phases.size + 1) / 2

    private fun columnX(col: Int) = width / 2 - COLUMN_WIDTH - 10 + col * (COLUMN_WIDTH + 20)
    private fun rowY(row: Int) = 52 + row * 22
    // Side panels fill the space left and right of the two columns
    private fun panelWidth() = (columnX(0) - 16).coerceAtMost(140)
    // Panels hug the screen edges, away from the columns
    private fun leftPanelX() = EDGE
    private fun rightPanelX() = width - EDGE - panelWidth()

    override fun init() {
        super.init()
        val tabX = width / 2 - FastLeap.classes.size * 42
        FastLeap.classes.forEachIndexed { i, c ->
            addRenderableWidget(Button.builder(Component.literal(c.name.lowercase().replaceFirstChar(Char::uppercase))) {
                mc.gui.setScreen(FastLeapScreen(previous, c))
            }.bounds(tabX + i * 84, 22, 80, 20).build()).active = c != clazz
        }

        phases.forEachIndexed { i, phase ->
            val x = columnX(i / rows) + COLUMN_WIDTH - FIELD_WIDTH
            val y = rowY(i % rows)
            if (phase == FastLeap.Phase.DOOR_OPENER) {
                addRenderableWidget(Button.builder(doorText()) { button ->
                    FastLeap.set(clazz, phase, if (FastLeap.get(clazz, phase).isBlank()) "on" else "")
                    button.message = doorText()
                }.bounds(x, y, FIELD_WIDTH, 18).build())
            } else {
                val box = EditBox(font, x, y, FIELD_WIDTH, 18, Component.literal(phase.label))
                box.setMaxLength(24) // "@melody/" or "@incore/" + a 16-letter name
                box.setHint(Component.literal("Letter/name"))
                box.value = FastLeap.get(clazz, phase)
                box.setResponder { FastLeap.set(clazz, phase, it) }
                addRenderableWidget(box)
            }
        }

        addPresets()

        addRenderableWidget(Button.builder(Component.literal("Done")) { onClose() }
            .bounds(width / 2 - 50, rowY(rows) + 6, 100, 20).build())
    }

    // ponytail: no scrolling, about 10 saved presets fit at GUI scale 3; add a scroll list if people save more
    private fun addPresets() {
        val x = leftPanelX()
        val w = panelWidth()
        var y = rowY(0)
        for (name in FastLeap.presetNames()) {
            val builtIn = FastLeap.isBuiltInPreset(name)
            val active = FastLeap.isPresetActive(name)
            val label = (if (active) "§a✔ " else "") + name
            addRenderableWidget(Button.builder(Component.literal(label)) {
                FastLeap.applyPreset(name)
                reopen()
            }.bounds(x, y, if (builtIn) w else w - 20, 18).tooltip(Tooltip.create(Component.literal(
                (BUILT_IN[name] ?: "Your saved preset.") + "\n\nClick to load it. Replaces the targets of every class."
            ))).build()).active = !active
            if (!builtIn) addRenderableWidget(Button.builder(Component.literal("§cx")) {
                FastLeap.deletePreset(name)
                reopen()
            }.bounds(x + w - 18, y, 18, 18).tooltip(Tooltip.create(Component.literal("Deletes $name."))).build())
            y += 22
        }

        val nameBox = EditBox(font, x, y + 6, w - 44, 18, Component.literal("Preset name"))
        nameBox.setMaxLength(20)
        nameBox.setHint(Component.literal("Name"))
        addRenderableWidget(nameBox)
        addRenderableWidget(Button.builder(Component.literal("Save")) {
            if (FastLeap.savePreset(nameBox.value.trim())) reopen()
        }.bounds(x + w - 40, y + 6, 40, 18).tooltip(Tooltip.create(Component.literal(
            "Saves the targets of every class as a preset. The same name replaces that preset. HEE3 and TEE3 can't be replaced."
        ))).build())
    }

    private fun reopen() = mc.gui.setScreen(FastLeapScreen(previous, clazz))

    private fun doorText() = Component.literal(if (FastLeap.get(clazz, FastLeap.Phase.DOOR_OPENER).isBlank()) "Off" else "On")

    override fun extractRenderState(guiGraphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, delta)
        guiGraphics.centeredText(font, "Fast Leap targets for ${clazz.name.lowercase()}. Blank = off", width / 2, 8, -1)
        phases.forEachIndexed { i, phase ->
            val x = columnX(i / rows)
            val y = rowY(i % rows) + 5
            guiGraphics.text(font, phase.label, x, y, -1)
            // Hovering a title shows when that phase is active
            if (mouseX in x..x + font.width(phase.label) && mouseY in y - 2..y + font.lineHeight)
                guiGraphics.setTooltipForNextFrame(font, font.split(Component.literal(FastLeap.trigger(phase)), 250), mouseX, mouseY)
        }

        val w = panelWidth()
        // Titles sit just under the class tabs (y 22-42)
        guiGraphics.text(font, "§lPresets", leftPanelX(), rowY(0) - 10, -1)
        guiGraphics.text(font, "§lInputs", rightPanelX(), rowY(0) - 10, -1)
        var y = rowY(0)
        fun paragraphs(lines: List<String>) = lines.forEach { line ->
            for (part in font.split(Component.literal(line), w)) {
                guiGraphics.text(font, part, rightPanelX(), y, -1)
                y += font.lineHeight + 1
            }
            y += 4
        }
        paragraphs(HELP)
        guiGraphics.text(font, "§lTiming", rightPanelX(), y + 4, -1)
        y += 16
        paragraphs(FastLeap.timingHelp())

        guiGraphics.centeredText(font, "Hover a phase name to see when it is active and what it's for", width / 2, rowY(rows) + 32, 0xFF888888.toInt())
    }

    override fun onClose() {
        FastLeap.save()
        mc.gui.setScreen(previous)
    }

    override fun isPauseScreen(): Boolean = false

    private companion object {
        const val COLUMN_WIDTH = 186
        const val FIELD_WIDTH = 84
        const val EDGE = 8

        val BUILT_IN = mapOf(
            "HEE3" to "Healer does EE3: everyone leaps to H at EE3. The defaults.",
            "TEE3" to "Tank does EE3: everyone leaps to T at EE3 (the Healer too), the Tank has none.",
        )

        val HELP = listOf(
            "§eA B M H T §7a class (first alive one)",
            "§eName §7a specific player",
            "§e@incore §7Recore: first teammate inside the core",
            "§e@melody §7During S#: whoever opened melody first",
            "§e/M §7after @incore or @melody: fallback when nobody matches (@incore/M)",
            "§eBlank §7no fast leap, left click works as normal",
        )
    }
}
