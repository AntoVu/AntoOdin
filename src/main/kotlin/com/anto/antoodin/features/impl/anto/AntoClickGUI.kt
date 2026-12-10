package com.anto.antoodin.features.impl.anto

import com.anto.antoodin.AntoOdin
import com.anto.antoodin.utils.Skit
import com.odtheking.odin.clickgui.settings.AlwaysActive
import com.odtheking.odin.clickgui.settings.impl.MapSetting
import com.odtheking.odin.features.Module
import com.odtheking.odin.features.impl.render.ClickGUIModule.PanelData

/**
 * Odin 0.4.2's ClickGUI only lists Odin's own modules, so AntoOdin has its own ([AntoOdin.clickGUI], `/ao`).
 * Holds its keybind and panel positions, saved to AntoOdin.json.
 */
@AlwaysActive
object AntoClickGUI : Module(
    name = "AntoOdin GUI",
    category = Skit.ANTO,
    description = "Opens the AntoOdin Click GUI when the keybind is pressed. Also opened with /ao."
) {
    val panelSetting by MapSetting("Panel Data", mutableMapOf<String, PanelData>())

    override fun onKeybind() {
        mc.setScreenAndShow(AntoOdin.clickGUI)
    }
}
