package com.anto.antoodin.events

import com.odtheking.odin.events.core.Event

/** Posted at the start of every rendered frame (`Minecraft.runTick` HEAD), between and independent of game ticks. */
object FrameEvent : Event {
    @JvmStatic
    fun fire() {
        postAndCatch()
    }
}
