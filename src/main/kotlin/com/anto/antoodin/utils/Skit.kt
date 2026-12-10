package com.anto.antoodin.utils

import com.odtheking.odin.features.Category

/** AntoOdin's Click GUI categories. Dungeon, Boss, Skyblock and Render are Odin's own (Category.custom reuses them by name). */
object Skit {
    @JvmField val DUNGEON: Category = Category.DUNGEON
    @JvmField val BOSS: Category = Category.BOSS
    @JvmField val INVENTORY = Category.custom("Inventory", 690, 10)
    @JvmField val SKYBLOCK: Category = Category.SKYBLOCK
    @JvmField val RENDER: Category = Category.RENDER
    @JvmField val GENERAL = Category.custom("General", 860, 10)

    /** Panel order in AntoOdin's Click GUI. */
    val all = listOf(DUNGEON, BOSS, RENDER, SKYBLOCK, INVENTORY, GENERAL)
}
