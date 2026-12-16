package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.utils.Skit
import com.anto.antoodin.features.MergedModule
import com.anto.antoodin.features.impl.fixes.DisconnectFix
import com.anto.antoodin.features.impl.fixes.DoorFix
import com.anto.antoodin.features.impl.fixes.DoubleUseFix
import com.anto.antoodin.features.impl.fixes.ItemCountFix
import com.anto.antoodin.features.impl.fixes.ModHider
import com.anto.antoodin.features.impl.noamm.CameraTweaks
import com.anto.antoodin.features.impl.noamm.FreezeDisplay
import com.anto.antoodin.features.impl.noamm.IHateDoors
import com.anto.antoodin.features.impl.noamm.LeapCounter
import com.anto.antoodin.features.impl.noamm.LeapMenuExtras
import com.anto.antoodin.features.impl.noamm.MonoAudio
import com.anto.antoodin.features.impl.noamm.RelicSpawnTimer
import com.anto.antoodin.features.impl.noamm.SoundManager
import com.anto.antoodin.features.impl.noamm.TimeChanger
import com.anto.antoodin.features.impl.odinclient.AutoGFS
import com.anto.antoodin.features.impl.odinclient.CameraHelper
import com.anto.antoodin.features.impl.odinclient.EscrowFix
import com.anto.antoodin.features.impl.odinclient.FuckDiorite

// Modules made of several former modules (see MergedModule). The features keep their own files and credits.

object Fixes : MergedModule("Fixes", "Fixes for vanilla, Hypixel and mod bugs.", Skit.GENERAL) {
    init {
        feature { DoubleUseFix }
        feature { DisconnectFix }
        feature { ItemCountFix }
        feature { DoorFix }
        feature { ModHider }
        feature { EscrowFix }
    }
}

object Sounds : MergedModule("Sounds", "Mono audio, ability cooldown and Demonlord ghast mutes, quieter blaze fireballs, dungeon sound tweaks and per-sound volumes (/ao sounds).", Skit.GENERAL) {
    init {
        feature { MonoAudio }
        val misc = group("Misc", "Other sound mutes.")
        feature(misc) { MuteAbilityCooldown }
        feature(misc) { MuteDemonlordGhast }
        feature(misc) { QuieterBlazeFireballs }
        val dungeon = group("Dungeon Sounds", "Sound tweaks for dungeons.")
        feature(dungeon) { MuteMagicFind }
        feature(dungeon) { QuietIceFill }
        feature(alwaysOn = true) { SoundManager }
    }
}

object AutoGfs : MergedModule("Auto GFS", "Refills items from your sacks automatically.", Skit.SKYBLOCK) {
    init {
        feature { PearlRefill }
        feature { AutoGFS }
        feature { KuudraAutoGFS }
    }
}

object Relics : MergedModule("Relics", "M7 relic helpers.", Skit.BOSS) {
    init {
        feature { RelicUtils }
        feature { RelicSpawnTimer }
    }
}

object ShootTimer : MergedModule("Shoot Timer", "F7/M7 countdowns that say when to shoot: Storm's purple/yellow last breath and Necron.", Skit.BOSS) {
    init {
        feature { StormShootTimer }
        feature { NecronTimer }
    }
}

object ClearBlocks : MergedModule("Clear Blocks", "Renders dungeon doors and the Storm pillars as glass.", Skit.DUNGEON) {
    init {
        feature { IHateDoors }
        feature { FuckDiorite }
    }
}

object Camera : MergedModule("Camera (A)", "FOV, camera distance, effects and time of day.", Skit.RENDER) {
    init {
        feature { CameraTweaks }
        feature { CameraHelper }
        feature { TimeChanger }
    }
}

object Garden : MergedModule("Garden", "Garden helpers.", Skit.SKYBLOCK) {
    init {
        feature { AloeHighlight }
        feature { JellybeanHider }
    }
}

object LeapExtras : MergedModule("Leap Extras", "Extras for Odin's Leap Menu and F7 P3 leaps.", Skit.DUNGEON) {
    init {
        feature { LeapMenuExtras }
        feature { LeapCounter }
    }
}

object Alerts : MergedModule("Alerts", "Shadow Assassin, duplicate class and server freeze alerts.", Skit.DUNGEON) {
    init {
        feature { ShadowAssassinNotify }
        feature { DupeClassAlert }
        feature { FreezeDisplay }
    }
}

object Chat : MergedModule("Chat", "Chat rules and command tooltips.", Skit.GENERAL) {
    init {
        feature { ChatRules }
        feature { CommandTooltip }
    }
}

object Guards : MergedModule("Guards", "Blocks misclicks, drops and ignored terminal clicks.", Skit.BOSS) {
    init {
        feature { PaneClickGuard }
        feature { DropGuard }
        feature { TerminalClickLimit }
    }
}

object Slayer : MergedModule("Slayer", "Slayer boss helpers.", Skit.SKYBLOCK) {
    init {
        feature(group("Sven", "Sven Packmaster helpers.")) { AlphaChiefSolver }
        feature(group("Voidgloom", "Voidgloom Seraph helpers.")) { VoidgloomLaserTimer }
        val inferno = group("Inferno Demonlord", "Inferno Demonlord helpers.")
        feature(inferno) { DemonInvulTimer }
        feature(inferno) { AttunementDisplay }
    }
}
