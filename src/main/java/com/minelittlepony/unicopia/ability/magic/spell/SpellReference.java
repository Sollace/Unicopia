package com.minelittlepony.unicopia.ability.magic.spell;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.SpellPredicate;
import com.minelittlepony.unicopia.network.track.Writeable;
import com.minelittlepony.unicopia.util.serialization.NbtSerialisable;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;

public final class SpellReference<T extends Spell> implements NbtSerialisable, Writeable {
    @Nullable
    private transient T spell;

    @Nullable
    public T get() {
        return spell == null || spell.isDead() ? null : spell;
    }

    public void set(T spell) {
        set(spell, null);
    }

    public boolean set(T spell, @Nullable Caster<?> owner) {
        spell = spell == null || spell.isDead() ? null : spell;
        if (spell == this.spell) {
            return false;
        }
        T oldValue = this.spell;
        this.spell = spell;
        if (owner != null && oldValue != null && (spell == null || !oldValue.getUuid().equals(spell.getUuid()))) {
            oldValue.destroy(owner);
        }
        return true;
    }

    public boolean equalsOrContains(UUID id) {
        @Nullable T spell = get();
        return spell != null && spell.equalsOrContains(id);
    }

    @SuppressWarnings("unchecked")
    public <V extends Spell> Stream<V> findMatches(SpellPredicate<V> predicate) {
        @Nullable T spell = get();
        return spell != null ? (predicate == null ? Stream.of((V)spell) : spell.findMatches(predicate)) : Stream.empty();
    }

    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        Spell.writeNbt(compound, spell, lookup);
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        if (spell == null || !Objects.equals(Spell.getUuid(compound), spell.getUuid())) {
            spell = Spell.<T>readNbt(Optional.of(compound), lookup).orElse(null);
        } else  {
            spell.fromNBT(compound, lookup);
        }
    }

    @Override
    public void read(RegistryByteBuf buffer) {
        buffer.readOptional(RegistryByteBuf::readNbt).ifPresentOrElse(
                nbt -> fromNBT(nbt, buffer.getRegistryManager()),
                () -> spell = null
        );
    }

    @Override
    public void write(RegistryByteBuf buffer) {
        buffer.writeOptional(Spell.writeNbt(spell, buffer.getRegistryManager()), RegistryByteBuf::writeNbt);
    }
}
