package com.minelittlepony.unicopia.entity.ai;

import java.util.function.Predicate;

import com.minelittlepony.unicopia.AwaitTickQueue;
import com.minelittlepony.unicopia.EquinePredicates;
import com.minelittlepony.unicopia.entity.Creature;
import com.minelittlepony.unicopia.item.enchantment.EnchantmentUtil;
import com.minelittlepony.unicopia.particle.FollowingParticleEffect;
import com.minelittlepony.unicopia.particle.ParticleUtils;
import com.minelittlepony.unicopia.particle.UParticles;
import com.minelittlepony.unicopia.util.VecHelper;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.TargetPredicate;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.util.Hand;

public class WantItTakeItGoal extends BreakHeartGoal {

    private final Predicate<LivingEntity> entityPredicate = EquinePredicates.LIVING_HAS_WANT_IT_NEED_IT.and(LivingEntity::canTakeDamage).and(EntityPredicates.EXCEPT_CREATIVE_OR_SPECTATOR);
    private final TargetPredicate predicate = TargetPredicate.createNonAttackable()
            .setBaseMaxDistance(64)
            .setPredicate((e, w) -> entityPredicate.test(e));

    protected int cooldown;

    private final Creature creature;

    public WantItTakeItGoal(Creature creature, DynamicTargetGoal targetter) {
        super((MobEntity)creature.asEntity(), targetter);
        this.creature = creature;
    }

    @Override
    protected boolean canTarget(Entity e) {
        return e != null && !e.isRemoved() && (
                  (e instanceof LivingEntity l && predicate.test(castToServerWorld(mob.getEntityWorld()), mob, l)
               || (e instanceof ItemEntity i && EnchantmentUtil.getWantItNeedItLevel(i) > 0)
            )
        );
    }

    @Override
    protected void attackTarget(Entity target, double reach, double distance) {
        ParticleUtils.spawnParticles(new FollowingParticleEffect(UParticles.HEALTH_DRAIN, mob.getEntityPos().add(VecHelper.sphere(mob.getEntityWorld().random).get()), 0.2F), mob, 1);

        double speed = 0.8D;

        if (distance > reach && distance < 16) {
            speed = 1.33;
        } else if (distance < 225) {
            speed = 0.6;
        }
        if (Math.abs(reach - distance) > 1) {
            speed *= 2;
        }

        reach = Math.max(1.5, reach);

        mob.getNavigation().startMovingTo(target, speed);

        cooldown = Math.max(cooldown - 1, 0);
        creature.setSmitten(true);

        if (distance <= reach) {
            if (target instanceof LivingEntity living) {
                if (cooldown <= 0) {
                    cooldown = 20;
                    mob.tryAttack(castToServerWorld(mob.getEntityWorld()), target);
                    mob.swingHand(Hand.MAIN_HAND);

                    if (mob.getEntityWorld().random.nextInt(20) == 0) {
                        for (EquipmentSlot slot : EquipmentSlot.values()) {
                            ItemStack stack = living.getEquippedStack(slot);
                            if (EnchantmentUtil.getWantItNeedItLevel(stack) > 0) {
                                AwaitTickQueue.scheduleTask(mob.getEntityWorld(), w -> {
                                    living.equipStack(slot, ItemStack.EMPTY);
                                    mob.tryEquip(castToServerWorld(mob.getEntityWorld()), stack);
                                });
                                break;
                            }
                        }
                    }
                }
            } else if (target instanceof ItemEntity) {
                AwaitTickQueue.scheduleTask(mob.getEntityWorld(), w -> {
                    ItemEntity item = (ItemEntity)target;
                    ItemStack stack = item.getStack();

                    if (!item.isRemoved()) {
                        ItemStack collected = mob.tryEquip(castToServerWorld(mob.getEntityWorld()), stack.copy());
                        if (!collected.isEmpty()) {
                            mob.triggerItemPickedUpByEntityCriteria(item);
                            mob.sendPickup(item, stack.getCount());
                            stack.decrement(collected.getCount());
                            if (stack.isEmpty()) {
                                item.discard();
                            }
                        }
                    }
                });
            }
        }
    }
}
