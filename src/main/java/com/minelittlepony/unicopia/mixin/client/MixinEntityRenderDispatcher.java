package com.minelittlepony.unicopia.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.minelittlepony.unicopia.client.render.WorldRenderDelegate;
import com.minelittlepony.unicopia.client.render.entity.HitboxController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.debug.EntityHitboxDebugRenderer;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;

@Mixin(EntityRenderManager.class)
abstract class MixinEntityRenderDispatcher {
    @WrapMethod(method = "render(Lnet/minecraft/entity/Entity;DDDFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/EntityRenderer;)V")
    private <E extends Entity, S extends EntityRenderState> void wrapRender(
            E entity,
            double x,
            double y,
            double z,
            float tickDelta,
            MatrixStack matrices,
            VertexConsumerProvider vertices,
            int light,
            EntityRenderer<? super E, S> renderer,
            Operation<Void> operation) {
        WorldRenderDelegate.INSTANCE.handleEntityRender((entity1, x1, y1, z1, vertices1, light1, renderer1) -> {
            operation.call(entity1, x1, y1, z1, tickDelta, matrices, vertices1, light1, renderer1);
        }, entity, x, y, z, tickDelta, matrices, vertices, light);
    }
}

@Mixin(EntityHitboxDebugRenderer.class)
abstract class MixinEntityRenderer<T extends Entity, S extends EntityRenderState> {
    @Inject(method = "drawHitbox", at = @At("HEAD"), cancellable = true)
    private void onCreateHitbox(Entity entity, float tickProgress, boolean inLocalServer, CallbackInfo info) {
        var renderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if (!HitboxController.of(renderer).shouldRenderHitbox(entity)) {
            info.cancel();
        }
    }
}