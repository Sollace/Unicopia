package com.minelittlepony.unicopia.item;

import com.minelittlepony.unicopia.entity.ItemImpl;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.Entity.RemovalReason;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;

public class EmptyJarItem extends BlockItem {
    public EmptyJarItem(Block block, Settings settings) {
        super(block, settings);
        TickableItem.registerTickCallback(this, item -> {
            ItemEntity entity = item.<ItemImpl>get().asEntity();

            entity.setInvulnerable(true);

            if (!entity.getEntityWorld().isClient()
                    && !entity.isRemoved()
                    && entity.getItemAge() > 100
                    && entity.getEntityWorld().isThundering()
                    && entity.getEntityWorld().isSkyVisible(entity.getBlockPos())
                    && entity.getEntityWorld().random.nextInt(130) == 0) {
                LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(entity.getEntityWorld(), SpawnReason.EVENT);
                lightning.refreshPositionAfterTeleport(entity.getX(), entity.getY(), entity.getZ());

                entity.remove(RemovalReason.DISCARDED);
                entity.getEntityWorld().spawnEntity(lightning);

                ItemEntity neu = EntityType.ITEM.create(entity.getEntityWorld(), SpawnReason.TRIGGERED);
                neu.copyPositionAndRotation(entity);
                neu.setStack(new ItemStack(this == UItems.RAIN_CLOUD_JAR ? UItems.STORM_CLOUD_JAR : UItems.LIGHTNING_JAR));
                neu.setInvulnerable(true);

                entity.getEntityWorld().spawnEntity(neu);

                ItemEntity copy = EntityType.ITEM.create(entity.getEntityWorld(), SpawnReason.TRIGGERED);
                copy.copyPositionAndRotation(entity);
                copy.setInvulnerable(true);
                copy.setStack(entity.getStack());
                copy.getStack().decrement(1);

                entity.getEntityWorld().spawnEntity(copy);
            }
            return ActionResult.PASS;
        });
    }
}
