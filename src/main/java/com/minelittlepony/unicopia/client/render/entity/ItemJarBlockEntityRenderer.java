package com.minelittlepony.unicopia.client.render.entity;

import java.util.Arrays;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import com.minelittlepony.unicopia.block.ItemJarBlock;
import com.minelittlepony.unicopia.block.ItemJarBlock.FluidJarContents;
import com.minelittlepony.unicopia.block.jar.ItemsJarContents;
import com.minelittlepony.unicopia.block.jar.FakeFluidJarContents;
import com.minelittlepony.unicopia.block.jar.EntityJarContents;
import com.minelittlepony.unicopia.client.render.RenderLayers;
import com.minelittlepony.unicopia.client.render.model.CubeModel;
import com.minelittlepony.unicopia.util.FluidHelper;
import com.minelittlepony.unicopia.util.PosHelper;

import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

public class ItemJarBlockEntityRenderer implements BlockEntityRenderer<ItemJarBlock.TileData, ItemJarBlockEntityRenderer.State> {
    private static final Direction[] GLASS_SIDES = Arrays.stream(PosHelper.ALL).filter(i -> i != Direction.UP).toArray(Direction[]::new);
    private final ItemModelManager itemModelManager;
    private final EntityRenderManager dispatcher;

    public ItemJarBlockEntityRenderer(BlockEntityRendererFactory.Context ctx) {
        itemModelManager = ctx.itemModelManager();
        dispatcher = ctx.entityRenderDispatcher();
    }


    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void updateRenderState(ItemJarBlock.TileData data, State state, float tickProgress, Vec3d cameraPos, @Nullable ModelCommandRenderer.CrumblingOverlayCommand crumblingOverlay) {
        BlockEntityRenderer.super.updateRenderState(data, state, tickProgress, cameraPos, crumblingOverlay);
        @Nullable ItemsJarContents items = data.getItems();
        if (items != null) {
            state.items = items.stacks().stream().map(stack -> {
               var itemState = new ItemRenderState();
               itemModelManager.update(itemState, stack, ItemDisplayContext.FIXED, null, null, 0);
               return itemState;
            }).toList();
        } else {
            state.items = List.of();
        }
        @Nullable EntityJarContents entity = data.getEntity();
        if (entity != null) {
            PlayerEntity player = MinecraftClient.getInstance().player;
            int age = player == null ? 0 : player.age;

            Entity e = entity.entity().get();
            e.age = age;

            if (player != null) {
                Vec3d center = data.getPos().toCenterPos();
                Vec3d observerPos = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
                e.setPosition(center);
                e.lookAt(EntityAnchor.FEET, observerPos);
            }

            state.entityState = dispatcher.getAndUpdateRenderState(e, tickProgress);

            float size = Math.max(state.entityState.width, state.entityState.height);
            float desiredSize = 0.25F;
            state.entityScale = desiredSize / size;
            float eyePos = state.entityState.standingEyeHeight * state.entityScale;
            state.entityState.positionOffset = new Vec3d(0, MathHelper.sin(state.entityState.age / 19F) * 0.02F - eyePos, 0);
        } else {
            state.entityState = null;
        }

        state.fluidSprites = null;
        FluidJarContents fluid = data.getFluid();
        if (fluid != null) {
            FluidState fluidState = FluidHelper.getFullFluidState(fluid.fluid());
            state.fluidSprites = getFluidSprite(data.getWorld(), data.getPos(), fluidState);
            state.fluidColor = getFluidColor(data.getWorld(), data.getPos(), fluidState);
            state.fluidLevel = fluid.amount();
        } else {
            FakeFluidJarContents milk = data.getFakeFluid();
            if (milk != null) {
                state.fluidSprites = getFluidSprite(data.getWorld(), data.getPos(), Fluids.WATER.getDefaultState());
                state.fluidColor = milk.color();
                state.fluidLevel = FluidConstants.BUCKET;
            }
        }
    }

