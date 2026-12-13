// Feature idea from Chest Tracker by JackFred (LGPL-3.0). Written from scratch for AntoOdin, no Chest Tracker code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.utils.Prices
import com.odtheking.odin.OdinMod
import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.events.MessageEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.utils.customData
import com.odtheking.odin.utils.itemUUID
import com.odtheking.odin.utils.loreString
import com.odtheking.odin.utils.noControlCodes
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.minecraft.core.BlockPos
import net.minecraft.core.RegistryAccess
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.NbtOps
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.world.item.ItemStack
import java.io.File
import java.util.IdentityHashMap
import kotlin.jvm.optionals.getOrNull

/**
 * Recorded SkyBlock storage for one profile, saved as gzipped NBT per profile id.
 * Identical items (stacks of the same material) are stored once and shared, in memory and on disk.
 */
object StorageData {
    // Declared in the filter panel's order. Saved by name, so reordering is safe.
    // Those with a command are matched by title alone, "Name" or "(N/M) Name"; the command opens them.
    enum class Source(val label: String, val command: String?) {
        ISLAND_CHEST("Island Chest"), BACKPACK("Backpack"), ENDER_CHEST("Ender Chest"), WARDROBE("Wardrobe"),
        EQUIPMENT("Equipment"), PETS("Pets", "pets"), ACCESSORY_BAG("Accessory Bag", "accessorybag"), SACK("Sack"),
        SACK_OF_SACKS("Sack of Sacks", "sacks"), VAULT("Personal Vault"), POTION_BAG("Potion Bag", "potionbag"),
        TIME_POCKET("Time Pocket", "timepocket");

        constructor(label: String) : this(label, null)
    }

    /** Item type filter, from the last word of the lore's rarity line ("LEGENDARY DUNGEON CHESTPLATE"). */
    enum class Category(val label: String, vararg val types: String) {
        WEAPON("Weapons", "SWORD", "LONGSWORD", "BOW", "WAND", "WEAPON"),
        ARMOR("Armor", "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS"),
        EQUIPMENT("Equipment", "NECKLACE", "CLOAK", "BELT", "GLOVES", "BRACELET"),
        // By id (PET-TYPE-TIER), not lore
        PET("Pets"),
        TOOL("Tools", "PICKAXE", "DRILL", "AXE", "HOE", "SHOVEL", "SHEARS", "ROD", "GAUNTLET"),
        ACCESSORY("Accessories", "ACCESSORY", "HATCESSORY"),
        MISC("Misc");

        companion object {
            fun of(type: String) = entries.firstOrNull { type in it.types } ?: MISC
        }
    }

    private val PER_COPY = listOf("uuid", "timestamp", "originTag")

    // "a LEGENDARY DUNGEON CHESTPLATE a" (the a's are a recombobulator's obfuscated marks)
    private val rarityRegex = Regex("^(?:a )?(?:VERY SPECIAL|COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|ADMIN)(?: DUNGEON)?(?: (.+?))?(?: a)?$")

    /** One distinct item (count 1), shared by every container that holds it. Its text is worked out once. */
    class Item(val stack: ItemStack) {
        val id: String = Prices.skyblockId(stack).ifEmpty { Prices.idByName(stack.hoverName.string) ?: "" }
        val name: String = stack.hoverName.string.noControlCodes
        val searchText: String = (listOf(name, id) + stack.loreString).joinToString("\n") { it.noControlCodes }.lowercase()
        /** Grouping key: the SkyBlock id, or the name for id-less items. */
        val key: String = id.ifEmpty { name }
        /**
         * Grid cell key. Unique items (they carry a uuid) group by everything applied to them (enchants, reforge, stars,
         * gems, attributes ...), so identical copies stack and differently modified ones don't. The uuid, drop time and
         * origin differ per copy and are left out.
         */
        val cellKey: String = if (stack.itemUUID.isEmpty()) key
            else "$key:" + stack.customData.copy().apply { PER_COPY.forEach(::remove) }.hashCode()
        private val type: String = stack.loreString.asReversed()
            .firstNotNullOfOrNull { rarityRegex.find(it.noControlCodes.trim())?.groupValues?.get(1) }.orEmpty().substringAfterLast(' ')
        val category = if (id.startsWith("PET-")) Category.PET else Category.of(type)
        /** Helmet 0 to boots 3, -1 if not armor. Read from the type, so odd names (Tuxedo "Jacket") still sort. */
        val piece = Category.ARMOR.types.indexOf(type)
        /** Armor set: the id without its last word (ELEGANT_TUXEDO_CHESTPLATE, MASTIFF_CROWN). */
        val set: String = if (piece >= 0) id.substringBeforeLast('_') else key
        /** Lore ends with "* Soulbound *" or "* Co-op Soulbound *". */
        val soulbound = "soulbound *" in searchText

