package com.minelittlepony.unicopia.block.zap;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.block.BlockState;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.WoodType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCollisionHandler;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public class ElectrifiedFenceGateBlock extends FenceGateBlock implements ElectrifiedBlock {
    private static final MapCodec<ElectrifiedFenceGateBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            WoodType.CODEC.fieldOf("wood_type").forGetter(block -> block.type),
            createSettingsCodec()
    ).apply(instance, ElectrifiedFenceGateBlock::new));

    private final WoodType type;

    public ElectrifiedFenceGateBlock(WoodType type, Settings settings) {
        super(type, settings);
        this.type = type;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    @Override
    public MapCodec<FenceGateBlock> getCodec() {
        return (MapCodec)CODEC;
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        super.randomDisplayTick(state, world, pos, random);
        if (!state.get(OPEN)) {
            spawnElectricalParticles(world, pos, random);
        }
    }

    @Deprecated
    @Override
    public void onBlockBreakStart(BlockState state, World world, BlockPos pos, PlayerEntity player) {
        triggerLightning(state, world, pos);
    }

    @Deprecated
    @Override
    public float calcBlockBreakingDelta(BlockState state, PlayerEntity player, BlockView world, BlockPos pos) {
        return getBlockBreakingDelta(super.calcBlockBreakingDelta(state, player, world, pos), player);
    }

    @Override
    public void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity, EntityCollisionHandler handler, boolean intersecting) {
        if (!state.get(OPEN) && entity instanceof LivingEntity l && l.hurtTime == 0 && l.canTakeDamage() && intersecting) {
            triggerLightning(state, world, pos, l, true);
        }
    }
}
