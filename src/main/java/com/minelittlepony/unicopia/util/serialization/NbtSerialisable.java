package com.minelittlepony.unicopia.util.serialization;

import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.MapCodec;

import net.minecraft.nbt.*;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;

public interface NbtSerialisable extends Persistable {
    /**
     * Called to save this to nbt to persist state on file or to transmit over the network
     *
     * @param compound  Compound tag to write to.
     */
    @Deprecated
    void toNBT(NbtCompound compound, WrapperLookup lookup);

    /**
     * Called to load this state from nbt
     *
     * @param compound  Compound tag to read from.
     */
    @Deprecated
    void fromNBT(NbtCompound compound, WrapperLookup lookup);

    @Override
    default void read(ReadView input) {
        fromNBT(input.read(MapCodec.assumeMapUnsafe(NbtCompound.CODEC)).orElseGet(NbtCompound::new), input.getRegistries());
    }

    @Override
    default void write(WriteView output) {
        NbtCompound nbt = new NbtCompound();
        nbt.forEach((key, element) -> {
            output.put(key, Codec.PASSTHROUGH, new Dynamic<>(NbtOps.INSTANCE, element));
        });
    }

    @Deprecated
    default NbtCompound toNBT(WrapperLookup lookup) {
        NbtCompound compound = new NbtCompound();
        toNBT(compound, lookup);
        return compound;
    }

    @Deprecated
    static NbtCompound subTag(String name, NbtCompound parent) {
        NbtCompound child = new NbtCompound();
        parent.put(name, child);
        return child;
    }

    @Deprecated
    static NbtCompound subTag(String name, NbtCompound parent, Consumer<NbtCompound> writer) {
        writer.accept(subTag(name, parent));
        return parent;
    }

    @Deprecated
    static <K, V> Map<K, V> readMap(NbtCompound nbt, Function<String, K> keyFunction, BiFunction<K, NbtElement, V> valueFunction) {
        return nbt.getKeys().stream().map(k -> {
            K key = keyFunction.apply(k);
            if (key == null) {
                return null;
            }
            V value = valueFunction.apply(key, nbt.get(k));
            if (value == null) {
                return null;
            }
            return Map.entry(key, value);
        })
        .filter(Objects::nonNull)
        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Deprecated
    static <K, V> NbtCompound writeMap(Map<K, V> map, Function<K, String> keyFunction, Function<V, ? extends NbtElement> valueFunction) {
        return writeMap(new NbtCompound(), map, keyFunction, valueFunction);
    }

    @Deprecated
    private static <K, V> NbtCompound writeMap(NbtCompound nbt, Map<K, V> map, Function<K, String> keyFunction, Function<V, ? extends NbtElement> valueFunction) {
        map.forEach((k, v) -> nbt.put(keyFunction.apply(k), valueFunction.apply(v)));
        return nbt;
    }
}
