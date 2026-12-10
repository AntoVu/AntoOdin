package com.anto.antoodin.utils

import com.odtheking.odin.features.Category

object Skit {
    @JvmField
    val ANTO = Category.custom("Anto", 10, 10)

    // Features ported from NoammAddons
    @JvmField
    val NOAMM = Category.custom("Noamm", 180, 10)

    // Features ported from skies-starred's OdinClient, which is no longer maintained
    @JvmField
    val ODINCLIENT = Category.custom("OdinClient", 350, 10)
}
