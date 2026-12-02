package com.minelittlepony.unicopia.ability;

import java.util.Optional;

import com.minelittlepony.unicopia.Race;
import com.minelittlepony.unicopia.ability.data.SkyHit;
import com.minelittlepony.unicopia.ability.data.Rot;
import com.minelittlepony.unicopia.ability.magic.spell.CastingMethod;
import com.minelittlepony.unicopia.ability.magic.spell.TimeControlAbilitySpell;
import com.minelittlepony.unicopia.ability.magic.spell.effect.SpellType;
import com.minelittlepony.unicopia.entity.player.Pony;
import com.minelittlepony.unicopia.server.world.UGameRules;
import com.minelittlepony.unicopia.util.MeteorlogicalUtil;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;

public class TimeChangeAbility implements Ability<SkyHit> {

    @Override
    public boolean canUse(Race.Composite race) {
        return canUse(race.physical()) || race.pseudo() == Race.UNICORN;
    }

    @Override
    public int getCooldownTime(Pony player) {
        return 2;
    }

    @Override
    public int getWarmupTime(Pony player) {
        return 20;
    }

    @Override
    public double getCostEstimate(Pony player) {
        return 2;
    }

    @Override
    public PacketCodec<? super RegistryByteBuf, SkyHit> getSerializer() {
        return SkyHit.CODEC;
    }

    @Override
    public Optional<SkyHit> prepare(Pony player) {
        Rot rot = Rot.of(player);
        return Optional.of(new SkyHit(rot, MeteorlogicalUtil.CelestialCollissionResult.of(player.asWorld(), rot.pitch(), rot.yaw())));
    }

    @Override
    public boolean apply(Pony player, SkyHit data) {
        if (!player.asWorld().getServer().getGameRules().getBoolean(UGameRules.DO_TIME_MAGIC)) {
            return false;
        }

        if (!player.subtractEnergyCost(2)) {
            return false;
        }

        if (!player.getSpellSlot().removeWhere(SpellType.TIME_CONTROL)) {
            data.rot().applyTo(player);
            TimeControlAbilitySpell spell = SpellType.TIME_CONTROL.withTraits().apply(player, CastingMethod.INNATE);
            spell.setupInitialState(player.asServerWorld(), data);
        }

        return true;
    }

    @Override
    public void warmUp(Pony player, AbilitySlot slot) {

    }

    @Override
    public void coolDown(Pony player, AbilitySlot slot) {
    }
}
