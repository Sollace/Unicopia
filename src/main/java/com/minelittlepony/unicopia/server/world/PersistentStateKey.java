package com.minelittlepony.unicopia.server.world;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import com.minelittlepony.unicopia.util.Untyped;
import com.mojang.serialization.Codec;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;

public record PersistentStateKey<T extends PersistentState> (
        Identifier id,
        PersistentStateType<? super T> key,
        BiFunction<World, ? super T, T> mapper
    ) {

    public PersistentStateKey(Identifier id, Codec<T> codec, Supplier<T> factory) {
        this(id, new PersistentStateType<>(
                id.toUnderscoreSeparatedString(),
                factory,
                codec,
                DataFixTypes.LEVEL
        ), (w, t) -> t);
    }

    public T get(WorldView world) {
        if (world instanceof ServerWorld sw) {
            return mapper().apply(sw, Untyped.cast(WorldAccessable.bindWorld(sw, sw.getPersistentStateManager().getOrCreate(key))));
        }

        return mapper().apply((World)world, Untyped.cast(WorldAccessable.bindWorld((World)world, ClientInstance.of((World)world, id, key.constructor()).instance())));
    }

    public interface WorldAccessable {
        void setWorld(World w);

        static <T> T bindWorld(World world, T t) {
            if (t instanceof WorldAccessable w) {
                w.setWorld(world);
            }
            return t;
        }
    }

    record ClientInstance<T extends PersistentState>(WeakReference<World> world, T instance) {
        private static final Map<Identifier, ClientInstance<?>> INSTANCES = new HashMap<>();

        public static <T extends PersistentState> ClientInstance<T> of(World world, Identifier id, Supplier<T> factory) {
            return Untyped.cast(INSTANCES.compute(id, (i, instance) -> {
                if (instance == null || !instance.matches(world)) {
                    return new ClientInstance<>(world, factory);
                }
                return instance;
            }));
        }

        public ClientInstance(World world, Supplier<T> factory) {
            this(new WeakReference<>(world), factory.get());
        }

        public boolean matches(World world) {
            return world().get() == world;
        }
    }
}
