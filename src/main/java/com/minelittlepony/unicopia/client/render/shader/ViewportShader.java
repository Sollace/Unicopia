package com.minelittlepony.unicopia.client.render.shader;

import org.lwjgl.system.MemoryStack;

import com.minelittlepony.unicopia.Unicopia;
import com.minelittlepony.unicopia.entity.player.Pony;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.util.Pool;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

public class ViewportShader {
    public static final ViewportShader INSTANCE = new ViewportShader();

    public static final Identifier CREEPER_SHADER = Identifier.ofVanilla("shaders/post/creeper.json");
    public static final Identifier DESATURATION_SHADER = Unicopia.id("shaders/post/desaturate.json");

    private final MinecraftClient client = MinecraftClient.getInstance();

    @SuppressWarnings("deprecation") // processor.render()
    public void render(Pool pool, float tickDelta) {
        if (Unicopia.getConfig().disableShaders.get()) {
            return;
        }

        Pony pony = Pony.of(client.player);

        if (pony != null) {
            float corruption = pony.getInterpolator().interpolate("corruption", pony.getCorruption().getScaled(0.9F), 10);
            if (!MathHelper.approximatelyEquals(corruption, 0)) {
                PostEffectProcessor processor = client.getShaderLoader().loadPostEffect(DESATURATION_SHADER, DefaultFramebufferSet.MAIN_ONLY);
                if (processor == null) {
                    return;
                }

                float saturation = 1 - corruption + 0.05F;

                ((RenderPassHolder)processor).getPasses().forEach(pass -> writeUniform(pass, "Saturation", saturation));

                processor.render(client.getFramebuffer(), pool);
            }
        }
    }

    private void writeUniform(RenderPassHolder.Pass pass, String uniformName, float value) {
        var buffer = pass.getUniforms().get(uniformName);
        if (buffer != null) {
            long bufferSize = buffer.size();
            if ((buffer.usage() & GpuBuffer.USAGE_COPY_DST) == 0) {
                buffer.close();

                // recreate buffer to allow writing to it
                buffer = RenderSystem.getDevice().createBuffer(() -> pass.getId() + " / " + uniformName, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, bufferSize);
                pass.getUniforms().put(uniformName, buffer);
            }

            // write to the butter
            try (MemoryStack memoryStack = MemoryStack.stackPush()) {
                Std140Builder builder = Std140Builder.onStack(memoryStack, (int)bufferSize);
                builder.putFloat(value);
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), builder.get());
            }
        }
    }
}
