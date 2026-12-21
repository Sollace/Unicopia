package com.minelittlepony.unicopia.block;

import org.joml.Vector3f;

import com.mojang.serialization.MapCodec;
import com.minelittlepony.unicopia.entity.damage.UDamageTypes;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SideShapeType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCollisionHandler;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.pathing.NavigationType;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

public class SpikesBlock extends OrientedBlock {
    public static final MapCodec<SpikesBlock> CODEC = createCodec(SpikesBlock::new);

    public SpikesBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends SpikesBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity, EntityCollisionHandler handler, boolean intersecting) {
        if (!(entity instanceof LivingEntity) || entity.getType() == EntityType.FOX || entity.getType() == EntityType.BEE || !intersecting) {
            return;
        }

        if (world instanceof ServerWorld sw) {
            Vec3d vel = entity.getVelocity().add(entity.getX() - entity.lastRenderX, entity.getY() - entity.lastRenderY, entity.getZ() - entity.lastRenderZ);
            Vector3f normVel = state.get(FACING).getUnitVector().mul(vel.toVector3f());

            if ((normVel.x + normVel.y + normVel.z) < -0.08F) {
                float damage = (float)vel.lengthSquared() * 26;
                entity.damage(sw, world.getDamageSources().create(UDamageTypes.SPIKES), damage);
            }
        }
    }

    @Override
    protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        if (world instanceof ServerWorld sw && !oldState.isOf(this)) {
            for (Entity e : world.getOtherEntities(null, new Box(pos))) {
                if (!(e instanceof LivingEntity) || e.getType() == EntityType.FOX || e.getType() == EntityType.BEE) {
                    continue;
                }
                e.damage(sw, world.getDamageSources().create(UDamageTypes.SPIKES), 6);
            }
        }
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        Direction facing = state.get(FACING);
        pos = pos.offset(facing.getOpposite());
        state = world.getBlockState(pos);
        return state.isReplaceable() || state.isSideSolid(world, pos, facing, SideShapeType.FULL) || state.isOf(Blocks.HONEY_BLOCK);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        Direction side = ctx.getWorld().getBlockState(ctx.getBlockPos().offset(ctx.getSide().getOpposite())).isReplaceable() ? Direction.UP : ctx.getSide();
        return getDefaultState().with(FACING, side);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, Random random) {
        if (direction == state.get(FACING).getOpposite() && !canPlaceAt(state, world, pos)) {
            if (!(neighborState.isOf(Blocks.STICKY_PISTON)
                    || neighborState.isOf(Blocks.PISTON)
                    || neighborState.isOf(Blocks.PISTON_HEAD)
                    || neighborState.isOf(Blocks.MOVING_PISTON))) {

                return Blocks.AIR.getDefaultState();
            }
        }
        return super.getStateForNeighborUpdate(state, world, tickView, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected boolean canPathfindThrough(BlockState state, NavigationType type) {
        return false;
    }
}
