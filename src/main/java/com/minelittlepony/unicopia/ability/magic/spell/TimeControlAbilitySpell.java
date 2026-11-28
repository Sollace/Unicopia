package com.minelittlepony.unicopia.ability.magic.spell;

import com.minelittlepony.unicopia.ability.Abilities;
import com.minelittlepony.unicopia.ability.data.Rot;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.spell.effect.*;
import com.minelittlepony.unicopia.server.world.UGameRules;
import com.minelittlepony.unicopia.server.world.UnicopiaWorldProperties;
import com.minelittlepony.unicopia.util.MeteorlogicalUtil;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;

/**
 * Internal.
 * <p>
 * Used by the time change ability
 */
public class TimeControlAbilitySpell extends AbstractSpell {

    private boolean initilized;

    private float sunAngleOffset;
    private float angleOffset;

    public TimeControlAbilitySpell(CustomisedSpellType<?> type) {
        super(type);
        setHidden(true);
    }

    @Override
    public boolean tick(Caster<?> source, Situation situation) {

        if (!source.asWorld().getServer().getGameRules().getBoolean(UGameRules.DO_TIME_MAGIC) || situation != Situation.BODY || !source.canUse(Abilities.TIME)) {
            return false;
        }

        update(source, Rot.of(source));
        return source.subtractEnergyCost(2);
    }

    public void update(Caster<?> source, Rot rotation) {
        if (!(source.asWorld() instanceof ServerWorld sw)) {
            return;
        }
        if (!sw.getGameRules().getBoolean(UGameRules.DO_TIME_MAGIC)) {
            return;
        }

        float tangentalSkyAngle = MeteorlogicalUtil.getTangentialSkyAngle(sw);
        float yaw = MeteorlogicalUtil.wrapPositiveDegrees(-(rotation.yaw() + 90));
        float sunAngle = MeteorlogicalUtil.entityRotationToSunAngle(rotation.pitch(), yaw + tangentalSkyAngle);

        if (!initilized) {
            initilized = true;
            sunAngleOffset = MathHelper.subtractAngles(sunAngle, sw.getSkyAngle(0) * MeteorlogicalUtil.DEGREES_PER_DAY);
            angleOffset = MathHelper.subtractAngles(yaw, tangentalSkyAngle);
        }

        sw.setTimeOfDay(MeteorlogicalUtil.sunAngleToDayTime(sunAngle + sunAngleOffset));
        sw.getServer().sendTimeUpdatePackets();

        UnicopiaWorldProperties.forWorld(sw).setTangentalSkyAngle(sw, angleOffset + yaw);
    }

    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        super.toNBT(compound, lookup);
        compound.putBoolean("initilized", initilized);
        compound.putFloat("sunAngleOffset", sunAngleOffset);
        compound.putFloat("angleOffset", angleOffset);
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        super.fromNBT(compound, lookup);
        initilized = compound.getBoolean("initilized", false);
        sunAngleOffset = compound.getFloat("sunAngleOffset", 0);
        angleOffset = compound.getFloat("angleOffset", 0);
    }
}
