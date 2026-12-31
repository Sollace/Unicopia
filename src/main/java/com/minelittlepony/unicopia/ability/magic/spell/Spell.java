package com.minelittlepony.unicopia.ability.magic.spell;

import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.include.com.google.common.base.Objects;

import com.minelittlepony.unicopia.Affinity;
import com.minelittlepony.unicopia.Unicopia;
import com.minelittlepony.unicopia.ability.magic.Affine;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.SpellPredicate;
import com.minelittlepony.unicopia.ability.magic.SpellSpawnPacket;
import com.minelittlepony.unicopia.ability.magic.spell.effect.CustomisedSpellType;
import com.minelittlepony.unicopia.ability.magic.spell.effect.SpellType;
import com.minelittlepony.unicopia.network.track.DataTracker;
import com.minelittlepony.unicopia.server.world.Ether;
import com.minelittlepony.unicopia.util.Untyped;
import com.minelittlepony.unicopia.util.serialization.NbtSerialisable;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.util.Util;
import net.minecraft.util.Uuids;

/**
 * Interface for a magic spells
 */
public interface Spell extends NbtSerialisable, Affine {
    /**
     * Returns the full type that describes this spell.
     */
    CustomisedSpellType<?> getTypeAndTraits();

    @Nullable
    DataTracker getDataTracker();

    default void onTrackedDataUpdate(DataTracker.Entry<?> entry) {

    }

    default boolean isOf(SpellType<?> type) {
        return getTypeAndTraits().type() == type;
    }

    @Override
    default Affinity getAffinity() {
        return getTypeAndTraits().type().getAffinity();
    }

    /**
     * The unique id of this particular spell instance.
     */
    UUID getUuid();

    /**
     * Determines whether this spell is a valid surrogate for the given spell's id.
     */
    default boolean equalsOrContains(UUID id) {
        return Objects.equal(getUuid(), id);
    }

    /**
     * Returns an optional containing the spell that matched the given predicate.
     */
    @SuppressWarnings("unchecked")
    default <T extends Spell> Stream<T> findMatches(SpellPredicate<T> predicate) {
        return predicate == null || predicate.test(this) ? Stream.of((T)this) : Stream.empty();
    }

    /**
     * Sets this effect as dead.
     */
    void setDead();

    /**
     * Returns true if this spell is dead, and must be cleaned up.
     */
    boolean isDead();

    boolean isDying();

    /**
     * Applies this spell to the supplied caster.
     * @param caster    The caster to apply the spell to
     */
    default boolean apply(Caster<?> caster) {
        caster.getSpellSlot().put(this);
        Ether.get(caster.asWorld()).getOrCreate(this, caster);
        return true;
    }

    /**
     * Gets the default form of this spell used to apply to a caster.
     * @param caster    The caster currently fueling this spell
     */
    @Nullable
    default Spell prepareForCast(Caster<?> caster, CastingMethod method) {
        return method == CastingMethod.STAFF ? toThrowable() : this;
    }

    /**
     * Called to generate this spell's effects.
     * @param caster    The caster currently fueling this spell
     * @param situation The situation in which the spell is being applied.
     */
    boolean tick(Caster<?> caster, Situation situation);

    /**
     * Called on spells that are actively dying to update any post-death animations before removal.
     * @param caster    The caster currently fueling this spell
     */
    void tickDying(Caster<?> caster);

    boolean isHidden();

    void setHidden(boolean hidden);

    /**
     * Called when a gem is destroyed.
     */
    void destroy(Caster<?> caster);

    /**
     * Converts this spell into a placeable spell.
     */
    default PlacementControlSpell toPlaceable() {
        return new PlacementControlSpell(this);
    }

    /**
     * Converts this spell into a throwable spell.
     * @return
     */
    default ThrowableSpell toThrowable() {
        return new ThrowableSpell(this);
    }

    default SpellSpawnPacket createSpawnPacket() {
        return new SpellSpawnPacket(this);
    }

    void onSpawn(SpellSpawnPacket packet);

    @Nullable
    static <T extends Spell> Optional<T> readNbt(Optional<NbtCompound> compound, WrapperLookup lookup) {
        try {
            return compound
                    .flatMap(c -> c.decode(CustomisedSpellType.CODEC, lookup.getOps(NbtOps.INSTANCE)))
                    .map(i -> i.create(compound.get(), lookup))
                    .map(Untyped::cast);
        } catch (Exception e) {
            Unicopia.LOGGER.error("Invalid spell nbt {}", e);
        }

        return Optional.empty();
    }

    static UUID getUuid(@Nullable NbtCompound compound) {
        return compound.get("uuid", Uuids.CODEC).orElse(Util.NIL_UUID);
    }

    static Optional<NbtCompound> writeNbt(@Nullable Spell effect, WrapperLookup lookup) {
        if (effect != null && !effect.isDead()) {
            NbtCompound compound = new NbtCompound();
            effect.toNBT(compound, lookup);
            compound.copyFromCodec(CustomisedSpellType.codec(), lookup.getOps(NbtOps.INSTANCE), effect.getTypeAndTraits());
            return Optional.of(compound);
        }
        return Optional.empty();
    }

    static boolean writeNbt(NbtCompound compound, @Nullable Spell effect, WrapperLookup lookup) {
        if (effect == null) {
            return false;
        }
        effect.toNBT(compound, lookup);
        compound.copyFromCodec(CustomisedSpellType.codec(), lookup.getOps(NbtOps.INSTANCE), effect.getTypeAndTraits());
        return true;
    }

    static <T extends Spell> Spell copy(T spell, WrapperLookup lookup) {
        return readNbt(writeNbt(spell, lookup), lookup).orElse(null);
    }
}
