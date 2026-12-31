package com.minelittlepony.unicopia.client.render.entity;

import com.minelittlepony.unicopia.Unicopia;
import com.minelittlepony.unicopia.block.WeatherVaneBlock;
import com.minelittlepony.unicopia.client.render.RenderLayers;

import net.minecraft.client.model.*;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Colors;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public class WeatherVaneBlockEntityRenderer implements BlockEntityRenderer<WeatherVaneBlock.WeatherVane, WeatherVaneBlockEntityRenderer.State> {
    private static final Identifier TEXTURE = Unicopia.id("textures/entity/weather_vane.png");

    private final WeatherVaneModel model = new WeatherVaneModel(getTexturedModelData().createModel());

    public WeatherVaneBlockEntityRenderer(BlockEntityRendererFactory.Context ctx) {

    }

    private static TexturedModelData getTexturedModelData() {
        ModelData modelData = new ModelData();
        ModelPartData root = modelData.getRoot();

        root.addChild("base", ModelPartBuilder.create()
                .uv(30, 14).mirrored().cuboid(-9, -1, 7, 2, 1, 2, Dilation.NONE), ModelTransform.origin(8, 0, -8));

        ModelPartData pole = root.addChild("pole", ModelPartBuilder.create(), ModelTransform.NONE);

        pole.addChild("ew_arrow", ModelPartBuilder.create()
                .uv(0, -16).cuboid(0, -12, -8, 0, 5, 16, Dilation.NONE), ModelTransform.rotation(0, 0.7854F, 0));
        pole.addChild("apple", ModelPartBuilder.create()
                .uv(0, 2).cuboid(0, -27, -7, 0, 15, 15, Dilation.NONE)
                .uv(0, -11).cuboid(0, -9, -8, 0, 5, 16, Dilation.NONE)
                .uv(32, 0).cuboid(-0.5F, -14, -0.5F, 1, 14, 1, Dilation.NONE), ModelTransform.NONE);


        return TexturedModelData.of(modelData, 64, 32);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void updateRenderState(WeatherVaneBlock.WeatherVane data, State state, float tickProgress, Vec3d cameraPos, ModelCommandRenderer.CrumblingOverlayCommand crumblingOverlay) {
        BlockEntityRenderer.super.updateRenderState(data, state, tickProgress, cameraPos, crumblingOverlay);
        state.yaw = data.getAngle(tickProgress);
    }

    @Override
    public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
        matrices.push();
        matrices.scale(1, -1, -1);
        matrices.translate(0.5F, 0, -0.5F);
        queue.submitModel(model, state, matrices, model.getLayer(TEXTURE), state.lightmapCoordinates, OverlayTexture.DEFAULT_UV, Colors.WHITE, null, 0, state.crumblingOverlay);
        matrices.pop();
    }

    public static class State extends BlockEntityRenderState {
        public float yaw;
    }

    static class WeatherVaneModel extends Model<State> {
        private final ModelPart pole;

        public WeatherVaneModel(ModelPart root) {
            super(root, texture -> RenderLayers.entityCutoutNoCull(texture, true));
            pole = root.getChild("pole");
        }

        @Override
        public void setAngles(State state) {
            super.setAngles(state);
            pole.yaw = state.yaw;
        }
    }
}
