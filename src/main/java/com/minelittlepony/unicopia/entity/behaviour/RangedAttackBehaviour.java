package com.minelittlepony.unicopia.entity.behaviour;

import java.util.function.BiFunction;

import com.minelittlepony.unicopia.entity.player.Pony;
import com.minelittlepony.unicopia.util.SoundEmitter;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class RangedAttackBehaviour<T extends Entity & RangedAttackMob> extends EntityBehaviour<T> {

    private final BiFunction<World, T, ProjectileEntity> projectileSupplier;

    private final SoundEvent sound;

    public RangedAttackBehaviour(SoundEvent sound, BiFunction<World, T, ProjectileEntity> projectileSupplier) {
        this.sound = sound;
        this.projectileSupplier = projectileSupplier;
    }

    @Override
    public void update(Pony player, T entity, Disguise spell) {

        if (player.sneakingChanged() && isSneakingOnGround(player)) {

            ProjectileEntity spit = projectileSupplier.apply(entity.getEntityWorld(), entity);

            Vec3d rot = player.asEntity().getRotationVec(1);

            spit.setVelocity(rot.getX(), rot.getY(), rot.getZ(), 1.5F, 3);
            spit.setOwner(player.asEntity());

            if (!entity.isSilent()) {
                SoundEmitter.playSoundAt(entity, sound, 1, 1 + (entity.getEntityWorld().random.nextFloat() - entity.getEntityWorld().random.nextFloat()) * 0.2F);
            }

            entity.getEntityWorld().spawnEntity(spit);
        }
    }
}
