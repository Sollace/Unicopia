package com.minelittlepony.unicopia.client.render.entity;

import com.minelittlepony.unicopia.Unicopia;
import net.minecraft.block.AbstractChestBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoubleBlockProperties;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory.Context;
import net.minecraft.client.render.block.entity.state.ChestBlockEntityRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.render.block.entity.ChestBlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

public class CloudChestBlockEntityRenderer extends ChestBlockEntityRenderer<ChestBlockEntity> {
    private final CloudChestModel[] models = new CloudChestModel[] {
            new CloudChestModel(CloudChestModel.getSingleChestModelData().createModel(), Unicopia.id("textures/entity/chest/cloud.png")),
            new CloudChestModel(CloudChestModel.getLeftChestModelData().createModel(), Unicopia.id("textures/entity/chest/cloud_left.png")),
            new CloudChestModel(CloudChestModel.getRightChestModelData().createModel(), Unicopia.id("textures/entity/chest/cloud_right.png"))
    };

    public CloudChestBlockEntityRenderer(Context ctx) {
        super(ctx);
    }

    @Override
    public void render(ChestBlockEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
        CloudChestModel model = models[state.chestType.ordinal()];

        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.yaw), 0.5F, 0.5F, 0.5F);

        queue.submitModel(model, state.lidAnimationProgress, matrices, RenderLayers.entityTranslucent(model.texture), state.lightmapCoordinates, -1, -1, state.crumblingOverlay);

        matrices.pop();
    }

    public static DoubleBlockProperties.PropertySource<? extends ChestBlockEntity> getProperties(BlockState state, ChestBlockEntity entity) {
        return entity.getWorld() != null
                ? ((AbstractChestBlock<?>)state.getBlock()).getBlockEntitySource(state, entity.getWorld(), entity.getPos(), true)
                : DoubleBlockProperties.PropertyRetriever::getFallback;
    }

    public static class CloudChestModel extends Model<Float> {
        private final ModelPart lid;

        private final Identifier texture;

        public CloudChestModel(ModelPart tree, Identifier texture) {
            super(tree, RenderLayers::entityTranslucent);
            this.lid = tree.getChild("lid");
            this.texture = texture;
        }

        public static TexturedModelData getSingleChestModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("chest", ModelPartBuilder.create().uv(0, 19).cuboid(1, 0, 1, 14, 10, 14, Dilation.NONE), ModelTransform.NONE);
            root.addChild("lid", ModelPartBuilder.create()
                    .uv(0, 0).cuboid(6, -2, 13.8F, 2, 4, 1, Dilation.NONE)
                    .uv(0, 0).cuboid(6, -1, 14, 2, 2, 1, Dilation.NONE)
                    .uv(0, 0).cuboid(0, 0, 0, 14, 5, 14, new Dilation(0.3F)), ModelTransform.origin(1, 9, 1))
                    .addChild("lock_r1", ModelPartBuilder.create()
                            .uv(0, 0).cuboid(-2, -4, -0.5F, 2, 4, 1, Dilation.NONE), ModelTransform.of(5, 1, 14.3F, 0, 0, 1.5708F));
            return TexturedModelData.of(data, 64, 64);
        }

        public static TexturedModelData getLeftChestModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("chest", ModelPartBuilder.create().uv(0, 19).cuboid(0, 0, 1, 15, 10, 14, Dilation.NONE), ModelTransform.NONE);
            root.addChild("lid", ModelPartBuilder.create()
                    .uv(0, 0).cuboid(6, -2, 13.8F, 2, 4, 1, Dilation.NONE)
                    .uv(0, 0).cuboid(6, -1, 14, 2, 2, 1, Dilation.NONE)
                    .uv(0, 0).cuboid(0, 0, 0, 15, 5, 14, new Dilation(0.3F)), ModelTransform.origin(0, 9, 1))
                    .addChild("lock_r1", ModelPartBuilder.create().uv(0, 0).cuboid(-2, -4, -0.5F, 2, 4, 1, Dilation.NONE), ModelTransform.of(5, 1, 14.3F, 0, 0, 1.5708F));
            return TexturedModelData.of(data, 64, 64);
        }

        public static TexturedModelData getRightChestModelData() {
            ModelData data = new ModelData();
            ModelPartData root = data.getRoot();
            root.addChild("chest", ModelPartBuilder.create().uv(0, 19).cuboid(1, 0, 1, 15, 10, 14, Dilation.NONE), ModelTransform.NONE);
            root.addChild("lid", ModelPartBuilder.create()
                    .uv(0, 0).cuboid(7, -2, 13.8F, 2, 4, 1, Dilation.NONE)
                    .uv(0, 0).cuboid(7, -1, 14, 2, 2, 1, Dilation.NONE)
                    .uv(0, 0).cuboid(0, 0, 0, 15, 5, 14, new Dilation(0.3F)), ModelTransform.origin(1, 9, 1))
                    .addChild("lock_r1", ModelPartBuilder.create().uv(0, 0).cuboid(-2, -4, -0.5F, 2, 4, 1, Dilation.NONE), ModelTransform.of(6, 1, 14.3F, 0, 0, 1.5708F));
            return TexturedModelData.of(data, 64, 64);
        }

        @Override
        public void setAngles(Float openness) {
            lid.pitch = -(openness * 1.5707964f);
        }
    }
}
