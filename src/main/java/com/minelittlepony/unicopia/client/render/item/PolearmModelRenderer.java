package com.minelittlepony.unicopia.client.render.item;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3fc;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.model.special.SimpleSpecialModelRenderer;
import net.minecraft.client.render.item.model.special.SpecialModelRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Colors;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

public class PolearmModelRenderer implements SimpleSpecialModelRenderer {
    public static TexturedModelData getTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        int y = -9;

        ModelPartData pole = root.addChild("pole", ModelPartBuilder.create().uv(0, 6).cuboid(-0.5f, y, -0.5f, 1, 25, 1), ModelTransform.NONE);
        pole.addChild("base", ModelPartBuilder.create().uv(4, 0).cuboid(-1.5f, y - 2, -0.5f, 3, 2, 1), ModelTransform.NONE);
        pole.addChild("head", ModelPartBuilder.create().uv(0, 0).cuboid(-0.5f, y - 6, -0.5f, 1, 4, 1), ModelTransform.NONE);
        return TexturedModelData.of(data, 32, 32);
    }

    private final ModelPart model = getTexturedModelData().createModel();
    private final Identifier texture;

    public PolearmModelRenderer(Identifier texture) {
        this.texture = texture;
    }

    @Override
    public void render(ItemDisplayContext displayContext, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int ordinal) {
        if (displayContext != ItemDisplayContext.GUI && displayContext != ItemDisplayContext.GROUND && displayContext != ItemDisplayContext.FIXED) {
            matrices.push();
            applyTransforms(displayContext, matrices);
            queue.submitModelPart(model, matrices, RenderLayers.entitySolid(texture), light, overlay, null, false, glint, Colors.WHITE, null, 0);
            matrices.pop();
        }
    }
    @Override
    public void collectVertices(Consumer<Vector3fc> consumer) {
        MatrixStack matrices = new MatrixStack();
        matrices.push();
        model.collectVertices(matrices, consumer);
        matrices.pop();
    }

    protected void applyTransforms(ItemDisplayContext displayContext, MatrixStack matrices) {
        if (displayContext.isFirstPerson()) {
            matrices.scale(1, -1, -1);
        } else {
            int swap = displayContext.isLeftHand() ? -1 : 1;
            matrices.scale(1.5F, -1.5F, -1.5F);
            float offsetX = swap * 0.05F;
            matrices.translate(offsetX, 0, 0.05F);
            float angle = -30 * swap * MathHelper.RADIANS_PER_DEGREE;
            matrices.multiply(new Quaternionf().rotationXYZ(0, angle, angle), offsetX, 0.5F, offsetX);
        }
    }

    public record Unbaked(Identifier texture) implements SpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture)
        ).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> getCodec() {
            return CODEC;
        }

        @Override
        public @Nullable SpecialModelRenderer<?> bake(BakeContext context) {
            return new PolearmModelRenderer(texture);
        }
    }
}
