package com.minelittlepony.unicopia.ability.data;

import com.minelittlepony.unicopia.util.MeteorlogicalUtil;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;

public record SkyHit(Rot rot, MeteorlogicalUtil.CelestialCollissionResult hit) implements Hit {
    public static final PacketCodec<PacketByteBuf, SkyHit> CODEC = PacketCodec.tuple(
            Rot.CODEC, SkyHit::rot,
            MeteorlogicalUtil.CelestialCollissionResult.PACKET_CODEC, SkyHit::hit,
            SkyHit::new
    );
}