        private var estimate = 0.0
        private var estimatedAt = -1
        /** Price with everything applied to it ([StorageValue]), worked out once per price refresh. Main thread. */
        fun estimated(): Double {
            if (estimatedAt != Prices.version) {
                estimate = StorageValue.of(this)
                estimatedAt = Prices.version
            }
            return estimate
        }
    }

    /** An item and how many of it a container holds (sack counts go past what ItemStack can hold). */
    class Entry(val item: Item, val count: Int) {
        val stack get() = item.stack
        val id get() = item.id
        val name get() = item.name
        val searchText get() = item.searchText
        val key get() = item.key
        val cellKey get() = item.cellKey
    }

    /** [page] is the ender chest page, backpack slot, wardrobe set; [label] names a sack. [otherPos] is a double chest's partner. */
    class Container(
        val source: Source, val page: Int, val label: String?, val pos: BlockPos?, val otherPos: BlockPos?,
        val entries: List<Entry>, val seenAt: Long
    ) {
        val key: String = "$source:$page:${label.orEmpty()}:${pos?.asLong() ?: 0}"

        fun where(): String = when (source) {
            Source.ISLAND_CHEST -> "Chest at ${pos?.x}, ${pos?.y}, ${pos?.z}"
            Source.ENDER_CHEST -> "Ender Chest page $page"
            Source.BACKPACK -> "Backpack $page"
            Source.WARDROBE -> "Wardrobe set $page"
            Source.EQUIPMENT -> "Equipment set $page"
            Source.SACK -> label ?: "Sack"
            Source.VAULT -> "Personal Vault"
            else -> if (page > 0) "${source.label} page $page" else source.label
        }
    }

    private val profileRegex = Regex("Profile ID: ([0-9a-f-]{36})")

    // Subscribed globally (AntoOdin.kt): Hypixel sends the Profile ID once per join, maybe before the module is turned on
    init {
        on<MessageEvent.Chat> { profileRegex.find(message)?.let { useProfile(it.groupValues[1]) } }
    }

    private val dir = File(OdinMod.configFile, "addons/antoodin-storage")
    private val lastProfileFile = File(dir, "last-profile.txt")
    private val fileLock = Mutex()

    var profile: String? = null
        private set
    /** Main thread only. Replaced whole on load, edited in place by put/remove. */
    val containers = LinkedHashMap<String, Container>()
    /** True while a profile's file is being read; nothing is recorded until it's in. */
    @Volatile var loading = false
        private set
    /** Bumped on every change, so readers can cache what they derive from [containers]. */
    var version = 0
        private set
    private var dirty = false
    /** Keys of containers left out of search and value (e.g. a coop member's chests). Main thread only. */
    val ignored = HashSet<String>()
    /** Item keys counted as worth nothing (e.g. glitched items priced far too high). Main thread only. */
    val ignoredItems = HashSet<String>()

    // Distinct items seen this profile, by component hash. Main thread only.
    private val pool = HashMap<Int, MutableList<Item>>()

    /** The shared [Item] for [stack] (any count), creating it the first time. */
    fun intern(stack: ItemStack): Item = intern(pool, stack)

    private fun intern(pool: HashMap<Int, MutableList<Item>>, stack: ItemStack): Item {
        val bucket = pool.getOrPut(ItemStack.hashItemAndComponents(stack)) { ArrayList(1) }
        bucket.firstOrNull { ItemStack.isSameItemSameComponents(it.stack, stack) }?.let { return it }
        return Item(stack.copyWithCount(1)).also(bucket::add)
    }

    /** Switches to [id]'s data; a no-op if it's already loaded. Items need the registries, so only in a world. */
    fun useProfile(id: String) {
        if (id == profile) return
        val registries = mc.level?.registryAccess() ?: return
        save()
        profile = id
        containers.clear()
        ignored.clear()
        ignoredItems.clear()
        pool.clear()
        version++
        load(id, registries)
        if (!id.startsWith("singleplayer")) runCatching { dir.mkdirs(); lastProfileFile.writeText(id) }
    }

