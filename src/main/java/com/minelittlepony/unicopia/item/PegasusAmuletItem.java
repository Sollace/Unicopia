package com.minelittlepony.unicopia.item;

import com.minelittlepony.unicopia.particle.ParticleUtils;

import net.minecraft.entity.*;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.attribute.EnvironmentAttributes;

public class PegasusAmuletItem extends AmuletItem {
    public PegasusAmuletItem(Item.Settings settings) {
        super(settings);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerWorld world, Entity entity, EquipmentSlot slot) {
        if (entity.getEntityWorld().getTime() % 6 == 0 && entity instanceof LivingEntity living && isApplicable(living, this)) {
            ParticleUtils.spawnParticles(isUnderworld(entity) ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.COMPOSTER, entity, 1);
        }
    }

    public static boolean isUnderworld(Entity entity) {
        return isUnderworld(entity.getEntityWorld(), entity.getBlockPos());
    }

    public static boolean isUnderworld(World world, BlockPos pos) {
        return world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.WATER_EVAPORATES_GAMEPLAY, pos);
    }
}
