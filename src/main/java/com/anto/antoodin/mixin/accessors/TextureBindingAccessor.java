package com.anto.antoodin.mixin.accessors;

import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Supplier;

// RenderSetup's package-private texture binding record
@Mixin(targets = "net.minecraft.client.renderer.rendertype.RenderSetup$TextureBinding")
public interface TextureBindingAccessor {
    @Accessor("location")
    Identifier antoodin_getLocation();

    @Accessor("sampler")
    Supplier<GpuSampler> antoodin_getSampler();
}