    /** The last SkyBlock profile, so the search works before Hypixel sends this session's Profile ID. */
    fun loadLastProfile() {
        if (profile != null) return
        lastProfileFile.takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotEmpty() }?.let(::useProfile)
    }

    /** Stores (or replaces) a container; its time becomes "last seen". */
    fun put(container: Container) {
        containers[container.key] = container
        changed()
    }

    fun remove(container: Container) {
        ignored.remove(container.key)
        if (containers.remove(container.key) != null) changed()
    }

    /** Flips whether [key] (a container key, or [chestKey] for a chest not opened yet) is ignored; true if it now is. */
    fun toggleIgnored(key: String): Boolean {
        val now = ignored.add(key) || !ignored.remove(key)
        changed()
        return now
    }

    fun toggleIgnoredItem(key: String) {
        if (!ignoredItems.remove(key)) ignoredItems.add(key)
        changed()
    }

    /** The key an island chest's container has (or will have once opened), from its lower half. */
    fun chestKey(pos: BlockPos) = "${Source.ISLAND_CHEST}:0::${pos.asLong()}"

    fun clear() {
        containers.clear()
        ignored.clear()
        ignoredItems.clear()
        pool.clear()
        changed()
        save()
    }

    private fun changed() {
        dirty = true
        version++
    }

    // Insta-sell: top bazaar buy order, else lowest BIN, else NPC price
    fun unitPrice(id: String): Double =
        Prices.bazaar(id)?.buy?.takeIf { it > 0 } ?: Prices.lowestBin(id) ?: Prices.npcSell(id) ?: 0.0

    /** Search window toggles: value items with what's applied to them, and leave soulbound items out. */
    var estimate = false
    var excludeSoulbound = false

    fun value(entry: Entry): Double = when {
        entry.id.isEmpty() || excludeSoulbound && entry.item.soulbound || entry.cellKey in ignoredItems -> 0.0
        // Upgrades can't be applied to stackable items, so on a stack they're a glitch (recombobulated arrows)
        estimate && entry.count == 1 -> entry.item.estimated()
        else -> unitPrice(entry.id) * entry.count
    }

    private var totals = emptyMap<Source, Double>()
    private var totalsKey: Any? = null

    /** Value per source, cached until the data, the prices or a toggle change. */
    fun value(source: Source): Double {
        val key = listOf(version, Prices.version, estimate, excludeSoulbound)
        if (totalsKey != key) {
            totals = containers.values.filter { it.key !in ignored }.groupBy { it.source }.mapValues { (_, list) -> list.sumOf { c -> c.entries.sumOf(::value) } }
            totalsKey = key
        }
        return totals[source] ?: 0.0
    }

    /**
     * Only when something changed. The main thread just takes a snapshot (containers and their entry
     * lists are never edited after creation); encoding, compression and writing happen in the background.
     */
    fun save() {
        val id = profile ?: return
        if (!dirty || loading) return
        val registries = mc.level?.registryAccess() ?: return
        dirty = false
        val snapshot = containers.values.toList()
        val skipped = ignored.toList()
        val skippedItems = ignoredItems.toList()
        val file = File(dir, "$id.nbt.gz")
        OdinMod.scope.launch {
            fileLock.withLock {
                runCatching { dir.mkdirs(); NbtIo.writeCompressed(encode(snapshot, skipped, skippedItems, registries), file.toPath()) }
                    .onFailure { OdinMod.logger.error("AntoOdin: couldn't save storage data", it) }
            }
        }
    }

    // Format: "items" holds each distinct item once; a container lists indices into it plus counts
    private fun encode(snapshot: List<Container>, skipped: List<String>, skippedItems: List<String>, registries: RegistryAccess): CompoundTag {
        val ops = registries.createSerializationContext(NbtOps.INSTANCE)
        val index = IdentityHashMap<Item, Int>()
        val items = ListTag()
        val list = ListTag()
        for (c in snapshot) {
            val slots = IntArray(c.entries.size)
            c.entries.forEachIndexed { i, e ->
                slots[i] = index.getOrPut(e.item) {
                    items.add(ItemStack.CODEC.encodeStart(ops, e.stack).result().getOrNull() ?: CompoundTag())
                    items.size - 1
                }
            }
            val tag = CompoundTag()
            tag.putString("source", c.source.name)
            tag.putInt("page", c.page)
            c.label?.let { tag.putString("label", it) }
            c.pos?.let { tag.putLong("pos", it.asLong()) }
            c.otherPos?.let { tag.putLong("otherPos", it.asLong()) }
            tag.putLong("seenAt", c.seenAt)
            tag.putIntArray("slots", slots)
            tag.putIntArray("counts", IntArray(c.entries.size) { c.entries[it].count })
            list.add(tag)
        }
        return CompoundTag().apply {
            putInt("format", 2)
            put("items", items)
            put("containers", list)
            put("ignored", ListTag().apply { skipped.forEach { add(StringTag.valueOf(it)) } })
            put("ignoredItems", ListTag().apply { skippedItems.forEach { add(StringTag.valueOf(it)) } })
        }
    }

    /** Reads and decodes in the background, then swaps the result in on the main thread if the profile is still current. */
    private fun load(id: String, registries: RegistryAccess) {
        val file = File(dir, "$id.nbt.gz")
        if (!file.exists()) return
        loading = true
        OdinMod.scope.launch {
            val loadedPool = HashMap<Int, MutableList<Item>>()
            val loaded = fileLock.withLock {
                runCatching {
                    val root = NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap())
                    fun strings(key: String) = root.getListOrEmpty(key).mapNotNull { it.asString().getOrNull() }
                    Triple(decode(root, registries, loadedPool), strings("ignored"), strings("ignoredItems"))
                }.onFailure { OdinMod.logger.error("AntoOdin: couldn't read storage data", it) }.getOrNull()
            }
            mc.execute {
                if (profile != id) return@execute
                loading = false
                val (list, skipped, skippedItems) = loaded ?: return@execute
                containers.clear()
                list.forEach { containers[it.key] = it }
                ignored.clear()
                ignored.addAll(skipped)
                ignoredItems.clear()
                ignoredItems.addAll(skippedItems)
                // Items opened from now on share the loaded ones
                pool.clear()
                pool.putAll(loadedPool)
                version++
            }
        }
    }

    private fun decode(root: CompoundTag, registries: RegistryAccess, pool: HashMap<Int, MutableList<Item>>): List<Container> {
        val ops = registries.createSerializationContext(NbtOps.INSTANCE)
        fun parse(tag: Tag?) = tag?.let { ItemStack.CODEC.parse(ops, it).result().getOrNull() }
        // Shared items: each decoded once
        val items = root.getListOrEmpty("items").map { tag -> parse(tag)?.let { intern(pool, it) } }
        val result = ArrayList<Container>()
        for (raw in root.getListOrEmpty("containers")) {
            val tag = raw as? CompoundTag ?: continue
            val source = runCatching { Source.valueOf(tag.getStringOr("source", "")) }.getOrNull() ?: continue
            val entries = if (root.getIntOr("format", 1) >= 2) {
                val slots = tag.getIntArray("slots").getOrNull() ?: IntArray(0)
                val counts = tag.getIntArray("counts").getOrNull() ?: IntArray(0)
                slots.indices.mapNotNull { i -> items.getOrNull(slots[i])?.let { Entry(it, counts.getOrElse(i) { 1 }) } }
            } else {
                // Format 1 (first test builds): every stack inline
                tag.getListOrEmpty("items").mapNotNull { item ->
                    val itemTag = item as? CompoundTag ?: return@mapNotNull null
                    parse(itemTag.get("stack"))?.let { Entry(intern(pool, it), itemTag.getIntOr("count", 1)) }
                }
            }
            result += Container(
                source, tag.getIntOr("page", 0), tag.getString("label").getOrNull(),
                tag.getLong("pos").getOrNull()?.let(BlockPos::of), tag.getLong("otherPos").getOrNull()?.let(BlockPos::of),
                entries, tag.getLongOr("seenAt", 0L)
            )
        }
        return result
    }

    /** True if [stack] is a real SkyBlock item rather than a menu button or filler pane. */
    fun isSkyblockItem(stack: ItemStack) = !stack.isEmpty && stack.customData.getString("id").getOrNull()?.isNotEmpty() == true
}
