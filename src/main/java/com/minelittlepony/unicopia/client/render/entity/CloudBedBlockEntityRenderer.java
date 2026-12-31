package com.minelittlepony.unicopia.client.render.entity;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import com.minelittlepony.unicopia.Unicopia;
import com.minelittlepony.unicopia.block.FancyBedBlock.SheetPattern;
import com.minelittlepony.unicopia.block.cloud.CloudBedBlock;
import net.minecraft.block.BedBlock;
import net.minecraft.block.enums.BedPart;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Colors;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

public class CloudBedBlockEntityRenderer implements BlockEntityRenderer<CloudBedBlock.Tile, CloudBedBlockEntityRenderer.State> {
    private final ModelPart bedHead = getHeadTexturedModelData().createModel();
    private final ModelPart bedFoot = getFootTexturedModelData().createModel();
    private final ModelPart bedSheetsHead = getSheetsTexturedModelData(0, 3, 13).createModel();
    private final ModelPart bedSheetsFoot = getSheetsTexturedModelData(22, 0, 15).createModel();

    public CloudBedBlockEntityRenderer(BlockEntityRendererFactory.Context ctx) {
    }

    public CloudBedBlockEntityRenderer() {
    }

    public static TexturedModelData getSheetsTexturedModelData(int v, int y, int height) {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        root.addChild("main", ModelPartBuilder.create().uv(0, v).cuboid(0, y, 0, 16, height, 6), ModelTransform.NONE);
        return TexturedModelData.of(data, 64, 64);
    }

