package com.minelittlepony.unicopia.entity.mob;

import java.util.Collection;
import java.util.EnumSet;
import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.entity.Creature;
import com.minelittlepony.unicopia.entity.Equine;
import com.minelittlepony.unicopia.entity.ai.FleeExplosionGoal;
import com.minelittlepony.unicopia.entity.behaviour.Guest;

import net.minecraft.block.BlockState;
import net.minecraft.entity.AreaEffectCloudEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityStatuses;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LazyEntityReference;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.AttackWithOwnerGoal;
import net.minecraft.entity.ai.goal.EscapeDangerGoal;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SitGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.TrackOwnerAttackerGoal;
import net.minecraft.entity.ai.goal.UniversalAngerGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.conversion.EntityConversionContext;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.data.DataTracker.Builder;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.GoatEntity;
import net.minecraft.entity.passive.OcelotEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTables;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TimeHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.intprovider.UniformIntProvider;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import net.minecraft.world.explosion.Explosion;

public class FriendlyCreeperEntity extends TameableEntity implements Angerable {
    private static final TrackedData<Integer> FUSE_SPEED = DataTracker.registerData(FriendlyCreeperEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> CHARGED = DataTracker.registerData(FriendlyCreeperEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> IGNITED = DataTracker.registerData(FriendlyCreeperEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Long> ANGER_TIME = DataTracker.registerData(FriendlyCreeperEntity.class, TrackedDataHandlerRegistry.LONG);
    private static final UniformIntProvider ANGER_TIME_RANGE = TimeHelper.betweenSeconds(20, 39);

    private int lastFuseTime;
    private int currentFuseTime;
    private short fuseTime = 30;
    private byte explosionRadius = 3;
    private boolean headsDropped;

    private short hugTime;
    private short lastHugTime;

    @Nullable
    private LazyEntityReference<LivingEntity> angerTarget;

    protected FriendlyCreeperEntity(EntityType<? extends FriendlyCreeperEntity> type, World world) {
        super(type, world);
        setTamed(false, true);
        setPathfindingPenalty(PathNodeType.POWDER_SNOW, -1);
        setPathfindingPenalty(PathNodeType.DANGER_POWDER_SNOW, -1);
    }

    @Override
    protected void initDataTracker(Builder builder) {
        super.initDataTracker(builder);
        builder.add(FUSE_SPEED, -1);
        builder.add(CHARGED, false);
        builder.add(IGNITED, false);
        builder.add(ANGER_TIME, 0L);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(1, new SwimGoal(this));
        goalSelector.add(1, new EscapeGoal(1.5));
        goalSelector.add(2, new SitGoal(this));
        goalSelector.add(3, new IgniteGoal());
        goalSelector.add(4, new FleeEntityGoal<>(this, OcelotEntity.class, 6, 1, 1.2));
        goalSelector.add(4, new FleeEntityGoal<>(this, CatEntity.class, 6, 1, 1.2));
        goalSelector.add(5, new MeleeAttackGoal(this, 1, false));
        goalSelector.add(6, new WanderAroundFarGoal(this, 0.8));
        goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8));
        goalSelector.add(7, new LookAroundGoal(this));
        targetSelector.add(1, new TrackOwnerAttackerGoal(this));
        targetSelector.add(2, new AttackWithOwnerGoal(this));
        targetSelector.add(3, new RevengeGoal(this).setGroupRevenge(WolfEntity.class));
        targetSelector.add(7, new ActiveTargetGoal<>(this, AbstractSkeletonEntity.class, false));
        targetSelector.add(8, new UniversalAngerGoal<>(this, true));
    }

    public static DefaultAttributeContainer.Builder createCreeperAttributes() {
        return HostileEntity.createHostileAttributes().add(EntityAttributes.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected Text getDefaultName() {
        return EntityType.CREEPER.getName();
    }

    @Override
    public int getSafeFallDistance() {
        return 3 + (getTarget() == null ? 0 : ((int)(getHealth() - 1)));
    }

    @Override
    public boolean handleFallDamage(double fallDistance, float damageMultiplier, DamageSource damageSource) {
        boolean bl = super.handleFallDamage(fallDistance, damageMultiplier, damageSource);
        currentFuseTime += (int)(fallDistance * 1.5f);
        if (currentFuseTime > fuseTime - 5) {
            currentFuseTime = fuseTime - 5;
        }
        return bl;
    }

    @Override
    public void writeCustomData(WriteView output) {
        super.writeCustomData(output);
        if (dataTracker.get(CHARGED)) {
            output.putBoolean("powered", true);
        }
        output.putShort("Fuse", fuseTime);
        output.putShort("Hugged", hugTime);
        output.putByte("ExplosionRadius", explosionRadius);
        output.putBoolean("ignited", isIgnited());
    }

    @Override
    public void readCustomData(ReadView input) {
        super.readCustomData(input);
        dataTracker.set(CHARGED, input.getBoolean("powered", false));
        fuseTime = (short)input.getShort("Fuse", (short)30);
        hugTime = (short)input.getShort("Hugged", hugTime);
        explosionRadius = input.getByte("ExplosionRadius", (byte)3);
        if (input.getBoolean("ignited", false)) {
            ignite();
        }
    }

    @Override
    public void tick() {
        setSitting(isInSittingPose());

        if (isAlive()) {
            lastFuseTime = currentFuseTime;
            if (isIgnited()) {
                setFuseSpeed(1);
            }
            int fuseSpeed = getFuseSpeed();
            if (fuseSpeed > 0 && currentFuseTime == 0) {
                playSound(SoundEvents.ENTITY_CREEPER_PRIMED, 1.0f, 0.5f);
                emitGameEvent(GameEvent.PRIME_FUSE);
            }
            currentFuseTime = Math.max(0, currentFuseTime + fuseSpeed);
            if (currentFuseTime >= fuseTime) {
                currentFuseTime = fuseTime;
                explode();
            }

            lastHugTime = hugTime;

            if (!isTamed() && !Guest.of(this).hasHost()) {
                if (isConverting()) {
                    if (++hugTime >= 100) {
                        if (!getEntityWorld().isClient()) {
                            setOwner(getCreature().getCarrierId().map(getEntityWorld()::getPlayerByUuid).orElse(null));
                            getEntityWorld().sendEntityStatus(this, EntityStatuses.ADD_POSITIVE_PLAYER_REACTION_PARTICLES);
                        }
                    }

                    if (hugTime % 5 == 0) {
                        playHurtSound(getDamageSources().generic());
                    }
                } else {
                    hugTime = 0;
                    if (!getEntityWorld().isClient()) {
                        convertTo(EntityType.CREEPER, EntityConversionContext.create(this, true, true), entity -> {
                            discard();
                            getEntityWorld().spawnEntity(entity);
                        });
                    }
                }
            } else {
                if (random.nextInt(30) == 0) {
                    spawnHeart();
                }
                hugTime = 0;
            }
        }

        super.tick();
    }

    @Override
    public void tickMovement() {
        super.tickMovement();

        if (getEntityWorld() instanceof ServerWorld sw) {
            tickAngerLogic(sw, true);
        }
    }

    private void spawnHeart() {
        getEntityWorld().addParticleClient(ParticleTypes.HEART, random.nextTriangular(getX(), 0.5), getY() + getHeight(), random.nextTriangular(getZ(), 0.5), 0, 0, 0);
    }

    private Creature getCreature() {
        return Equine.<FriendlyCreeperEntity, Creature>of(this, c -> c instanceof Creature).get();
    }

    public boolean isConverting() {
        return !isTamed() && getCreature().isBeingCarried();
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target instanceof GoatEntity) {
            return;
        }
        super.setTarget(target);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_CREEPER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_CREEPER_DEATH;
    }

    @Override
    public boolean onKilledOther(ServerWorld world, LivingEntity other, DamageSource damageSource) {
        if (this.shouldDropLoot(world) && this.isCharged() && !headsDropped) {
            other.generateLoot(world, damageSource, false, LootTables.ROOT_CHARGED_CREEPER, stack -> {
                other.dropStack(world, stack);
                headsDropped = true;
            });
        }

        return super.onKilledOther(world, other, damageSource);
    }

    @Override
    public boolean tryAttack(ServerWorld world, Entity target) {
        return true;
    }

    public boolean isCharged() {
        return dataTracker.get(CHARGED);
    }

    public float getClientFuseTime(float timeDelta) {
        return MathHelper.lerp(timeDelta, (float)lastFuseTime, (float)currentFuseTime) / (fuseTime - 2)
             + MathHelper.lerp(timeDelta, (float)lastHugTime, (float)hugTime) / 98F;
    }

    public int getFuseSpeed() {
        return dataTracker.get(FUSE_SPEED);
    }

    public void setFuseSpeed(int fuseSpeed) {
        dataTracker.set(FUSE_SPEED, fuseSpeed);
    }

    @Override
    public void onStruckByLightning(ServerWorld world, LightningEntity lightning) {
        super.onStruckByLightning(world, lightning);
        dataTracker.set(CHARGED, true);
    }


    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return stack.isOf(Items.GUNPOWDER);
    }

    @Override
    public ActionResult interactMob(PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);

        if (stack.isEmpty() && isOwner(player)) {
            setSitting(!isSitting());
            setInSittingPose(isSitting());
            return ActionResult.SUCCESS;
        }

        if (stack.isIn(ItemTags.CREEPER_IGNITERS)) {
            SoundEvent soundEvent = stack.isOf(Items.FIRE_CHARGE) ? SoundEvents.ITEM_FIRECHARGE_USE : SoundEvents.ITEM_FLINTANDSTEEL_USE;
            getEntityWorld().playSound(player, getX(), getY(), getZ(), soundEvent, getSoundCategory(), 1, random.nextFloat() * 0.4f + 0.8f);

            if (!getEntityWorld().isClient()) {
                ignite();
                if (!stack.isDamageable()) {
                    stack.decrement(1);
                } else {
                    stack.damage(1, player, hand);
                }
            }

            return ActionResult.SUCCESS;
        }

        if (stack.isOf(Items.GUNPOWDER) && getHealth() < getMaxHealth()) {
            getEntityWorld().playSound(player, getX(), getY(), getZ(), SoundEvents.ENTITY_CAT_EAT, getSoundCategory(), 1, random.nextFloat() * 0.4f + 0.8f);

            currentFuseTime = fuseTime - 1;
            if (!getEntityWorld().isClient()) {
                heal(3);
                getEntityWorld().sendEntityStatus(this, EntityStatuses.ADD_POSITIVE_PLAYER_REACTION_PARTICLES);
                if (!stack.isDamageable()) {
                    stack.decrement(1);
                } else {
                    stack.damage(1, player, hand);
                }
            }

            return ActionResult.SUCCESS;
        }

        return super.interactMob(player, hand);
    }

