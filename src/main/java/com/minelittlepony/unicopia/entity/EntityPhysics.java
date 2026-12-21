package com.minelittlepony.unicopia.entity;

import com.minelittlepony.unicopia.EntityConvertable;
import com.minelittlepony.unicopia.entity.mob.UEntityAttributes;
import com.minelittlepony.unicopia.network.track.DataTracker;
import com.minelittlepony.unicopia.network.track.Trackable;
import com.minelittlepony.unicopia.network.track.TrackableDataType;
import com.minelittlepony.unicopia.util.Copyable;
import com.minelittlepony.unicopia.util.Tickable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class EntityPhysics<T extends Entity> implements Physics, Copyable<EntityPhysics<T>>, Tickable {
    protected final T entity;

    private float lastGravity = DEFAULT_GRAVITY_FACTOR;

    protected final DataTracker.Entry<Float> gravity;

    public EntityPhysics(DataTracker tracker, EntityConvertable<T> entity) {
        this.entity = entity.asEntity();
        gravity = tracker.startTracking(TrackableDataType.FLOAT, DEFAULT_GRAVITY_FACTOR);
    }

    public EntityPhysics(T entity) {
        this.entity = entity;
        gravity = Trackable.of(entity).getDataTrackers().getPrimaryTracker().startTracking(TrackableDataType.FLOAT, DEFAULT_GRAVITY_FACTOR);
    }

    @Override
    public void tick(World world) {
        if (world instanceof ServerWorld sw && isGravityNegative()) {
            if (entity.getY() > sw.getHeight() + 64) {
                if (entity instanceof LivingEntity) {
                    entity.damage(sw, entity.getDamageSources().outOfWorld(), 4F);
                } else {
                    entity.discard();
                }
            }
        }

        float gravity = getGravityModifier();
        if (gravity != lastGravity) {
            lastGravity = gravity;

            onGravitychanged();
        }
    }

    @Override
    public Box getBoxAtPosition(Vec3d pos, boolean inverted) {
        Box box = entity.getDimensions(entity.getPose()).getBoxAt(pos);
        if (inverted) {
            double yOffset = (pos.getY() + 1) + box.maxY;
            box = box.offset(0, yOffset, 0);
        }
        return box;
    }

    protected void onGravitychanged() {
        entity.calculateDimensions();

        if (!entity.getEntityWorld().isClient() && entity instanceof MobEntity) {
            ((MobEntity)entity).getNavigation().stop();
            ((MobEntity)entity).setTarget(null);
        }
    }

    @Override
    public boolean isFlying() {
        return false;
    }

    @Override
    public Vec3d getMotionAngle() {
        return new Vec3d(entity.getPitch(1), entity.getYaw(1), 0);
    }

    @Override
    public double calcGravity(double worldConstant) {
        return worldConstant * getGravityModifier();
    }

    @Override
    public BlockPos getHeadPosition() {
        BlockPos pos = BlockPos.ofFloored(
                entity.getX(),
                (int)(entity.getY() + 0.5) + entity.getEyeHeight(EntityPose.STANDING),
                entity.getZ()
        );

        return pos;
    }

    @Override
    public void setBaseGravityModifier(float constant) {
        gravity.set(constant);
    }

    @Override
    public float getBaseGravityModifier() {
        return gravity.get();
    }

    @Override
    public float getPersistantGravityModifier() {
        return getGravityModifier();
    }

    @Override
    public float getGravityModifier() {

        if (entity instanceof LivingEntity) {
            if (((LivingEntity)entity).getAttributes() == null) {
                // may be null due to order of execution in the constructor.
                // Will have the default (1) here in any case, so it's safe to ignore the attribute at this point.
                return getBaseGravityModifier();
            }

            if (((LivingEntity)entity).isSleeping()) {
                return DEFAULT_GRAVITY_FACTOR;
            }

            return getBaseGravityModifier() * (float)((LivingEntity)entity).getAttributeValue(UEntityAttributes.ENTITY_GRAVITY_MODIFIER);
        }

        return getBaseGravityModifier();
    }

    @Override
    public void copyFrom(EntityPhysics<T> other, boolean alive) {
        if (alive) {
            setBaseGravityModifier(other.getBaseGravityModifier());
        }
    }

    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        compound.putFloat("gravity", getBaseGravityModifier());
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        setBaseGravityModifier(compound.getFloat("gravity", DEFAULT_GRAVITY_FACTOR));
    }
}