    public static TexturedModelData getHeadTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        root.addChild("main", ModelPartBuilder.create().uv(0, 0).cuboid(0, 3, 0, 16, 13, 6), ModelTransform.NONE);
        root.addChild("head_board", ModelPartBuilder.create()
                .uv(52, 24).cuboid(7, -4, -3, 2, 13, 3)
                .uv(0, 43).cuboid(-6, -7, -2, 13, 15, 3)
                .uv(52, 24).cuboid(-8, -4, -3, 2, 13, 3), ModelTransform.of(7.5F, 1, 0, MathHelper.HALF_PI, 0, 0));
        return TexturedModelData.of(data, 64, 64);
    }

    public static TexturedModelData getFootTexturedModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        root.addChild("main", ModelPartBuilder.create().uv(0, 22).cuboid(0, 0, 0, 16, 15, 6), ModelTransform.NONE);
        root.addChild("foot_board", ModelPartBuilder.create()
                .uv(52, 40).cuboid(6, -1, -2, 3, 10, 3)
                .uv(0, 43).cuboid(-6, -3, -3, 13, 11, 3)
                .uv(52, 40).cuboid(-8, -1, -2, 3, 10, 3), ModelTransform.of(7.5F, 15, 0, MathHelper.HALF_PI, 0, 0));
        return TexturedModelData.of(data, 64, 64);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void updateRenderState(CloudBedBlock.Tile entity, State state, float tickProgress, Vec3d cameraPos, @Nullable ModelCommandRenderer.CrumblingOverlayCommand crumblingOverlay) {
        BlockEntityRenderer.super.updateRenderState(entity, state, tickProgress, cameraPos, crumblingOverlay);
        state.pattern = entity.getPattern();
        state.base = entity.getBase();
        state.facing = entity.getCachedState().get(BedBlock.FACING);
        state.head = entity.getCachedState().get(BedBlock.PART) == BedPart.HEAD;
        state.inWorld = entity.getWorld() != null;
    }

    @Override
    public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
        RenderLayer layer = getLayer(state.base);
        if (!state.inWorld) {
            renderModel(matrices, queue, bedHead, Direction.SOUTH, layer, state.lightmapCoordinates, state.crumblingOverlay, false, false);
            renderModel(matrices, queue, bedFoot, Direction.SOUTH, layer, state.lightmapCoordinates, state.crumblingOverlay, true, false);
            if (state.pattern != CloudBedBlock.SheetPattern.NONE) {
                layer = getSheetsLayer(state.pattern);
                renderModel(matrices, queue, bedSheetsHead, Direction.SOUTH, layer, state.lightmapCoordinates, state.crumblingOverlay, false, true);
                renderModel(matrices, queue, bedSheetsFoot, Direction.SOUTH, layer, state.lightmapCoordinates, state.crumblingOverlay, true, true);
            }

            return;
        }

        renderModel(matrices, queue,
                state.head ? bedHead : bedFoot,
                state.facing,
                layer,
                state.lightmapCoordinates,
                state.crumblingOverlay,
                false,
                false
        );
        if (state.pattern != CloudBedBlock.SheetPattern.NONE && state.pattern != CloudBedBlock.SheetPattern.WHITE) {
            renderModel(matrices, queue,
                    state.head ? bedSheetsHead : bedSheetsFoot,
                    state.facing,
                    getSheetsLayer(state.pattern),
                    state.lightmapCoordinates,
                    state.crumblingOverlay,
                    false,
                    true
            );
        }
    }

    public void renderAsItem(SheetPattern pattern, Identifier texture, boolean translucent, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        RenderLayer layer = translucent
                ? RenderLayers.entityTranslucent(texture)
                : RenderLayers.entityCutout(texture);
        renderModel(matrices, queue, bedHead, Direction.SOUTH, layer, light, null, false, false);
        renderModel(matrices, queue, bedFoot, Direction.SOUTH, layer, light, null, true, false);
        if (pattern != CloudBedBlock.SheetPattern.NONE) {
            layer = getSheetsLayer(pattern);
            renderModel(matrices, queue, bedSheetsHead, Direction.SOUTH, layer, light, null, false, true);
            renderModel(matrices, queue, bedSheetsFoot, Direction.SOUTH, layer, light, null, true, true);
        }
    }

    public void collectVertices(Consumer<Vector3fc> consumer) {
        MatrixStack matrices = new MatrixStack();
        matrices.push();
        applyBaseTransform(matrices, false, Direction.SOUTH);
        bedHead.collectVertices(matrices, consumer);
        matrices.pop();
        matrices.push();
        applyBaseTransform(matrices, true, Direction.SOUTH);
        bedFoot.collectVertices(matrices, consumer);
        matrices.pop();
    }

    private RenderLayer getLayer(String base) {
        Identifier texture = Unicopia.id("textures/entity/bed/" + base + ".png");
        return base.equalsIgnoreCase("cloud")
                ? RenderLayers.entityTranslucent(texture)
                : RenderLayers.entityCutout(texture);
    }

    private RenderLayer getSheetsLayer(SheetPattern pattern) {
        Identifier sheetsTexture = Unicopia.id("textures/entity/bed/sheets/" + pattern.asString() + ".png");
        return RenderLayers.entityCutout(sheetsTexture);
    }

    private void renderModel(MatrixStack matrices, OrderedRenderCommandQueue queue, ModelPart part, Direction direction, RenderLayer layer, int light, @Nullable CrumblingOverlayCommand overlay, boolean translate, boolean sheets) {
        matrices.push();
        applyBaseTransform(matrices, translate, direction);
        if (sheets) {
            final float beddingScale = 1.002F;
            matrices.scale(beddingScale, beddingScale, beddingScale);
        }
        queue.submitModelPart(part, matrices, layer, light, OverlayTexture.DEFAULT_UV, null, Colors.WHITE, overlay);
        matrices.pop();
    }

    private void applyBaseTransform(MatrixStack matrices, boolean translate, Direction direction) {
        matrices.translate(0, 0.5625F, translate ? -1 : 0);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180 + direction.getPositiveHorizontalDegrees()), 0.5F, 0.5F, 0.5F);
    }

    public static class State extends BlockEntityRenderState {
        public CloudBedBlock.SheetPattern pattern = CloudBedBlock.SheetPattern.NONE;
        public String base = "";
        public Direction facing = Direction.NORTH;
        public boolean head;
        public boolean inWorld;
    }
}