    private void explode() {
        if (!getEntityWorld().isClient()) {
            dead = true;
            getEntityWorld().createExplosion(this, getX(), getY(), getZ(), getExplosionRadius(), World.ExplosionSourceType.MOB);
            discard();
            spawnEffectsCloud();
        }
    }

    @Override
    public boolean canExplosionDestroyBlock(Explosion explosion, BlockView world, BlockPos pos, BlockState state, float explosionPower) {
        return false;
    }

    private float getExplosionRadius() {
        return explosionRadius * (isCharged() ? 2 : 1);
    }

    private void spawnEffectsCloud() {
        Collection<StatusEffectInstance> effects = getStatusEffects();
        if (!effects.isEmpty()) {
            AreaEffectCloudEntity cloud = new AreaEffectCloudEntity(getEntityWorld(), getX(), getY(), getZ());
            cloud.setRadius(2.5f);
            cloud.setRadiusOnUse(-0.5f);
            cloud.setWaitTime(10);
            cloud.setDuration(cloud.getDuration() / 2);
            cloud.setRadiusGrowth(-cloud.getRadius() / cloud.getDuration());
            effects.forEach(effect -> cloud.addEffect(new StatusEffectInstance(effect)));
            getEntityWorld().spawnEntity(cloud);
        }
    }

