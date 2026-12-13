// Feature idea from SkyHanni (LGPL-2.1). Written from scratch for AntoOdin, no SkyHanni code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.utils.Prices
import com.odtheking.odin.utils.customData
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.StringTag
import kotlin.jvm.optionals.getOrNull

/**
 * Estimated value of one item: its own price plus what was applied to it (enchants, potato books, recomb,
 * stars, gemstones and slots, scrolls, upgrades), all priced like the item itself. Reforge stones aren't
 * counted: nothing public maps a reforge to its stone.
 */
object StorageValue {
    // Upgrades whose NBT key holds how many were applied
    private val counted = mapOf(
        "art_of_war_count" to "THE_ART_OF_WAR", "wood_singularity_count" to "WOOD_SINGULARITY", "jalapeno_count" to "JALAPENO_BOOK",
        "farming_for_dummies_count" to "FARMING_FOR_DUMMIES", "wet_book_count" to "WET_BOOK", "polarvoid" to "POLARVOID_BOOK",
        "bookworm_books" to "BOOKWORM_BOOK", "sack_pss" to "POCKET_SACK_IN_A_SACK", "tuned_transmission" to "TRANSMISSION_TUNER",
        "mana_disintegrator_count" to "MANA_DISINTEGRATOR", "levelable_overclocks" to "OVERCLOCKER_3000"
    )
    // Applied once if the key is there and non-zero
    private val once = mapOf(
        "rarity_upgrades" to listOf("RECOMBOBULATOR_3000"), "artOfPeaceApplied" to listOf("THE_ART_OF_PEACE"),
        "divan_powder_coating" to listOf("DIVAN_POWDER_COATING"), "mithril_infusion" to listOf("MITHRIL_INFUSION"),
        "free_will" to listOf("FREE_WILL"), "ethermerge" to listOf("ETHERWARP_MERGER", "ETHERWARP_CONDUIT")
    )
    // Keys whose value is the id of what was applied (lowercase for drill parts)
    private val named = listOf("skin", "dye_item", "power_ability_scroll", "drill_part_engine", "drill_part_fuel_tank", "drill_part_upgrade_module")
    // Enchants that level up with use: only the first level was bought
    private val stacking = setOf("champion", "compact", "cultivating", "expertise", "hecatomb", "absorb", "toxophilite")
    // Slots that take any gem of a group; the gem is in "<slot>_gem"
    private val anyGemSlots = setOf("COMBAT", "OFFENSIVE", "DEFENSIVE", "MINING", "UNIVERSAL", "CHISEL")
    private val masterStars = listOf("FIRST", "SECOND", "THIRD", "FOURTH", "FIFTH")

    private fun price(id: String) = StorageData.unitPrice(id)
    private fun price(cost: Prices.Cost) = cost.coins + cost.items.entries.sumOf { (id, n) -> price(id) * n }

    fun of(item: StorageData.Item): Double {
        val data = item.stack.customData
        val rawId = data.getString("id").getOrNull().orEmpty()
        var total = if (item.id.isEmpty()) 0.0 else price(item.id)
        // A book's or rune's own price already covers its enchant or rune
        if (rawId == "ENCHANTED_BOOK" || rawId.endsWith("RUNE")) return total

        data.getIntOr("hot_potato_count", 0).takeIf { it > 0 }?.let { n ->
            total += price("HOT_POTATO_BOOK") * minOf(n, 10) + price("FUMING_POTATO_BOOK") * (n - 10).coerceAtLeast(0)
        }
        for ((key, id) in counted) total += price(id) * data.getIntOr(key, 0).coerceAtLeast(0)
        for ((key, ids) in once) if (data.getIntOr(key, 0) != 0) total += ids.sumOf(::price)
        if (data.contains("stats_book")) total += price("BOOK_OF_STATS")
        for (key in named) data.getString(key).getOrNull()?.takeIf { it.isNotEmpty() }?.let { total += price(it.uppercase()) }
        data.getString("talisman_enrichment").getOrNull()?.let { total += price("TALISMAN_ENRICHMENT_${it.uppercase()}") }
        data.getListOrEmpty("ability_scroll").forEach { tag -> tag.asString().getOrNull()?.let { total += price(it) } }
        data.getListOrEmpty("boosters").forEach { tag -> tag.asString().getOrNull()?.let { total += price("${it.uppercase()}_BOOSTER") } }
        data.getCompound("runes").getOrNull()?.let { runes ->
            for (rune in runes.keySet()) total += price("RUNE-${rune.uppercase()}-${runes.getIntOr(rune, 1)}")
        }

        total += enchants(data, rawId)
        total += stars(data, rawId)
        data.getCompound("gems").getOrNull()?.let { total += gems(it, rawId) }
        return total
    }

    private fun enchants(data: CompoundTag, rawId: String): Double {
        val enchants = data.getCompound("enchantments").getOrNull() ?: return 0.0
        var total = 0.0
        for (name in enchants.keySet()) {
            val level = enchants.getIntOr(name, 0)
            if (level <= 0) continue
            if (name == "efficiency") {
                // Levels past 5 are Sil Ex (the Stonk starts at 6)
                total += price("SIL_EX") * (level - if (rawId == "STONK_PICKAXE") 6 else 5).coerceAtLeast(0)
                continue
            }
            if (name in stacking) { total += price("ENCHANTMENT_${name.uppercase()}_1"); continue }
            // Highest level with a price; each level above it is two of the one below
            for (l in level downTo 1) {
                val p = price("ENCHANTMENT_${name.uppercase()}_$l")
                if (p > 0) { total += p * (1 shl (level - l)); break }
            }
        }
        return total
    }

    private fun stars(data: CompoundTag, rawId: String): Double {
        val stars = maxOf(data.getIntOr("upgrade_level", 0), data.getIntOr("dungeon_item_level", 0))
        if (stars <= 0) return 0.0
        val costs = Prices.starCosts(rawId)
        var total = costs.take(stars).sumOf(::price)
        // Dungeon items: stars 6-10 are master stars
        if (costs.size <= 5 && stars > 5) total += masterStars.take(stars - 5).sumOf { price("${it}_MASTER_STAR") }
        return total
    }

    private fun gems(gems: CompoundTag, rawId: String): Double {
        var total = 0.0
        for (key in gems.keySet()) {
            if (key.endsWith("_gem") || key == "unlocked_slots") continue
            val quality = when (val tag = gems.get(key)) {
                is StringTag -> tag.value()
                is CompoundTag -> tag.getString("quality").getOrNull()
                else -> null
            } ?: continue
            val slot = key.substringBeforeLast('_')
            val type = if (slot in anyGemSlots) gems.getString("${key}_gem").getOrNull() ?: continue else slot
            total += price("${quality}_${type}_GEM")
        }
        // Unlocked slots: "<TYPE>_<n>" is the n-th slot of that type in the item's slot list
        val slots = Prices.slotCosts(rawId)
        gems.getListOrEmpty("unlocked_slots").forEach { tag ->
            val unlocked = tag.asString().getOrNull() ?: return@forEach
            val type = unlocked.substringBeforeLast('_')
            val n = unlocked.substringAfterLast('_').toIntOrNull() ?: return@forEach
            slots.filter { it.first == type }.getOrNull(n)?.let { total += price(it.second) }
        }
        return total
    }
}
