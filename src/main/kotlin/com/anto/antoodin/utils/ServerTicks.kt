package com.anto.antoodin.utils

import com.odtheking.odin.events.TickEvent
import com.odtheking.odin.events.core.on

/** Server ticks since launch, counted from Odin's ping-based TickEvent.Server (netty thread). Subscribed in AntoOdin. */
object ServerTicks {
    @Volatile var count = 0L
        private set

    init {
        on<TickEvent.Server> { count++ }
    }
}
