package com.minelittlepony.unicopia.mixin.client;

import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.minelittlepony.unicopia.client.render.WorldRenderDelegate;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.render.fog.FogRenderer.FogType;

@Mixin(FogRenderer.class)
abstract class MixinBackgroundRenderer {
    @ModifyReturnValue(method = "applyFog", at = @At("RETURN"))
    private static void onApplyFog(FogData fog, Camera camera, FogType fogType, Vector4f color, float viewDistance, boolean thickenFog, float tickProgress) {
        WorldRenderDelegate.INSTANCE.applyFog(fog, camera, fogType, viewDistance, thickenFog, tickProgress);
    }
}
