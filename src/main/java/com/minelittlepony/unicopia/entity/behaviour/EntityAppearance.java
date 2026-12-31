package com.minelittlepony.unicopia.entity.behaviour;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.FlightType;
import com.minelittlepony.unicopia.InteractionManager;
import com.minelittlepony.unicopia.Owned;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.compat.pehkui.PehkUtil;
import com.minelittlepony.unicopia.entity.collision.EntityCollisions;
import com.minelittlepony.unicopia.entity.mob.ButterflyEntity;
import com.minelittlepony.unicopia.entity.mob.SombraEntity;
import com.minelittlepony.unicopia.entity.mob.UEntityAttributes;
import com.minelittlepony.unicopia.entity.player.PlayerDimensions;
import com.minelittlepony.unicopia.entity.player.Pony;
import com.minelittlepony.unicopia.network.track.TrackableObject;
import com.minelittlepony.unicopia.projectile.ProjectileUtil;
import com.minelittlepony.unicopia.util.serialization.NbtSerialisable;
import com.minelittlepony.unicopia.util.serialization.Persistable;
import com.mojang.authlib.GameProfile;

import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.Flutterer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.mob.AmbientEntity;
import net.minecraft.entity.mob.GhastEntity;
import net.minecraft.entity.mob.PhantomEntity;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.entity.passive.BatEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ShulkerBulletEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.storage.ReadView;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

public class EntityAppearance implements NbtSerialisable, PlayerDimensions.Provider, FlightType.Provider, EntityCollisions.ComplexCollidable, TrackableObject<EntityAppearance> {
    @NotNull
    private transient String entityId = "";

    @Nullable
    private transient Entity entity;

    @Nullable
    private transient BlockEntity blockEntity;

    private transient List<Attachment> attachments = new ArrayList<>();

    private Optional<EntityDimensions> dimensions = Optional.empty();

    /**
     * Tag that allows behaviours to store data between ticks.
     * This is not serialized, so should only be used for server-side data.
     */
    @Nullable
    private transient NbtCompound tag;

    @Nullable
    private NbtCompound entityNbt;

    private boolean dirty;

    @Nullable
    public Entity getEntity() {
        return entity;
    }

    @Nullable
    public BlockEntity getBlockEntity() {
        return blockEntity;
    }

    public List<Attachment> getAttachments() {
        return attachments;
    }

    public record Attachment(Vec3d offset, Entity entity) {}

    public void setBlockEntity(@Nullable BlockEntity blockEntity) {
        if (this.blockEntity != null) {
            this.blockEntity.markRemoved();
        }
        this.blockEntity = blockEntity;
    }

    public void attachExtraEntity(Vec3d offset, Entity entity) {
        attachments.add(new Attachment(offset, entity));
    }

    public void setAppearance(@Nullable Entity entity) {
        remove();

        entityNbt = entity == null ? null : encodeEntityToNBT(entity);
        entityId = entityNbt == null ? "" : entityNbt.getString("id").orElse(null);
        markDirty();
    }

    public boolean isPresent() {
        return entity != null;
    }

    public boolean isOf(@Nullable Entity entity) {
        return isPresent() && entity != null && EntityBehaviour.forEntity(this.entity).isEqual(this.entity, entity);
    }

    public NbtCompound getOrCreateTag() {
        if (tag == null) {
            tag = new NbtCompound();
        }
        return tag;
    }

    public boolean hasTag() {
        return tag != null;
    }

    public void remove() {
        attachments.clear();
        if (entity != null) {
            EntityBehaviour.forEntity(entity).onDestroy(entity);
            entity = null;
        }
        if (blockEntity != null) {
            try {
                blockEntity.markRemoved();
            } catch (Throwable ignored) {}
            blockEntity = null;
        }
    }

    private synchronized void createPlayer(NbtCompound nbt, GameProfile profile, Caster<?> source) {
        remove();
        entity = Persistable.readFromNbt(source.asEntity(), nbt.getCompoundOrEmpty("playerNbt"), view -> {
            var entity = InteractionManager.getInstance().createPlayer(source.asEntity(), profile);
            entity.readData(view);
            entity.setCustomName(source.asEntity().getName());
            entity.getDataTracker().set(Disguise.PlayerAccess.getModelBitFlag(), view.getByte("playerVisibleParts", (byte)0));
            entity.setUuid(UUID.randomUUID());
            entity.extinguish();
            return entity;
        });
        onEntityLoaded(source);
    }

