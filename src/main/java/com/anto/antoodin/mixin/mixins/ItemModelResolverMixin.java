package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.impl.anto.ItemCustomizer;
import com.anto.antoodin.interfaces.GlintColorHolder;
import com.anto.antoodin.utils.GlintTint;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Every item render (GUI, hand, dropped, frames) builds its render state here, so swapping the stack restyles it everywhere
@Mixin(ItemModelResolver.class)
public class ItemModelResolverMixin {
    @ModifyVariable(method = "appendItemLayers", at = @At("HEAD"), argsOnly = true)
    private ItemStack customizeItem(ItemStack stack) {
        return ItemCustomizer.INSTANCE.displayStack(stack);
    }

    // The glint color rides on the render state; it's also part of the GUI icon cache key, so a color change redraws the icon
    @Inject(method = "appendItemLayers", at = @At("HEAD"))
    private void glintColor(ItemStackRenderState output, ItemStack item, ItemDisplayContext displayContext, Level level, ItemOwner owner, int seed, CallbackInfo ci) {
        int rgb = ItemCustomizer.INSTANCE.glintColor(item);
        ((GlintColorHolder) output).antoodin$setGlintColor(rgb);
        if (rgb >= 0) output.appendModelIdentityElement(GlintTint.identity(rgb));
    }
}
