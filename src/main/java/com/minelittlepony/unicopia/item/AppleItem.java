package com.minelittlepony.unicopia.item;

import com.minelittlepony.unicopia.USounds;
import com.minelittlepony.unicopia.entity.IItemEntity;
import com.minelittlepony.unicopia.entity.ItemImpl;
import com.minelittlepony.unicopia.particle.ParticleUtils;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

public interface AppleItem {
    static <T extends Item> T registerTickCallback(T item) {
        return TickableItem.registerTickCallback(item, AppleItem::onGroundTick);
    }

    private static ActionResult onGroundTick(IItemEntity item) {
        ItemEntity entity = item.<ItemImpl>get().asEntity();

        if (!entity.isRemoved() && item.getPickupDelay() == 0 && item.getAge() > 2030 && entity.getEntityWorld().random.nextInt(150) < 10) {

            if (!entity.getEntityWorld().isClient()) {
                EntityType.ITEM.spawn((ServerWorld)entity.getEntityWorld(), neu -> {
                    neu.copyPositionAndRotation(entity);
                    neu.setStack(new ItemStack(UItems.ROTTEN_APPLE));
                }, BlockPos.ORIGIN, SpawnReason.CONVERSION, false, false);

                entity.age = 0;
                entity.resetPickupDelay();
                entity.getStack().decrement(1);
            }

            float bob = MathHelper.sin(((float)item.getAge() + 1) / 10F + entity.uniqueOffset) * 0.1F + 0.1F;

            for (int i = 0; i < 3; i++) {
                entity.getEntityWorld().addParticleClient(ParticleUtils.DEFAULT_EFFECT, entity.getX(), entity.getY() + bob, entity.getZ(),
                        entity.getEntityWorld().random.nextGaussian() - 0.5F,
                        entity.getEntityWorld().random.nextGaussian() - 0.5F,
                        entity.getEntityWorld().random.nextGaussian() - 0.5F);
            }
            entity.playSound(USounds.ITEM_APPLE_ROT, 0.5F, 1.5F);
        }

        return ActionResult.PASS;
    }
}