    public Entity getOrCreate(Caster<?> source) {
        if (entity == null && entityNbt != null) {
            NbtCompound nbt = entityNbt;
            entity = null;
            entityNbt = null;
            attachments.clear();

            if ("player".equals(entityId)) {
                String name = nbt.getString("playerName").orElse(null);
                createPlayer(nbt, source.asWorld().getServer().getApiServices().profileResolver().getProfileByName(name).orElseGet(() -> {
                    return new GameProfile(
                        nbt.get("playerId", Uuids.CODEC).orElse(UUID.randomUUID()),
                        name
                    );
                }), source);
            } else {
                if (source.isClient()) {
                    entity = Persistable.readFromNbt(source.asEntity(), nbt, view -> {
                        var entity = EntityType.fromData(view).map(type -> type.create(source.asWorld(), SpawnReason.CONVERSION)).orElse(null);
                        if (entity != null) {
                            try {
                                entity.readData(view);
                            } catch (Exception ignored) {
                                // Mojang pls
                            }
                            return EntityBehaviour.forEntity(entity).onCreate(entity, this, true);
                        }
                        return entity;
                    });
                } else {
                    entity = EntityType.loadEntityWithPassengers(nbt, source.asWorld(), SpawnReason.CONVERSION, e -> {
                        return EntityBehaviour.forEntity(e).onCreate(e, this, true);
                    });
                }

                onEntityLoaded(source);
            }
        }

        return entity;
    }

    public void onImpact(Caster<?> pony, double distance, float damageMultiplier, DamageSource cause) {
        EntityBehaviour.forEntity(entity).onImpact(pony, entity, distance, damageMultiplier, cause);
    }

    private void onEntityLoaded(Caster<?> source) {
        source.asEntity().calculateDimensions();

        if (entity == null) {
            return;
        }

        if (entity instanceof LivingEntity l) {
            l.getAttributeInstance(UEntityAttributes.ENTITY_GRAVITY_MODIFIER).clearModifiers();
        }

        if (entity instanceof Guest guest) {
            guest.setHost(source);
        }

        if (source.isClient()) {
            source.asWorld().spawnEntity(entity);
        } else {
            entity.setId(source.asEntity().getId());
        }
    }

    @Override
    public FlightType getFlightType() {
        if (!isPresent()) {
            return FlightType.UNSET;
        }

        if (entity == null) {
            return FlightType.NONE;
        }

        if (entity instanceof Owned) {
            @SuppressWarnings("unchecked")
            Pony iplayer = Pony.of(((Owned<PlayerEntity>)entity).getMaster());

            return iplayer == null ? FlightType.NONE : iplayer.getSpecies().flightType();
        }

        if (entity instanceof PhantomEntity
                || entity instanceof GhastEntity
                || entity instanceof AmbientEntity
                || entity instanceof EnderDragonEntity
                || entity instanceof VexEntity
                || entity instanceof AllayEntity
                || entity instanceof BatEntity
                || entity instanceof ButterflyEntity
                || entity instanceof ShulkerBulletEntity
                || entity instanceof Flutterer
                || entity instanceof SombraEntity
                || ProjectileUtil.isFlyingProjectile(entity)) {
            return FlightType.INSECTOID;
        }

        return FlightType.NONE;
    }

    public float getHeight() {
        if (entity != null) {
            if (entity instanceof FallingBlockEntity) {
                return 0.9F;
            }

            return PehkUtil.ignoreScaleFor(entity, Entity::getHeight) - 0.1F;
        }
        return -1;
    }

    public Optional<Float> getDistance(Pony player) {
        return PehkUtil.ignoreScaleFor(entity, e -> EntityBehaviour.forEntity(e).getCameraDistance(e, player));
    }

    @Override
    public Optional<EntityDimensions> getTargetDimensions(Pony player) {
        return dimensions = PehkUtil.ignoreScaleFor(entity, e -> EntityBehaviour.forEntity(e).getDimensions(e, dimensions));
    }

