package com.minelittlepony.unicopia.ability.magic.spell;

import com.minelittlepony.unicopia.InteractionManager;
import com.minelittlepony.unicopia.USounds;
import com.minelittlepony.unicopia.ability.Abilities;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.SpellSpawnPacket;
import com.minelittlepony.unicopia.ability.magic.spell.effect.*;
import com.minelittlepony.unicopia.client.render.PlayerPoser.Animation;
import com.minelittlepony.unicopia.client.render.PlayerPoser.Animation.Recipient;
import com.minelittlepony.unicopia.entity.Living;
import com.minelittlepony.unicopia.entity.player.MagicReserves.Bar;
import com.minelittlepony.unicopia.entity.player.Pony;
import com.minelittlepony.unicopia.network.track.DataTracker;
import com.minelittlepony.unicopia.network.track.TrackableDataType;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.BlockView;
import net.minecraft.world.World.ExplosionSourceType;
import net.minecraft.world.event.GameEvent;
import net.minecraft.world.explosion.Explosion;
import net.minecraft.world.explosion.ExplosionBehavior;

/**
 * Internal.
 * <p>
 * Used by the Rage ability.
 */
public class RageAbilitySpell extends AbstractSpell {
    private int age;
    private final DataTracker.Entry<Integer> ticksExtenguishing = dataTracker.startTracking(TrackableDataType.INT, 0);
    private final DataTracker.Entry<Integer> ticksToExtenguish = dataTracker.startTracking(TrackableDataType.INT, 0);

    public RageAbilitySpell(CustomisedSpellType<?> type) {
        super(type);
        setHidden(true);
    }

    public void setExtenguishing() {
        ticksToExtenguish.set(ticksToExtenguish.get() + 15);
    }

    @Override
    public boolean tick(Caster<?> source, Situation situation) {

        if (situation != Situation.BODY || source.asEntity().isRemoved() || !source.canUse(Abilities.RAGE)) {
            return false;
        }

        if (source.asEntity().isTouchingWaterOrRain() || source.asEntity().isFrozen() || ticksToExtenguish.get() > 0) {
            ticksExtenguishing.set(ticksExtenguishing.get() + 1);
            source.playSound(USounds.Vanilla.ENTITY_GENERIC_EXTINGUISH_FIRE, 1);
            source.spawnParticles(ParticleTypes.CLOUD, 12);
        } else {
            ticksExtenguishing.set(0);
        }

        if (ticksToExtenguish.get() > 0) {
            ticksToExtenguish.set(ticksToExtenguish.get() - 1);
        }

        if (ticksExtenguishing.get() > 10) {
            return false;
        }

        BlockPos pos = source.getOrigin();

        if (!source.isClient()) {
            if (age == 0) {
                source.asWorld().createExplosion(source.asEntity(), source.asWorld().getDamageSources().create(DamageTypes.FIREBALL, source.asEntity()), new ExplosionBehavior(){
                    @Override
                    public boolean canDestroyBlock(Explosion explosion, BlockView world, BlockPos pos, BlockState state, float power) {
                        return false;
                    }
                }, source.getOriginVector(), 3, true, ExplosionSourceType.MOB);

                if (source instanceof Pony pony) {
                    pony.setAnimation(Animation.ARMS_UP, Recipient.ANYONE, 12);
                }
                source.playSound(USounds.ENTITY_PLAYER_KIRIN_RAGE, 2F, 0.1F);
                source.asEntity().emitGameEvent(GameEvent.EXPLODE);
            }

            if (source.asEntity().isOnGround() && source.asWorld().isAir(pos) && age % 10 == 0) {
                source.asWorld().setBlockState(pos, Blocks.FIRE.getDefaultState());
            }

            if (source instanceof Pony pony) {
                if (pony.asEntity().getAttackCooldownProgress(0) == 0) {
                    LivingEntity adversary = pony.asEntity().getPrimeAdversary();
                    if (adversary != null) {
                        adversary.setOnFireFor(10);
                    }
                }
            }
        } else {
            if (age % 5 == 0) {
                source.spawnParticles(ParticleTypes.LAVA, 4);
                if (source instanceof Pony pony && !pony.asEntity().handSwinging) {
                    source.subtractEnergyCost(Math.min(12, 3 + source.asEntity().getVelocity().length() * 0.1));
                }
            }
        }

        if (source instanceof Pony pony) {
            if (pony.isClientPlayer() && (age == 0 || pony.asEntity().getAttackCooldownProgress(0) == 0)) {
                InteractionManager.getInstance().playLoopingSound(source.asEntity(), InteractionManager.SOUND_KIRIN_RAGE, source.asWorld().random.nextLong());
            }

            Bar energyBar = pony.getMagicalReserves().getEnergy();
            var energy = Math.min(1.01F, 0.5F + (age / 1000F));
            float newEnergy = energyBar.get() + energy;
            energyBar.set(Math.min(1.9F + MathHelper.sin(age / 3F) * 1.7F, newEnergy));

            float charge = pony.getMagicalReserves().getCharge().get();
            float cost = 1 + age / 1000F;
            if (charge > cost) {
                pony.getMagicalReserves().getCharge().add(-cost);
            } else {
                pony.getMagicalReserves().getMana().add(-cost);
            }
            if (pony.getMagicalReserves().getMana().get() <= 0) {
                return false;
            }
        }

        if (source.asWorld().hasRain(pos.up()) && source.asWorld().random.nextInt(15) == 0) {
            source.playSound(USounds.Vanilla.ENTITY_GENERIC_EXTINGUISH_FIRE, 0.3F);
            source.spawnParticles(ParticleTypes.CLOUD, 3);
        }

        if (++age < 2 && source instanceof Living l) {
            l.setInvulnerabilityTicks(25);
        }
        return true;
    }

    @Override
    public SpellSpawnPacket createSpawnPacket() {
        return new SpellSpawnPacket(this, age);
    }

    @Override
    public void onSpawn(SpellSpawnPacket packet) {
        super.onSpawn(packet);
        age = packet.age();
    }

    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        super.toNBT(compound, lookup);
        compound.putInt("age", age);
        compound.putInt("ticksExtenguishing", ticksExtenguishing.get());
        compound.putInt("ticksToExtenguish", ticksToExtenguish.get());
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        super.fromNBT(compound, lookup);
        age = compound.getInt("age", 0);
        ticksExtenguishing.set(compound.getInt("ticksExtenguishing", 0));
        ticksToExtenguish.set(compound.getInt("ticksToExtenguish", 0));
    }
}
