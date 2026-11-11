package com.minelittlepony.unicopia.ability.magic;

import java.util.Optional;
import java.util.UUID;

import com.minelittlepony.unicopia.ability.magic.spell.Spell;
import com.minelittlepony.unicopia.ability.magic.spell.effect.CustomisedSpellType;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.Uuids;

public record SpellSpawnPacket(CustomisedSpellType<?> type, UUID id, int age, long[] extraData, Optional<SpellSpawnPacket> delegate) {
    public static final PacketCodec<RegistryByteBuf, SpellSpawnPacket> PACKET_CODEC = PacketCodec.recursive(self -> {
        return PacketCodec.tuple(
                CustomisedSpellType.PACKET_CODEC, SpellSpawnPacket::type,
                Uuids.PACKET_CODEC, SpellSpawnPacket::id,
                PacketCodecs.INTEGER, SpellSpawnPacket::age,
                PacketCodecs.LONG_ARRAY, SpellSpawnPacket::extraData,
                PacketCodecs.optional(self), SpellSpawnPacket::delegate,
                SpellSpawnPacket::new
        );
    });

    public SpellSpawnPacket(Spell spell) {
        this(spell.getTypeAndTraits(), spell.getUuid(), 0, new long[0], Optional.empty());
    }

    public SpellSpawnPacket(Spell spell, int age) {
        this(spell, age, new long[0]);
    }

    public SpellSpawnPacket(Spell spell, int age, long extraData) {
        this(spell, age, new long[] { extraData });
    }

    public SpellSpawnPacket(Spell spell, int age, long[] extraData) {
        this(spell.getTypeAndTraits(), spell.getUuid(), age, extraData, Optional.empty());
    }

    public SpellSpawnPacket withNested(SpellSpawnPacket nested) {
        return new SpellSpawnPacket(type(), id(), age(), extraData(), Optional.of(nested));
    }
}
