package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.HudEditorFilter;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.odtheking.odin.clickgui.settings.impl.HUDSetting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Odin's HUD render and HUD editor both ask isEnabled which HUDs to show. */
@Mixin(value = HUDSetting.class, remap = false)
public class HUDSettingMixin {
    @ModifyReturnValue(method = "isEnabled", at = @At("RETURN"))
    private boolean filterHud(boolean original) {
        return original && HudEditorFilter.shows((HUDSetting) (Object) this);
    }
}
