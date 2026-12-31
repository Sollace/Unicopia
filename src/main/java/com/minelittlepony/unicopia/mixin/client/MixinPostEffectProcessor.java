package com.minelittlepony.unicopia.mixin.client;

import java.util.List;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import com.minelittlepony.unicopia.client.render.shader.RenderPassHolder;
import com.mojang.blaze3d.buffers.GpuBuffer;

import net.minecraft.client.gl.PostEffectPass;
import net.minecraft.client.gl.PostEffectProcessor;

@Mixin(PostEffectProcessor.class)
interface MixinPostEffectProcessor extends RenderPassHolder {
    @Override
    @Accessor("passes")
    List<Pass> getPasses();
}

@Mixin(PostEffectPass.class)
interface MixinPostEffectPass extends RenderPassHolder.Pass {
    @Accessor("id")
    @Override
    String getId();

    @Accessor("uniformBuffers")
    @Override
    Map<String, GpuBuffer> getUniforms();
}
