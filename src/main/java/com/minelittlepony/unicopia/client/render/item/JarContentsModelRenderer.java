package com.minelittlepony.unicopia.client.render.item;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import com.minelittlepony.unicopia.item.component.Appearance;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.model.special.SpecialModelRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;

public class JarContentsModelRenderer implements SpecialModelRenderer<ItemStack> {
    private final ItemRenderState itemState = new ItemRenderState();

    @Override
    public void render(@Nullable ItemStack appearance, ItemDisplayContext displayContext, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int ordinal) {
        if (appearance == null) {
            return;
        }

        ClientWorld world = MinecraftClient.getInstance().world;

        matrices.push();
        if (displayContext.isFirstPerson()) {
            matrices.translate(0.05, 0.06, 0.06);
        } else if (displayContext == ItemDisplayContext.HEAD) {
            matrices.translate(0, 0.4, 0);
        } else if (displayContext == ItemDisplayContext.GROUND
                || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            matrices.translate(0, 0.06, 0);
        }
        // GUI, FIXED, NONE - translate(0, 0, 0)
        float scale = 0.5F;
        matrices.scale(scale, scale, scale);

        MinecraftClient.getInstance().getItemModelManager().clearAndUpdate(itemState, appearance, displayContext, world, null, 0);
        itemState.render(matrices, queue, light, overlay, -1);

        matrices.pop();

    }

    @Override
    public void collectVertices(Consumer<Vector3fc> consumer) {
    }

    @Override
    public ItemStack getData(ItemStack stack) {
        if (!Appearance.hasAppearance(stack)) {
            return null;
        }
        return Appearance.upwrapAppearance(stack);
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> getCodec() {
            return CODEC;
        }

        @Override
        public @Nullable SpecialModelRenderer<?> bake(BakeContext context) {
            return new JarContentsModelRenderer();
        }
    }
}
