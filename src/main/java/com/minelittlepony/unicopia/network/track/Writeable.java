package com.minelittlepony.unicopia.network.track;

import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.registry.DynamicRegistryManager;

public interface Writeable {
    void read(RegistryByteBuf buffer);

    void write(RegistryByteBuf buffer);

    default RegistryByteBuf write(DynamicRegistryManager lookup) {
        RegistryByteBuf buffer = new RegistryByteBuf(Unpooled.buffer(), lookup);
        write(buffer);
        return buffer;
    }
}
