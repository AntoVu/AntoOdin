// Feature idea from Chest Tracker by JackFred (LGPL-3.0). Written from scratch for AntoOdin, no Chest Tracker code is used.
package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.features.impl.anto.StorageData.Container
import com.anto.antoodin.features.impl.anto.StorageData.Entry
import com.anto.antoodin.features.impl.anto.StorageData.Source
import com.anto.antoodin.mixin.accessors.AbstractContainerScreenAccessor
import com.anto.antoodin.utils.Humanize
import com.anto.antoodin.utils.Prices
import com.anto.antoodin.utils.Skit
import com.mojang.blaze3d.platform.InputConstants
import com.odtheking.odin.clickgui.settings.impl.BooleanSetting
import com.odtheking.odin.clickgui.settings.impl.ColorSetting
import com.odtheking.odin.clickgui.settings.impl.DropdownSetting
import com.odtheking.odin.clickgui.settings.impl.KeybindSetting
import com.odtheking.odin.clickgui.settings.impl.NumberSetting
import com.odtheking.odin.clickgui.settings.impl.SelectorSetting
import com.odtheking.odin.clickgui.settings.RenderableSetting.Companion.withDependency
import com.odtheking.odin.events.BlockInteractEvent
import com.odtheking.odin.events.GuiEvent
import com.odtheking.odin.events.InputEvent
import com.odtheking.odin.events.RenderExtractEvent
import com.odtheking.odin.events.ScreenCloseEvent
import com.odtheking.odin.events.ScreenEvent
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.events.core.onReceive
import com.odtheking.odin.features.Module
import com.odtheking.odin.utils.Color
import com.odtheking.odin.utils.handlers.schedule
import com.odtheking.odin.utils.loreString
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.noControlCodes
import com.odtheking.odin.utils.render.BoxStyle
import com.odtheking.odin.utils.render.drawStyledBox
import com.odtheking.odin.utils.render.drawTracer
import com.odtheking.odin.utils.skyblock.Island
import com.odtheking.odin.utils.skyblock.LocationUtils
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.ChestType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.level.block.entity.ChestBlockEntity
import com.anto.antoodin.utils.forBlockEntitiesAround
import net.minecraft.world.scores.DisplaySlot

/**
 * Records SkyBlock storage as you open it (island chests, ender chest, backpacks, wardrobe, sacks, vault),
 * then searches it, values it and shows where things are. Reads only what you open; sends nothing on its own.
 */
