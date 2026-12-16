package com.minelittlepony.unicopia.item;

import com.minelittlepony.unicopia.particle.ParticleUtils;

import net.minecraft.entity.*;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;

public class PegasusAmuletItem extends AmuletItem {
    public PegasusAmuletItem(Item.Settings settings) {
        super(settings);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerWorld world, Entity entity, EquipmentSlot slot) {
        if (entity.getEntityWorld().getTime() % 6 == 0 && entity instanceof LivingEntity living && isApplicable(living, this)) {
            ParticleUtils.spawnParticles(entity.getWorld().getDimension().ultrawarm() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.COMPOSTER, entity, 1);
        }
    }
}
