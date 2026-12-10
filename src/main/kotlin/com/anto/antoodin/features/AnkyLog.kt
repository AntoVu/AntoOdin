package com.anto.antoodin.features

import com.anto.antoodin.features.impl.anto.AnkyTimer
import com.anto.antoodin.utils.ServerTicks
import com.odtheking.odin.OdinMod
import com.odtheking.odin.OdinMod.mc
import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on
import com.odtheking.odin.events.core.onReceive
import com.odtheking.odin.utils.itemId
import com.odtheking.odin.utils.modMessage
import com.odtheking.odin.utils.noControlCodes
import net.minecraft.network.chat.Component
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import com.odtheking.odin.events.PacketEvent
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket
import net.minecraft.network.protocol.game.ClientboundSetTimePacket
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket
import net.minecraft.world.InteractionResult
import java.io.File
import java.io.PrintWriter
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicIntegerArray
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Debug tool (/ao dev ankylog [mark]) for finding the Ankylosaurus pet's stat tick outside Kuudra.
 * Writes a tab-separated log of server ticks (Odin's ping-based count) next to everything that could give the
 * tick away: action bar changes (defense, health, mana), health packets, the server's game time, chat lines
 * (pet summons, Kuudra's fuel phase end), the held item, damage splashes and your own attacks. Packets are logged on the netty thread, in the same
 * order as the ping packets, so their tick numbers are exact.
 */
object AnkyLog {
    private val dir = File(OdinMod.configFile, "addons/anky-logs")
    private var file = dir

    @Volatile private var out: PrintWriter? = null
    @Volatile private var startTick = 0L
    private val tick get() = ServerTicks.count - startTick
    private var lastPredicted: Int? = null
    @Volatile private var lastActionBar = ""
    private var lastHeld = ""

    // Packet type -> how many arrived at each tick % 20, to find one the server sends on its stat update tick
    private val histogram = ConcurrentHashMap<String, AtomicIntegerArray>()

    init {
        on<PacketEvent.Receive> {
            if (out == null) return@on
            val self = mc.player?.id
            val name = packet.javaClass.simpleName + when (val p = packet) {
                is ClientboundSetEntityDataPacket -> if (p.id == self) ":self" else ""
                is ClientboundUpdateAttributesPacket -> if (p.entityId == self) ":self" else ""
                else -> ""
            }
            histogram.getOrPut(name) { AtomicIntegerArray(20) }.incrementAndGet((tick % 20).toInt())
            if (name.endsWith(":self") || packet is ClientboundPlayerAbilitiesPacket) log("packet", name)
        }

        onReceive<ClientboundSetTimePacket> { log("time", "gameTime=$gameTime mod20=${gameTime % 20} mod21=${gameTime % 21}") }

        onReceive<ClientboundSetHealthPacket> { log("healthPacket", "%.1f".format(health)) }

        onReceive<ClientboundSetActionBarTextPacket> { actionBar(text) }

        onReceive<ClientboundSystemChatPacket> { if (overlay) actionBar(content) else log("chat", content.string.noControlCodes) }

        // Damage splashes are name tags with digits and no letters ("✧12,345✧"); the tick is when the server dealt the hit
        onReceive<ClientboundSetEntityDataPacket> {
            if (out == null) return@onReceive
            for (value in packedItems) {
                val name = ((value.value as? Optional<*>)?.orElse(null) as? Component)?.string?.noControlCodes ?: continue
                if (name.any { it.isDigit() } && name.none { it.isLetter() }) log("damage", name.filter { it.isDigit() || it == ',' })
            }
        }

        // Main thread, sent with the next movement packet: the server applies it on its next tick
        AttackEntityCallback.EVENT.register { _, _, _, entity, _ ->
            if (out != null) log("attack", entity.name.string.noControlCodes)
            InteractionResult.PASS
        }

        // Main thread: the tick is the last one counted on the netty thread, so it can be one late
        on<TickEvent.End> {
            if (out == null) return@on
            val held = mc.player?.mainHandItem?.let { it.itemId.ifEmpty { it.item.toString() } }.orEmpty()
            if (held != lastHeld) log("held", held)
            lastHeld = held
            // Anky Timer's predicted stat update, as tick % 20 in this log, to check against the damage drops
            val predicted = AnkyTimer.updatePhase()?.let { ((it - startTick) % 20 + 20).toInt() % 20 }
            if (predicted != lastPredicted) log("predictedUpdate", "tick%20=$predicted")
            lastPredicted = predicted
        }
    }

    // Hypixel resends the action bar constantly, so only changes are logged
    private fun actionBar(text: Component) {
        val line = text.string.noControlCodes
        if (line == lastActionBar) return
        lastActionBar = line
        log("actionBar", line)
    }

    fun command(arg: String?) {
        if (arg == "mark") return log("MARK", "").also { modMessage("Anky log: marked at tick $tick.") }
        val current = out
        if (current != null) {
            synchronized(this) {
                histogram.toSortedMap().forEach { (name, counts) ->
                    current.println("$tick\t0\thistogram\t$name\t" + (0 until 20).joinToString("\t") { counts[it].toString() })
                }
                out = null
                current.close()
            }
            return modMessage("Anky log §coff§r. Saved to ${file.path}")
        }
        // One file per run, so a new run never overwrites the last one
        dir.mkdirs()
        file = File(dir, "anky-${SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(Date())}.tsv")
        startTick = ServerTicks.count
        lastPredicted = null
        lastActionBar = ""
        lastHeld = ""
        histogram.clear()
        out = PrintWriter(file.bufferedWriter())
        log("start", "tick\tms\tevent\tdetail")
        modMessage("Anky log §aon§r. §7/ao dev ankylog mark§r adds a marker, run it again to stop.")
    }

    private fun log(event: String, detail: String) {
        val writer = out ?: return
        synchronized(this) { writer.println("$tick\t${System.currentTimeMillis()}\t$event\t${detail.replace("\n", " / ")}") }
    }
}
