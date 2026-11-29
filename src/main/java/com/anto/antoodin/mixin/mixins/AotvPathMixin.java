package com.anto.antoodin.mixin.mixins;

import com.anto.antoodin.features.impl.noamm.NoAotvPaths;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// No AOTV Paths: ends the shovel's path code early on the client, with the SUCCESS vanilla returns there
@Mixin(BlockTransformer.class)
public class AotvPathMixin {
    // Shovels became a block transformer component; skip before the path block is set and the sound played
    @Inject(method = "transformBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/context/UseOnContext;getPlayer()Lnet/minecraft/world/entity/player/Player;"), cancellable = true)
    private void skipAotvPath(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir, @Local(ordinal = 0) BlockState newState) {
        if (newState.is(Blocks.DIRT_PATH) && context.getLevel().isClientSide() && NoAotvPaths.shouldPrevent(context.getItemInHand()))
            cir.setReturnValue(InteractionResult.SUCCESS);
    }
}