    public boolean skipsUpdate() {
        return entity instanceof FallingBlockEntity
            || entity instanceof AbstractDecorationEntity
            || entity instanceof PlayerEntity
            || entity instanceof AbstractDecorationEntity;
    }

    public boolean isAxisAligned() {
        return isAxisAligned(entity);
    }

    public boolean canClimbWalls() {
        return entity instanceof SpiderEntity;
    }

    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        compound.putString("entityId", entityId);
        var nbt = getEntityNbt();
        if (nbt != null) {
            compound.put("entity", nbt);
        }
    }

    @Nullable
    private NbtCompound getEntityNbt() {
        if (entityNbt == null && entity != null) {
            entityNbt = encodeEntityToNBT(entity);
        }
        return entityNbt;
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        String newId = compound.getString("entityId").orElse("");
        loadEntityFromNbt(newId, compound.getCompound("entity").orElse(null));
    }

    private void loadEntityFromNbt(String newId, @Nullable NbtCompound newNbt) {
        String newPlayerName = newNbt == null ? null : newNbt.getString("playerName").orElse(null);
        String oldPlayerName = entity instanceof PlayerEntity player ? player.getGameProfile().name() : null;

        if (!Objects.equals(newId, entityId) || !Objects.equals(newPlayerName, oldPlayerName)) {
            entityNbt = null;
            remove();
        }

        entityId = newId;
        entityNbt = newNbt;

        if (entityNbt != null) {
            if (entity != null) {
                Persistable.readFromNbt(entity, entityNbt, entity::readData);
                attachments.clear();
                // onCreate re-populates the attachments
                entity = EntityBehaviour.forEntity(entity).onCreate(entity, this, false);
            }
        }
    }

    public static boolean isAxisAligned(@Nullable Entity entity) {
        return entity instanceof ShulkerEntity
            || entity instanceof AbstractDecorationEntity
            || entity instanceof FallingBlockEntity;
    }

    private static NbtCompound encodeEntityToNBT(Entity entity) {
        if (entity instanceof PlayerEntity player) {
            return Persistable.writeToNbt(player, view -> {
                GameProfile profile = player.getGameProfile();
                view.putString("id", "player");
                view.putNullable("playerId", Uuids.CODEC, profile.id());
                view.putString("playerName", profile.name());
                view.putByte("playerVisibleParts", player.getDataTracker().get(Disguise.PlayerAccess.getModelBitFlag()));
                view.remove("unicopia_caster");

                view = view.get("playerNbt");
                player.writeData(view);
                Pony pony = Pony.of(player);
                if (pony != null) {
                    var caster = new NbtCompound();
                    pony.toSyncronisedNbt(caster, pony.asEntity().getRegistryManager());
                    view.put("unicopia_caster", NbtCompound.CODEC, caster);
                }
            });
        }

        return Persistable.writeToNbt(entity, view -> {
            entity.writeData(view);
            view.remove("unicopia_caster");
        });
    }

    @Override
    public void getCollissionShapes(ShapeContext context, Consumer<VoxelShape> output) {
        EntityCollisions.getCollissionShapes(getEntity(), context, output);
        getAttachments().forEach(e -> EntityCollisions.getCollissionShapes(e.entity(), context, output));
    }

    public void markDirty() {
        dirty = true;
    }

    @Override
    public Status getStatus() {
        if (dirty) {
            dirty = false;
            return Status.UPDATED;
        }
        return Status.DEFAULT;
    }

    @Override
    public void read(RegistryByteBuf buffer) {
        loadEntityFromNbt(buffer.readString(), buffer.readNullable(PacketCodecs.NBT_COMPOUND));
    }

    @Override
    public void write(RegistryByteBuf buffer) {
        buffer.writeString(entityId);
        buffer.writeNullable(getEntityNbt(), PacketCodecs.NBT_COMPOUND);
    }

    @Override
    public void discard(boolean immediate) {
        setAppearance(null);
        dirty = false;
    }

    @Override
    public void copyTo(EntityAppearance destination) {
        destination.entityId = entityId;
        destination.entity = entity;
        destination.blockEntity = blockEntity;
        destination.attachments = new ArrayList<>(attachments);
        destination.dimensions = dimensions;
        destination.tag = tag == null ? null : tag.copy();
        destination.entityNbt = entityNbt == null ? null : entityNbt.copy();
    }
}
