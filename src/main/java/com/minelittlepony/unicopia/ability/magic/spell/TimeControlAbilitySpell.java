package com.minelittlepony.unicopia.ability.magic.spell;

import com.minelittlepony.unicopia.ability.Abilities;
import com.minelittlepony.unicopia.ability.data.SkyHit;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.spell.effect.*;
import com.minelittlepony.unicopia.server.world.UGameRules;
import com.minelittlepony.unicopia.server.world.UnicopiaWorldProperties;
import com.minelittlepony.unicopia.util.MeteorlogicalUtil;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.server.world.ServerWorld;

/**
 * Internal.
 * <p>
 * Used by the time change ability
 */
public class TimeControlAbilitySpell extends AbstractSpell {
    private float initialSkyPitch;
    private float initialSkyYaw;

    private boolean east;
    private boolean targetEast;

    public TimeControlAbilitySpell(CustomisedSpellType<?> type) {
        super(type);
        setHidden(true);
    }

    @Override
    public boolean tick(Caster<?> source, Situation situation) {

        if (situation != Situation.BODY || !source.canUse(Abilities.TIME)) {
            return false;
        }


        if (source.asWorld() instanceof ServerWorld sw) {
            if (!sw.getGameRules().getValue(UGameRules.DO_TIME_MAGIC)) {
                return false;
            }
            update(sw, source.asEntity().getPitch(1), source.asEntity().getHeadYaw());
        }
        return source.subtractEnergyCost(2);
    }

    public void setupInitialState(ServerWorld sw, SkyHit hit) {
        east = hit.hit().east();
        targetEast = hit.hit().targetEast();

        float skyYaw = MeteorlogicalUtil.getTangentialSkyAngle(sw);

        initialSkyPitch = (MeteorlogicalUtil.getRawSunAngle(sw) * MeteorlogicalUtil.DEGREES_PER_DAY) - MeteorlogicalUtil.entityRotationToSunAngle(hit.rot().pitch(), hit.rot().yaw() + skyYaw);
        initialSkyYaw = hit.hit().type() == MeteorlogicalUtil.CelestialCollissionResult.HitType.NONE ? -1 : MeteorlogicalUtil.wrapPositiveDegrees(skyYaw + hit.rot().yaw());
        update(sw, hit.rot().pitch(), hit.rot().yaw());
    }

    public void update(ServerWorld sw, float pitch, float yaw) {
        float sunAngle = MeteorlogicalUtil.pitchToSunAngle(pitch, east == targetEast);

        sw.setTimeOfDay(MeteorlogicalUtil.sunAngleToDayTime(sunAngle));
        sw.getServer().sendTimeUpdatePackets();

        UnicopiaWorldProperties.forWorld(sw).setTangentalSkyAngle(sw, MeteorlogicalUtil.wrapPositiveDegrees(initialSkyYaw < 0 ? 180 - yaw + (east == targetEast ? 90 : -90) : initialSkyYaw - yaw));
    }

    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        super.toNBT(compound, lookup);
        compound.putFloat("initialSkyPitch", initialSkyPitch);
        compound.putFloat("initialSkyYaw", initialSkyYaw);
        compound.putBoolean("east", east);
        compound.putBoolean("targetEast", targetEast);
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        super.fromNBT(compound, lookup);
        initialSkyPitch = compound.getFloat("initialSkyPitch", 0);
        initialSkyYaw = compound.getFloat("initialSkyYaw", 0);
        east = compound.getBoolean("east", false);
        targetEast = compound.getBoolean("targetEast", false);
    }
}