object StorageTracker : Module(
    name = "Storage Tracker",
    description = "Remembers the items in your island chests and SkyBlock storage. Search them with /ao search.",
    category = Skit.INVENTORY
) {
    private val openKey by KeybindSetting("Open Search", InputConstants.UNKNOWN, desc = "Opens the storage search.")
    private val hoveredKey by KeybindSetting("Search Hovered", InputConstants.UNKNOWN, desc = "In a menu, searches your storage for the item under the mouse.")
    private val ignoreKey by KeybindSetting("Ignore Chest", InputConstants.UNKNOWN, desc = "Ignores (or stops ignoring) the chest you're looking at: search and island value skip it, e.g. a coop member's loot.")

    val columns by NumberSetting("Columns", 12, 9..18, 1, desc = "Item columns in the search window (fewer if the screen is too narrow).")
    val rows by NumberSetting("Rows", 7, 6..12, 1, desc = "Item rows in the search window (fewer if the screen is too short).")

    private val espDropdown by DropdownSetting("Chest ESP", desc = "Boxes around every recorded chest on your island.")
    private val chestEsp by BooleanSetting("Show All Chests", true, desc = "Draws a box around every chest on your island.").withDependency { espDropdown }
    private val espColor by ColorSetting("Chest Color", Color(85, 255, 255, 0.35f), true, desc = "Color of chests whose contents are recorded.").withDependency { espDropdown }
    private val unopenedColor by ColorSetting("Unopened Color", Color(255, 170, 0, 0.35f), true, desc = "Color of chests not opened yet, so not searchable.").withDependency { espDropdown }
    private val ignoredColor by ColorSetting("Ignored Color", Color(255, 85, 85, 0.35f), true, desc = "Color of ignored chests.").withDependency { espDropdown }
    private val espStyle by SelectorSetting("Chest Style", BoxStyle.OUTLINE, desc = "Style of the chest boxes.").withDependency { espDropdown }
    private val depthCheck by BooleanSetting("Depth Check", false, desc = "Disable to see the boxes through walls.").withDependency { espDropdown }

    private val findDropdown by DropdownSetting("Search Highlight", desc = "How a chest picked in the search is shown.")
    private val findColor by ColorSetting("Highlight Color", Color(255, 215, 0, 0.6f), true, desc = "Color of the picked chest.").withDependency { findDropdown }
    private val findSeconds by NumberSetting("Highlight Time", 30, 5..120, 5, desc = "Seconds the picked chest stays highlighted.").withDependency { findDropdown }
    private val tracer by BooleanSetting("Tracer", true, desc = "Draws a line to the picked chest.").withDependency { findDropdown }

    private val enderChestRegex = Regex("^Ender Chest(?: \\((\\d+)/\\d+\\))?$")
    private val backpackRegex = Regex("Backpack \\(Slot #(\\d+)\\)")
    private val wardrobeRegex = Regex("\\((\\d+)/\\d+\\) (Armor|Equipment) Sets")
    // "Potion Bag", or paged "(2/3) Pets"
    private val bagRegex = Regex("^(?:\\((\\d+)/\\d+\\) )?(${StorageData.Source.entries.mapNotNull { s -> s.label.takeIf { s.command != null } }.joinToString("|")})$")
    private val storedRegex = Regex("Stored: ([\\d,]+)/")

    private var lastChest: BlockPos? = null
    private var lastChestAt = 0L
    @Volatile private var loadedContainerId = -1
    private var confirmedContainerId = -1
    private var lastRaw: List<ItemStack> = emptyList()
    private var ticks = 0
    private var worldChests: List<Pair<BlockPos, BlockPos?>> = emptyList()

    private var highlighted: Set<String> = emptySet()
    private var highlightedItem: String? = null
    private var markedSlots: Set<Int> = emptySet()
    private var highlightUntil = 0L

    init {
        // Any other block clears it, so a later menu isn't mistaken for this chest
        on<BlockInteractEvent> {
            lastChest = pos.takeIf { mc.level?.getBlockState(it)?.let(::isChest) == true }
            lastChestAt = System.currentTimeMillis()
        }

        // Set on the netty thread; the menu is read a tick later, once the main thread has applied the contents
        onReceive<ClientboundContainerSetContentPacket> { loadedContainerId = containerId() }

        on<TickEvent.End> {
            if (mc.hasSingleplayerServer()) StorageData.useProfile("singleplayer") else StorageData.loadLastProfile()
            val screen = mc.gui.screen() as? AbstractContainerScreen<*>
            screen?.let(::capture)
            markedSlots = screen?.let(::matchingSlots) ?: emptySet()
            // Saves only if something changed
            if (++ticks % 600 == 0) StorageData.save()
        }

        on<ScreenCloseEvent> {
            // The menu object keeps its slots after closing; canRecord again in case the profile changed meanwhile
            openStorage?.let { s -> (s.menu as? ChestMenu)?.let { if (it.containerId == confirmedContainerId && canRecord()) read(s, it) } }
            openStorage = null
            confirmedContainerId = -1
            checkedMenuId = -1
            lastRaw = emptyList()
            StorageData.save()
        }

        on<InputEvent> {
            if (mc.gui.screen() != null) return@on
            if (key == openKey) open()
            if (key == ignoreKey) toggleLookedAtChest()
        }

        // Under the item, in the menu's own coordinates
        on<GuiEvent.RenderSlot> {
            if (slot.index in markedSlots) guiGraphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, findColor.rgba)
        }

        on<ScreenEvent.KeyPress> {
            val s = screen as? AbstractContainerScreen<*> ?: return@on
            if (InputConstants.getKey(input) != hoveredKey) return@on
            val stack = (s as AbstractContainerScreenAccessor).hoveredSlot?.item?.takeIf { !it.isEmpty } ?: return@on
            // Not interned: only the search needs it
            val item = StorageData.Item(stack.copyWithCount(1))
            open(searchName(item), item.key)
            cancel()
        }

        // Block entities have no add event, so rescan the loaded chunks once a second
        on<TickEvent.End> {
            if (ticks % 20 != 0) return@on
            ownIsland = LocationUtils.isCurrentArea(Island.PrivateIsland) && (mc.hasSingleplayerServer() || !isGuest())
            worldChests = if (chestEsp && ownIsland) scanChests() else emptyList()
            if (ownIsland) dropBrokenChests()
        }

        on<RenderExtractEvent> {
            if (!ownIsland) return@on
            val now = System.currentTimeMillis()
            val recorded = recordedChests()
            if (chestEsp) for ((pos, other) in worldChests) {
                val c = recorded[pos]
                if (c != null && c.key in highlighted && now < highlightUntil) continue
                val color = when {
                    StorageData.chestKey(pos) in StorageData.ignored -> ignoredColor
                    c != null -> espColor
                    else -> unopenedColor
                }
                drawStyledBox(chestBox(pos, other), color, espStyle, depthCheck)
            }

            // Picked chests draw even with Show All Chests off
            if (now >= highlightUntil) return@on
            for (key in highlighted) {
                val picked = StorageData.containers[key] ?: continue
                val box = chestBox(picked.pos ?: continue, picked.otherPos)
                drawStyledBox(box, findColor, BoxStyle.FILLED_OUTLINE, false)
                if (tracer) drawTracer(box.center, findColor, false)
            }
        }
    }

    override fun onDisable() {
        StorageData.save()
        super.onDisable()
    }

    /** Alpha is a test server whose changes don't carry over: search works there, but the data is never changed. */
    fun isAlpha() = mc.currentServer?.ip?.contains("alpha.hypixel.net", true) == true

    /** Singleplayer records anything, for testing. */
    private fun canRecord(): Boolean {
        if (isAlpha()) return false
        // Nothing until the profile's file is read, or the load would overwrite it
        return StorageData.profile != null && !StorageData.loading && (LocationUtils.isInSkyblock || mc.hasSingleplayerServer())
    }

    /**
     * On your own island (checked once a second). Someone else's island shares the area name but not your chests,
     * so the ESP, broken-chest cleanup and chest recording are all off there; other storage still records.
     */
    private var ownIsland = false

    private var recorded = emptyMap<BlockPos, Container>()
    private var recordedVersion = -1

    /** Recorded island chests by both halves' positions, rebuilt only when the data changes. */
    private fun recordedChests(): Map<BlockPos, Container> {
        if (recordedVersion == StorageData.version) return recorded
        val map = HashMap<BlockPos, Container>()
        for (c in StorageData.containers.values) {
            if (c.source != Source.ISLAND_CHEST) continue
            map[c.pos ?: continue] = c
            c.otherPos?.let { map[it] = c }
        }
        recorded = map
        recordedVersion = StorageData.version
        return map
    }

    /** A loaded spot that's no longer a chest was broken: forget it (not on alpha, which never changes the data). */
    // Also when it changed shape: one half of a double chest broken (its items dropped), or a single chest made double
    private fun dropBrokenChests() {
        if (isAlpha() || StorageData.loading) return
        val level = mc.level ?: return
        recordedChests().values.toSet().filter { c ->
            val pos = c.pos ?: return@filter false
            if (!level.isLoaded(pos)) return@filter false
            val state = level.getBlockState(pos)
            !isChest(state) || partner(state, pos) != c.otherPos
        }.forEach(StorageData::remove)
    }

    /** Every chest in loaded chunks around you, a double chest once (its lower half, with the partner). */
    private fun scanChests(): List<Pair<BlockPos, BlockPos?>> {
        val found = ArrayList<Pair<BlockPos, BlockPos?>>()
        forBlockEntitiesAround(mc.options.renderDistance().get()) { be ->
            if (be !is ChestBlockEntity) return@forBlockEntitiesAround
            val pos = be.blockPos
            val other = partner(be.blockState, pos)
            if (other == null || pos < other) found += pos to other
        }
        return found
    }

    private fun partner(state: BlockState, pos: BlockPos): BlockPos? =
        if (!isChest(state) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) null
        else pos.relative(ChestBlock.getConnectedDirection(state))

    private fun chestBox(pos: BlockPos, otherPos: BlockPos?): AABB {
        val other = otherPos ?: pos
        return AABB(
            minOf(pos.x, other.x) + 1 / 16.0, minOf(pos.y, other.y).toDouble(), minOf(pos.z, other.z) + 1 / 16.0,
            maxOf(pos.x, other.x) + 15 / 16.0, maxOf(pos.y, other.y) + 14 / 16.0, maxOf(pos.z, other.z) + 15 / 16.0
        )
    }

    private fun isChest(state: BlockState) = state.`is`(Blocks.CHEST) || state.`is`(Blocks.TRAPPED_CHEST)

    // Whether the open menu is storage, decided once when it opens: any other menu (terminals, shops, ...) is never read
    private var checkedMenuId = -1
    private var storageMenu = false
    /** The island chest the open menu belongs to, fixed when it opens, so later changes still record however long it stays open. */
    private var menuChest: BlockPos? = null

    private fun isStorageMenu(title: String, size: Int): Boolean {
        // An island chest: one you just clicked, on your island, with a chest-sized menu (captureChest checks the rest)
        menuChest = lastChest?.takeIf {
            (size == 27 || size == 54) && System.currentTimeMillis() - lastChestAt <= 3000 && LocationUtils.isCurrentArea(Island.PrivateIsland)
        }
        return menuChest != null || enderChestRegex.containsMatchIn(title) || backpackRegex.containsMatchIn(title) ||
            wardrobeRegex.containsMatchIn(title) || bagRegex.containsMatchIn(title) || title == "Personal Vault" ||
            title.endsWith(" Sack") && title != "Sack of Sacks"
    }

    private fun capture(screen: AbstractContainerScreen<*>) {
        val menu = screen.menu as? ChestMenu ?: return
        if (menu.containerId != checkedMenuId) {
            checkedMenuId = menu.containerId
            storageMenu = isStorageMenu(screen.title.string.noControlCodes, menu.rowCount * 9)
        }
        if (!storageMenu || !canRecord()) return
        // Wait one tick after the contents packet so the slots are filled
        if (loadedContainerId != menu.containerId) return
        if (confirmedContainerId != menu.containerId) {
            confirmedContainerId = menu.containerId
            return
        }
        openStorage = screen
        read(screen, menu)
    }

    /** The open storage menu once its contents are in, read one last time on close (a click and close within one tick). */
    private var openStorage: AbstractContainerScreen<*>? = null

    private fun read(screen: AbstractContainerScreen<*>, menu: ChestMenu) {
        val slots = menu.slots.filter { it.container !is Inventory }
        val raw = slots.map { it.item }
        if (raw.size == lastRaw.size && raw.indices.all { ItemStack.matches(raw[it], lastRaw[it]) }) return
        lastRaw = raw.map { it.copy() }

        val title = screen.title.string.noControlCodes
        val now = System.currentTimeMillis()
        fun entries(stacks: List<ItemStack>) = stacks.filter(::keep).map { Entry(StorageData.intern(it), it.count) }

        enderChestRegex.find(title)?.let {
            StorageData.put(Container(Source.ENDER_CHEST, it.groupValues[1].toIntOrNull() ?: 1, null, null, null, entries(raw), now))
            return
        }
        backpackRegex.find(title)?.let {
            StorageData.put(Container(Source.BACKPACK, it.groupValues[1].toInt(), null, null, null, entries(raw), now))
            return
        }
        wardrobeRegex.find(title)?.let {
            val page = it.groupValues[1].toInt()
            val source = if (it.groupValues[2] == "Armor") Source.WARDROBE else Source.EQUIPMENT
            // Rows 0-3 hold the sets, one column per set
            for (column in 0 until 9) {
                val set = (0 until 4).mapNotNull { row -> raw.getOrNull(row * 9 + column) }
                StorageData.put(Container(source, (page - 1) * 9 + column + 1, null, null, null, entries(set), now))
            }
            return
        }
        bagRegex.find(title)?.let { m ->
            val source = Source.entries.first { it.command != null && it.label == m.groupValues[2] }
            StorageData.put(Container(source, m.groupValues[1].toIntOrNull() ?: 0, null, null, null, entries(raw), now))
            return
        }
        if (title == "Personal Vault") {
            StorageData.put(Container(Source.VAULT, 0, null, null, null, entries(raw), now))
            return
        }
        if (title.endsWith(" Sack") && title != "Sack of Sacks") {
            // Sack menus show one display item per type; the amount is in its lore
            val sack = raw.mapNotNull { stack ->
                val stored = stack.loreString.firstNotNullOfOrNull { storedRegex.find(it.noControlCodes) }
                    ?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                Entry(StorageData.intern(stack), stored)
            }
            StorageData.put(Container(Source.SACK, 0, title, null, null, sack, now))
            return
        }
        captureChest(raw, now)
    }

    private fun captureChest(raw: List<ItemStack>, now: Long) {
        if (!LocationUtils.isCurrentArea(Island.PrivateIsland)) return
        // Visiting another island turns the sidebar title into "SKYBLOCK GUEST"; never record those chests
        if (!mc.hasSingleplayerServer() && isGuest()) return
        val pos = menuChest ?: return
        val state = mc.level?.getBlockState(pos)?.takeIf(::isChest) ?: return
        val other = partner(state, pos)
        // Keyed by the lower of the two halves, so either half finds the same entry
        val key = if (other != null && other < pos) other else pos
        val partner = if (other == null) null else if (key == pos) other else pos
        // A real chest menu is exactly the chest's size; anything else is a Hypixel menu opened after it
        if (raw.size != if (other == null) 27 else 54) return
        StorageData.put(Container(Source.ISLAND_CHEST, 0, null, key, partner, raw.filter(::keep).map { Entry(StorageData.intern(it), it.count) }, now))
    }

    /** Ignore key: the chest under the crosshair on your island, opened or not. */
    private fun toggleLookedAtChest() {
        val hit = mc.hitResult as? BlockHitResult ?: return
        if (hit.type != HitResult.Type.BLOCK || !ownIsland) return
        val state = mc.level?.getBlockState(hit.blockPos)?.takeIf(::isChest) ?: return
        val other = partner(state, hit.blockPos)
        val pos = if (other != null && other < hit.blockPos) other else hit.blockPos
        val now = StorageData.toggleIgnored(StorageData.chestKey(pos))
        StorageData.save()
        modMessage(if (now) "§cIgnoring this chest§7: search and island value skip it." else "§aNo longer ignoring this chest.")
    }

    private fun isGuest(): Boolean {
        val scoreboard = mc.level?.scoreboard ?: return false
        return scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR)?.displayName?.string?.contains("GUEST") == true
    }

    /** Slots in the open menu (not your inventory) holding the searched item, while the highlight lasts. */
    private var markedFrom: List<ItemStack> = emptyList()
    private var markedKey: String? = null

    private fun matchingSlots(screen: AbstractContainerScreen<*>): Set<Int> {
        val key = highlightedItem ?: return emptySet()
        if (System.currentTimeMillis() >= highlightUntil) return emptySet()
        val slots = screen.menu.slots.filter { it.container !is Inventory }
        // Slots keep the same stack object until it changes, so this skips the work on quiet ticks
        if (key == markedKey && slots.size == markedFrom.size && slots.indices.all { slots[it].item === markedFrom[it] }) return markedSlots
        markedKey = key
        markedFrom = slots.map { it.item }
        return slots.filter { !it.item.isEmpty && itemKey(it.item) == key }.mapTo(HashSet()) { it.index }
    }

    // Same grouping key as Entry.key, without building an Entry for every slot every tick
    private fun itemKey(stack: ItemStack) = Prices.skyblockId(stack).ifEmpty { Prices.idByName(stack.hoverName.string) ?: stack.hoverName.string.noControlCodes }

    private fun keep(stack: ItemStack): Boolean {
        if (stack.isEmpty) return false
        if (mc.hasSingleplayerServer()) return stack.hoverName.string.isNotBlank()
        return StorageData.isSkyblockItem(stack)
    }

    /** Readable text for the search box: the enchant for books, the pet without its level. */
    private fun searchName(item: StorageData.Item): String = when {
        item.id.startsWith("ENCHANTMENT_") -> item.stack.loreString.firstOrNull()?.noControlCodes?.trim() ?: item.name
        item.id.startsWith("PET-") -> item.name.replace(Regex("^\\[Lvl \\d+] "), "")
        else -> item.name
    }

    fun open(text: String = "", exactKey: String? = null) {
        StorageData.loadLastProfile()
        Prices.refresh()
        // Esc goes back to the screen it was opened from, except a container (the menu is closed by then)
        // and chat (/ao search runs from it; going back would reopen chat with the command in it)
        val previous = mc.gui.screen()?.takeIf { it !is AbstractContainerScreen<*> && it !is ChatScreen }
        schedule(1) { mc.gui.setScreen(StorageScreen(previous, text, exactKey)) }
    }

    /** Highlights [chests] (island chests) in the world, and [itemKey] inside menus, then closes the search. */
    fun highlight(chests: List<Container>, itemKey: String?) {
        highlighted = chests.mapTo(HashSet()) { it.key }
        highlightedItem = itemKey
        highlightUntil = System.currentTimeMillis() + findSeconds * 1000L
        mc.gui.setScreen(null)
        if (!ownIsland) modMessage("§eOn your island: §7" + chests.joinToString(" | ") { it.where() })
        else modMessage("§eHighlighted ${chests.size} chest${if (chests.size == 1) "" else "s"}.")
    }

    /** Takes you to [c]: highlights an island chest, or runs the command that opens its menu. */
    fun goTo(c: Container, itemKey: String?) {
        // The item is marked in whichever menu opens next, for the highlight time
        highlightedItem = itemKey
        highlighted = emptySet()
        highlightUntil = System.currentTimeMillis() + findSeconds * 1000L
        val command = when (c.source) {
            Source.ISLAND_CHEST -> return highlight(listOf(c), itemKey)
            Source.ENDER_CHEST -> "enderchest ${c.page}"
            Source.BACKPACK -> "backpack ${c.page}"
            Source.WARDROBE -> "wardrobe ${(c.page - 1) / 9 + 1}"
            // Hypixel currently opens page 1 for any number; kept in case that gets fixed
            Source.EQUIPMENT -> "equipment ${(c.page - 1) / 9 + 1}"
            Source.SACK -> "sacks"
            Source.VAULT -> { modMessage("§e${c.where()}"); null }
            else -> c.source.command
        }
        mc.gui.setScreen(null)
        if (command != null) Humanize.later(120, 80) { mc.player?.connection?.sendCommand(command) }
    }
}
