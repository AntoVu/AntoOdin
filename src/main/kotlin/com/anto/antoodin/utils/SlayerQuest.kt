package com.anto.antoodin.utils

import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.utils.noControlCodes
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.PlayerTeam

/** Slayer quest helpers: the sidebar quest line and "Spawned by: <you>" boss name tags. */
object SlayerQuest {
    /** True while a sidebar line contains [text], e.g. "Sven Packmaster V". */
    fun sidebarHas(text: String): Boolean {
        val scoreboard = mc.level?.scoreboard ?: return false
        val objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return false
        return scoreboard.listPlayerScores(objective).any { score ->
            val name = score.ownerName().string
            // Hypixel pads sidebar lines with emoji, so compare plain ASCII only
            val line = PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(name), Component.literal(name)).string
            text in line.noControlCodes.filter { it.code in 32..126 }
        }
    }

    /** Named stands stacked with [stand]: a boss's name, timer and "Spawned by" lines. */
    fun neighborStands(stand: Entity): List<ArmorStand> =
        mc.level?.getEntities(stand, stand.boundingBox.inflate(0.1, 1.5, 0.1)) { it is ArmorStand && it.hasCustomName() }
            ?.filterIsInstance<ArmorStand>().orEmpty()

    /** True if [stand]'s tag stack has your "Spawned by" line. */
    fun isMine(stand: Entity) = neighborStands(stand).any { mc.user.name in it.name.string }
}