    @Override
    public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
        renderItemStacks(state.pos.asLong(), state.items, state.lightmapCoordinates, matrices, queue);
        renderEntity(state.entityScale, state.entityState, matrices, queue, cameraState);
        renderFluid(state.fluidSprites, state.fluidLevel, state.fluidColor, state.lightmapCoordinates, matrices, queue);
    }

    private void renderItemStacks(long seed, List<ItemRenderState> items, int light, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        if (items.isEmpty()) {
            return;
        }
        float itemScale = 0.35F;
        Quaternionf rotation = new Quaternionf();

        matrices.push();
        matrices.translate(0.5, 0, 0.5);
        matrices.multiply(rotation.rotationX(MathHelper.HALF_PI));
        matrices.scale(itemScale, itemScale, itemScale);

        Random rng = Random.create(seed);

        float y = 0;
        for (ItemRenderState stack : items) {
            matrices.push();

            matrices.translate((rng.nextFloat() - 0.5F) * 0.5F, (rng.nextFloat() - 0.5F) * 0.8F, -0.05 + y);
            matrices.multiply(rotation.rotationXYZ((rng.nextFloat() * MathHelper.TAU) - MathHelper.PI, 0, (rng.nextFloat() * MathHelper.TAU) - MathHelper.PI));
            y -= 0.1F;
            stack.render(matrices, queue, light, OverlayTexture.DEFAULT_UV, 0);
            matrices.pop();
        }
        matrices.pop();
    }

    private void renderEntity(float scale, EntityRenderState entityState, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
        if (entityState == null) {
            return;
        }

        matrices.push();
        matrices.translate(entityState.positionOffset.x + 0.5, entityState.positionOffset.y + 0.48, entityState.positionOffset.z + 0.5);
        matrices.scale(scale, scale, scale);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10 * MathHelper.sin(entityState.age / 19F)));
        dispatcher.render(entityState, cameraState, 0, 0, 0, matrices, queue);
        matrices.pop();
    }

    private void renderFluid(@Nullable Sprite[] fluidSprites, long fluidLevel, int fluidColor, int light, MatrixStack matrices, OrderedRenderCommandQueue queue) {
        if (fluidSprites == null || fluidLevel == 0) {
            return;
        }
        matrices.push();
        Sprite topSprite = fluidSprites[0];
        float height = 0.6F * (fluidLevel / (float)FluidConstants.BUCKET);
        boolean opaque = ColorHelper.getAlphaFloat(fluidColor) >= 1;

        int color = ColorHelper.fullAlpha(fluidColor);

        queue.submitCustom(matrices, opaque ? RenderLayers.entitySolid(topSprite.getAtlasId()) : RenderLayers.entityTranslucent(topSprite.getAtlasId()), (transform, buffer) -> {
            CubeModel.render(
                    matrices,
                    buffer,
                    topSprite.getMinU(), topSprite.getMinV(),
                    topSprite.getMaxU(), topSprite.getMaxV(),
                    0.28F, 0.01F, 0.28F,
                    0.73F, 0.01F + height, 0.73F,
                    color,
                    light, OverlayTexture.DEFAULT_UV, Direction.UP
            );
        });
        Sprite sideSprite = fluidSprites[fluidSprites.length - 1];
        queue.submitCustom(matrices, opaque ? RenderLayers.entitySolid(sideSprite.getAtlasId()) : RenderLayers.entityTranslucent(sideSprite.getAtlasId()), (transform, buffer) -> {
            CubeModel.render(
                    matrices,
                    buffer,
                    sideSprite.getMinU(), sideSprite.getMinV(),
                    sideSprite.getMaxU(), sideSprite.getMaxV(),
                    0.28F, 0.01F, 0.28F,
                    0.73F, 0.01F + height, 0.73F,
                    color,
                    light, OverlayTexture.DEFAULT_UV, GLASS_SIDES
            );
        });
        matrices.pop();
    }

    private int getFluidColor(World world, BlockPos pos, FluidState state) {
        return getFluidHandler(state.getFluid()).getFluidColor(world, pos, state);
    }

    private Sprite[] getFluidSprite(@Nullable World world, BlockPos pos, FluidState state) {
        return getFluidHandler(state.getFluid()).getFluidSprites(world, pos, state);
    }

    private FluidRenderHandler getFluidHandler(Fluid fluid) {
        FluidRenderHandler handler = FluidRenderHandlerRegistry.INSTANCE.get(fluid);
        if (handler == null) {
            return FluidRenderHandlerRegistry.INSTANCE.get(Fluids.WATER);
        }
        return handler;
    }

    public static class State extends BlockEntityRenderState {
        public List<ItemRenderState> items = List.of();

        @Nullable
        public Sprite[] fluidSprites;
        public int fluidColor;
        public long fluidLevel;

        @Nullable
        public EntityRenderState entityState;
        public float entityScale;
    }

}
