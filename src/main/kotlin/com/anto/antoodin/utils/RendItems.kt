package com.anto.antoodin.utils

import com.odtheking.odin.utils.itemId
import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.item.Items

/** SkyBlock ids of the items used in a Kuudra rend. Shared by Auto Rend and Rend Action Spots. */
object RendItems {
    val BONEMERANG = setOf("BONE_BOOMERANG", "STARRED_BONE_BOOMERANG")
    val TERMINATOR = setOf("TERMINATOR", "STARRED_TERMINATOR")
    val AOTS = setOf("AXE_OF_THE_SHREDDED", "STARRED_AXE_OF_THE_SHREDDED")
    val FLAY = setOf("FLAMING_FLAY", "SOUL_WHIP")
    val PITCHFORK = setOf("POLTERGEIST_PITCHFORK")
    val ICE_SPRAY = setOf("ICE_SPRAY_WAND", "STARRED_ICE_SPRAY_WAND")
    val HOLLOW_WAND = setOf("HOLLOW_WAND")

    /** Whether a right click now casts a rod. No bobber out means it isn't a reel in; Flay and Soul Whip are rods underneath. */
    fun isRodCast(player: LocalPlayer): Boolean {
        val held = player.mainHandItem
        return held.`is`(Items.FISHING_ROD) && held.itemId !in FLAY && player.fishing == null
    }
}
