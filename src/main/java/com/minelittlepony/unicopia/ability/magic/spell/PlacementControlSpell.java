package com.minelittlepony.unicopia.ability.magic.spell;

import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.SpellSpawnPacket;
import com.minelittlepony.unicopia.ability.magic.spell.effect.AbstractSpell;
import com.minelittlepony.unicopia.ability.magic.spell.effect.CustomisedSpellType;
import com.minelittlepony.unicopia.ability.magic.spell.effect.SpellType;
import com.minelittlepony.unicopia.entity.mob.CastSpellEntity;
import com.minelittlepony.unicopia.network.track.DataTracker;
import com.minelittlepony.unicopia.network.track.TrackableDataType;
import com.minelittlepony.unicopia.server.world.Ether;
import com.minelittlepony.unicopia.util.serialization.CodecUtils;
import com.mojang.serialization.Codec;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.util.Uuids;
import net.minecraft.util.dynamic.Codecs;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class PlacementControlSpell extends AbstractSpell implements OrientedSpell {
    private static final Codec<RegistryKey<World>> DIMENSION_CODEC = RegistryKey.createCodec(RegistryKeys.WORLD);
    private static final Codec<Optional<RegistryKey<World>>> OPTIONAL_DIMENSION_CODEC = Codecs.optional(DIMENSION_CODEC);

    private final DataTracker.Entry<Optional<UUID>> placedEntityId = dataTracker.startTracking(TrackableDataType.UUID, Optional.empty());
    private final DataTracker.Entry<Optional<RegistryKey<World>>> dimension = dataTracker.startTracking(TrackableDataType.ofRegistryKey(), Optional.empty());
    private final DataTracker.Entry<Optional<Vec3d>> position = dataTracker.startTracking(TrackableDataType.OPTIONAL_VECTOR, Optional.empty());
    private final DataTracker.Entry<Optional<Vec3d>> orientation = dataTracker.startTracking(TrackableDataType.OPTIONAL_VECTOR, Optional.empty());

    @Nullable
    private Spell delegate;

    public PlacementControlSpell(CustomisedSpellType<?> type) {
        super(type);
    }

    PlacementControlSpell(Spell delegate) {
        this(SpellType.PLACE_CONTROL_SPELL.withTraits(delegate.getTypeAndTraits().traits()));
        this.delegate = delegate;
    }

    @Nullable
    public final Spell getDelegate() {
        return delegate;
    }

    public Optional<Vec3d> getPosition() {
        return position.get();
    }

    public void setDimension(RegistryKey<World> dimension) {
        this.dimension.set(Optional.of(dimension));
    }

    public void setPosition(Vec3d position) {
        this.position.set(Optional.of(position));
    }

    @Override
    public void setOrientation(Caster<?> caster, float pitch, float yaw) {
        this.orientation.set(Optional.of(new Vec3d(pitch, yaw, 0)));
        if (delegate instanceof OrientedSpell o) {
            o.setOrientation(caster, pitch, yaw);
        }
        if (!caster.isClient()) {
            var entry = getConnection(caster);
            if (entry != null) {
                entry.setPitch(pitch);
                entry.setYaw(yaw);
            }
        }
    }

    @Override
    public boolean apply(Caster<?> caster) {
        return delegate != null && super.apply(caster);
    }

    @Override
    public boolean tick(Caster<?> source, Situation situation) {
        if (!source.isClient()) {

            if (placedEntityId.get().isEmpty()) {
                if (dimension.get().isEmpty()) {
                    setDimension(source.asWorld().getRegistryKey());
                }
                if (getPosition().isEmpty()) {
                    setPosition(source.asEntity().getEntityPos());
                }

                CastSpellEntity entity = new CastSpellEntity(source.asWorld(), source, this);

                Vec3d pos = getPosition().get();
                Vec3d rot = orientation.get().orElse(Vec3d.ZERO);

                entity.updatePositionAndAngles(pos.x, pos.y, pos.z, (float)rot.y, (float)rot.x);
                entity.getEntityWorld().spawnEntity(entity);

                placedEntityId.set(Optional.of(entity.getUuid()));
            } else {
                if (getConnection(source) == null) {
                    setDead();
                }
            }
        }

        return !isDead();
    }

    @Nullable
    private Ether.MutableEntry<?> getConnection(Caster<?> source) {
        return delegate == null || placedEntityId.get().isEmpty() ? null : getWorld(source)
                .map(world -> Ether.get(world).get(getDelegate().getTypeAndTraits().type(), placedEntityId.get().get(), delegate.getUuid()))
                .orElse(null);
    }

    private Optional<World> getWorld(Caster<?> source) {
        return dimension.get().map(source.asWorld().getServer()::getWorld);
    }

    @Override
    public SpellSpawnPacket createSpawnPacket() {
        Spell delegate = getDelegate();
        if (delegate == null) {
            return super.createSpawnPacket();
        }
        return super.createSpawnPacket().withNested(delegate.createSpawnPacket());
    }

    @Override
    public void onSpawn(SpellSpawnPacket packet) {
        super.onSpawn(packet);
        delegate = packet.delegate().map(nested -> {
            Spell nestedSpell = nested.type().create();
            nestedSpell.onSpawn(nested);
            return nestedSpell;
        }).orElse(null);
    }


    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        super.toNBT(compound, lookup);
        Spell.writeNbt(delegate, lookup).ifPresent(spell -> compound.put("spell", spell));
        compound.put("position", CodecUtils.OPTIONAL_VECTOR, position.get());
        compound.put("orientation", CodecUtils.OPTIONAL_VECTOR, orientation.get());
        compound.put("dimension", OPTIONAL_DIMENSION_CODEC, dimension.get());
        compound.put("placedEntityId", CodecUtils.OPTIONAL_UUID, placedEntityId.get());
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        super.fromNBT(compound, lookup);
        delegate = Spell.readNbt(compound.getCompound("spell"), lookup).orElse(null);
        placedEntityId.set(compound.get("placedEntityId", Uuids.CODEC));
        position.set(compound.get("position", CodecUtils.VECTOR));
        orientation.set(compound.get("orientation", CodecUtils.VECTOR));
        dimension.set(compound.get("dimension", DIMENSION_CODEC));
    }

    public interface PlacementDelegate {
        void onPlaced(Caster<?> source, PlacementControlSpell parent);
    }
}