    public boolean isIgnited() {
        return dataTracker.get(IGNITED);
    }

    public void ignite() {
        dataTracker.set(IGNITED, true);
        FleeExplosionGoal.notifySurroundings(this, getExplosionRadius());
    }

    @Override
    public PassiveEntity createChild(ServerWorld world, PassiveEntity partner) {
        FriendlyCreeperEntity child = (FriendlyCreeperEntity)getType().create(world, SpawnReason.BREEDING);
        var owner = getOwnerReference();
        if (owner != null) {
            child.setOwner(owner);
            child.setTamed(true, true);
        }
        return child;
    }


    @Override
    public long getAngerEndTime() {
        return dataTracker.get(ANGER_TIME);
    }

    @Override
    public void setAngerEndTime(long angerEndTime) {
        dataTracker.set(ANGER_TIME, angerEndTime);
    }

    @Override
    public void setAngryAt(@Nullable LazyEntityReference<LivingEntity> angryAt) {
        angerTarget = angryAt;
    }


    @Override
    public @Nullable LazyEntityReference<LivingEntity> getAngryAt() {
        return angerTarget;
    }

    @Override
    public void chooseRandomAngerTime() {
        setAngerEndTime(ANGER_TIME_RANGE.get(random));
    }

    class IgniteGoal extends Goal {
        @Nullable
        private LivingEntity target;

        public IgniteGoal() {
            this.setControls(EnumSet.of(Goal.Control.MOVE));
        }

        @Override
        public boolean canStart() {
            LivingEntity livingEntity = getTarget();
            return getFuseSpeed() > 0 || livingEntity != null && squaredDistanceTo(livingEntity) < 9.0;
        }

        @Override
        public void start() {
            getNavigation().stop();
            target = getTarget();
        }

        @Override
        public void stop() {
            target = null;
        }

        @Override
        public boolean shouldRunEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (target == null) {
                setFuseSpeed(-1);
                return;
            }
            if (squaredDistanceTo(target) > 49.0) {
                setFuseSpeed(-1);
                return;
            }
            if (!getVisibilityCache().canSee(target)) {
                setFuseSpeed(-1);
                return;
            }
            setFuseSpeed(1);
        }
    }

    class EscapeGoal extends EscapeDangerGoal {

        public EscapeGoal(double speed) {
            super(FriendlyCreeperEntity.this, speed);
        }

        @Override
        protected boolean isInDanger() {
            return mob.shouldEscapePowderSnow() || mob.isOnFire();
        }
    }
}
