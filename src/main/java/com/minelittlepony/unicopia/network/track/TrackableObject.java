package com.minelittlepony.unicopia.network.track;

import java.util.Optional;
import io.netty.buffer.ByteBuf;
import net.minecraft.registry.DynamicRegistryManager;

public interface TrackableObject<T extends TrackableObject<T>> extends Writeable {
    Status getStatus();

    default Optional<? extends ByteBuf> write(Status status, DynamicRegistryManager lookup) {
        if (status == Status.NEW || status == Status.UPDATED) {
            return Optional.of(write(lookup));
        }
        return Optional.empty();
    }

    void discard(boolean immediate);

    void copyTo(T destination);

    public enum Status {
        DEFAULT,
        NEW,
        UPDATED,
        REMOVED
    }
}
