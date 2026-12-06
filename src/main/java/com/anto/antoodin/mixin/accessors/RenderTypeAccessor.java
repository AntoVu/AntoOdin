package com.anto.antoodin.mixin.accessors;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

// Reads a render type's setup and makes new ones, for GlintTint's tinted copies
@Mixin(RenderType.class)
public interface RenderTypeAccessor {
    @Accessor("state")
    RenderSetup antoodin_getState();

    @Accessor("name")
    String antoodin_getName();

    @Invoker("create")
    static RenderType antoodin_create(String name, RenderSetup state) {
        throw new AssertionError();
    }
}
