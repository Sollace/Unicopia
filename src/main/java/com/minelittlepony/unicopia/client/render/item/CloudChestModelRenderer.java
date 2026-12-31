package com.minelittlepony.unicopia.client.render.item;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import com.minelittlepony.unicopia.Unicopia;
import com.minelittlepony.unicopia.client.render.RenderLayers;
import com.minelittlepony.unicopia.client.render.entity.CloudChestBlockEntityRenderer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.model.special.SimpleSpecialModelRenderer;
import net.minecraft.client.render.item.model.special.SpecialModelRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Identifier;

public class CloudChestModelRenderer implements SimpleSpecialModelRenderer {
    public static final Identifier TEXTURE = Unicopia.id("textures/entity/chest/cloud.png");
    private final CloudChestBlockEntityRenderer.CloudChestModel model = new CloudChestBlockEntityRenderer.CloudChestModel(CloudChestBlockEntityRenderer.CloudChestModel.getSingleChestModelData().createModel(), TEXTURE);

    private final Identifier texture;
    private final float openness;

    public CloudChestModelRenderer(Identifier texture, float openness) {
        this.texture = texture;
        this.openness = openness;
    }

    @Override
    public void render(ItemDisplayContext displayContext, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, boolean glint, int ordinal) {
        queue.submitModel(model, openness, matrices, RenderLayers.entityTranslucent(texture), light, overlay, -1, null);
    }

    @Override
    public void collectVertices(Consumer<Vector3fc> consumer) {
        MatrixStack matrices = new MatrixStack();
        model.setAngles(openness);
        model.getRootPart().collectVertices(matrices, consumer);
    }

    public record Unbaked(Identifier texture, float openness) implements SpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("texture").forGetter(Unbaked::texture),
                Codec.FLOAT.optionalFieldOf("openness", 0F).forGetter(Unbaked::openness)
        ).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> getCodec() {
            return CODEC;
        }

        @Override
        public @Nullable SpecialModelRenderer<?> bake(BakeContext context) {
            return new CloudChestModelRenderer(texture, openness);
        }
    }
}
