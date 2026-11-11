package com.minelittlepony.unicopia.ability.magic.spell.effect;

import java.util.UUID;

import org.jetbrains.annotations.NotNull;

import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.SpellSpawnPacket;
import com.minelittlepony.unicopia.ability.magic.spell.Spell;
import com.minelittlepony.unicopia.ability.magic.spell.trait.SpellTraits;
import com.minelittlepony.unicopia.network.track.DataTracker;
import com.minelittlepony.unicopia.network.track.TrackableDataType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtException;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.util.Uuids;

public abstract class AbstractSpell implements Spell {

    private UUID uuid = UUID.randomUUID();
    private final CustomisedSpellType<?> type;

    protected final DataTracker dataTracker = new DataTracker(0);

    private final DataTracker.Entry<Boolean> dead = dataTracker.startTracking(TrackableDataType.BOOLEAN, false);
    private final DataTracker.Entry<Boolean> dying = dataTracker.startTracking(TrackableDataType.BOOLEAN, false);
    private final DataTracker.Entry<Boolean> hidden = dataTracker.startTracking(TrackableDataType.BOOLEAN, false);
    private boolean destroyed;

    protected AbstractSpell(CustomisedSpellType<?> type) {
        this.type = type;
    }

    @NotNull
    @Override
    public final DataTracker getDataTracker() {
        return dataTracker;
    }

    @Override
    public final UUID getUuid() {
        return uuid;
    }

    protected final SpellType<?> getType() {
        return type.type();
    }

    @Override
    public final CustomisedSpellType<?> getTypeAndTraits() {
        return type;
    }

    protected final SpellTraits getTraits() {
        return type.traits();
    }

    @Override
    public final void setDead() {
        dying.set(true);
    }

    @Override
    public final boolean isDead() {
        return dead.get();
    }

    @Override
    public final boolean isDying() {
        return dying.get();
    }

    @Override
    public final boolean isHidden() {
        return hidden.get();
    }

    @Override
    public final void setHidden(boolean hidden) {
        this.hidden.set(hidden);
    }

    @Override
    public void tickDying(Caster<?> caster) {
        dead.set(true);
    }

    @Override
    public final void destroy(Caster<?> caster) {
        if (destroyed) {
            return;
        }
        destroyed = true;
        setDead();
        onDestroyed(caster);
    }

    protected void onDestroyed(Caster<?> caster) {
        if (!caster.isClient()) {
            Ether.get(caster.asWorld()).remove(this, caster);
        }
    }

    @Override
    public void onSpawn(SpellSpawnPacket packet) {
        uuid = packet.id();
    }

    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        compound.put("uuid", Uuids.CODEC, uuid);
        compound.put("traits", getTraits().toNbt());
        compound.putBoolean("dying", dying.get());
        compound.putBoolean("dead", dead.get());
        compound.putBoolean("hidden", hidden.get());
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        uuid = compound.get("uuid", Uuids.CODEC).orElseThrow(() -> new NbtException("Spell should have an id"));
        dying.set(compound.getBoolean("dying", false));
        dead.set(compound.getBoolean("dead", false));
        hidden.set(compound.getBoolean("hidden", false));
    }

    @Override
    public final String toString() {
        return "Spell{" + getTypeAndTraits() + "}[uuid=" + uuid + ", dead=" + isDead() + ", dying=" + isDying() + ", hidden=" + isHidden() + "]";
    }
}
