package com.minelittlepony.unicopia.entity.mob;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.UTags;
import com.minelittlepony.unicopia.client.render.VirtualBlockRenderView;
import com.minelittlepony.unicopia.item.enchantment.EnchantmentUtil;
import com.minelittlepony.unicopia.mixin.MixinBlockEntity;
import com.minelittlepony.unicopia.network.track.DataTracker.Entry;
import com.minelittlepony.unicopia.network.track.Trackable;
import com.minelittlepony.unicopia.network.track.TrackableDataType;
import com.minelittlepony.unicopia.server.world.UnicopiaWorldProperties;
import com.minelittlepony.unicopia.util.InventoryUtil;
import com.minelittlepony.unicopia.util.serialization.Persistable;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.entity.ContainerUser;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.data.DataTracker.Builder;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.LootTables;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;

public class MimicEntity extends PathAwareEntity {
    static final byte OPEN_MOUTH = (byte)200;
    static final byte CLOSE_MOUTH = (byte)201;
    static final float DIFFICULTY_WEIGHT = 0.6F;
    static final float LUCK_EFFECT_WEIGHT = 0.8F;
    static final TrackedData<Boolean> MOUTH_OPEN = DataTracker.registerData(MimicEntity.class, TrackedDataHandlerRegistry.BOOLEAN);


    private final Entry<NbtCompound> chestNbt = Trackable.of(this).getDataTrackers().getPrimaryTracker().startTracking(TrackableDataType.NBT, new NbtCompound());

    @Nullable
    private ChestBlockEntity chestData;

    private int openTicks;
    private final Set<ContainerUser> observingUsers = new HashSet<>();

    private final VirtualBlockRenderView renderView = new VirtualBlockRenderView() {
        @Override
        public BlockRenderView proxy() {
            return getEntityWorld();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            if (pos.equals(getBlockPos())) {
                return chestData;
            }
            return VirtualBlockRenderView.super.getBlockEntity(pos);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            if (pos.equals(getBlockPos()) && chestData != null && chestData.getCachedState() != null) {
                return chestData.getCachedState();
            }
            return VirtualBlockRenderView.super.getBlockState(pos);
        }
    };

    static void bootstrap() {
        PlayerBlockBreakEvents.BEFORE.register((World world, PlayerEntity player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity) -> {
            if (blockEntity instanceof MimicEntity.MimicGeneratable generatable) {
                var mimic = generatable.triggerMimic(player);
                if (mimic != null) {
                    player.attack(mimic);
                    return false;
                }
            }

            return true;
        });
    }

    public static boolean shouldConvert(World world, BlockPos pos, PlayerEntity player, RegistryKey<LootTable> lootTable) {
        if (!shouldGenerateMimic(lootTable)
                || !world.getBlockState(pos).isIn(UTags.Blocks.MIMIC_CHESTS)
                || !(world.getBlockEntity(pos) instanceof ChestBlockEntity be)
                || be.getCachedState().getOrEmpty(ChestBlock.CHEST_TYPE).orElse(ChestType.SINGLE) != ChestType.SINGLE) {
            return false;
        }

        if (world instanceof ServerWorld sw) {
            var localDifficulty = sw.getLocalDifficulty(pos);
            if (localDifficulty.getGlobalDifficulty() == Difficulty.PEACEFUL) {
                return false;
            }

            float difficulty = MathHelper.clamp(localDifficulty.getLocalDifficulty() / 4F, 0F, 1F) * DIFFICULTY_WEIGHT;
            float luck = (1 - EnchantmentUtil.getLuckPercentage(0, player)) * LUCK_EFFECT_WEIGHT;
            UnicopiaWorldProperties properties = UnicopiaWorldProperties.forWorld(sw);
            if (properties.rollMimicChance(player.getRandom().nextFloat() * 0.3F * difficulty * luck) >= 1) {
                properties.resetMimicChance();
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    @Nullable
    public static MimicEntity spawnFromChest(World world, BlockPos pos) {
        if (!(world.getBlockEntity(pos) instanceof ChestBlockEntity be)) {
            return null;
        }
        world.removeBlockEntity(pos);
        world.addBlockEntity(be.getType().get(world, pos));
        world.removeBlock(pos, true);
        MimicEntity mimic = UEntities.MIMIC.create(world, SpawnReason.NATURAL);
        BlockState state = be.getCachedState();
        Direction facing = state.getOrEmpty(ChestBlock.FACING).orElse(null);
        float yaw = facing.getPositiveHorizontalDegrees();
        be.setCachedState(be.getCachedState().getBlock().getDefaultState());
        mimic.updatePositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        mimic.setHeadYaw(yaw);
        mimic.setBodyYaw(yaw);
        mimic.setYaw(yaw);
        mimic.setChest(be);
        world.spawnEntity(mimic);
        return mimic;
    }

    public static boolean shouldGenerateMimic(@Nullable RegistryKey<LootTable> lootTable) {
        return lootTable != null
             && lootTable.getValue().getPath().indexOf("village") == -1
             && lootTable.getValue().getPath().indexOf("bastion") == -1
             && lootTable.getValue().getPath().indexOf("underwater") == -1
             && lootTable.getValue().getPath().indexOf("shipwreck") == -1
             && !LootTables.SPAWN_BONUS_CHEST.equals(lootTable);
    }

    MimicEntity(EntityType<? extends MimicEntity> type, World world) {
        super(type, world);
        Trackable.of(this).getDataTrackers().onDataEntryChanged(entry -> {
            if (entry.equals(chestNbt)) {
                setChest(Persistable.readFromNbt(this, chestNbt.get(), this::readChestData));
            }
        });
    }

    @Override
    protected void initDataTracker(Builder builder) {
        super.initDataTracker(builder);
        builder.add(MOUTH_OPEN, false);
    }

    @Override
    public boolean isCollidable(@Nullable Entity other) {
        return isAlive();
    }

    @Nullable
    @Override
    public ItemStack getPickBlockStack() {
        Item item = chestData.getCachedState().getBlock().asItem();
        return item == Items.AIR ? null : item.getDefaultStack();
    }

    @Override
    protected void initGoals() {
        goalSelector.add(2, new AttackGoal(this, 0.6F, false));
    }

    public void setChest(ChestBlock chest) {
        if (chest.createBlockEntity(getBlockPos(), chest.getDefaultState()) instanceof ChestBlockEntity be) {
            setChest(be);
        }
    }

    public void setChest(@Nullable ChestBlockEntity chestData) {
        this.chestData = chestData;
        if (chestData != null) {
            ((MimicGeneratable)chestData).setAllowMimics(false);
            chestData.setWorld(getEntityWorld());
        }
        if (!getEntityWorld().isClient()) {
            chestNbt.set(chestData == null ? new NbtCompound() : Persistable.writeToNbt(this, view -> writeChestData(chestData, view)));
        }
    }

    public BlockRenderView getBlockRenderView() {
        return renderView;
    }

    @Nullable
    public ChestBlockEntity getChestData() {
        return chestData;
    }

    public boolean isMouthOpen() {
        return dataTracker.get(MOUTH_OPEN);
    }

    public void setMouthOpen(boolean mouthOpen) {
        if (mouthOpen == isMouthOpen()) {
            return;
        }

        playSound(mouthOpen ? SoundEvents.BLOCK_CHEST_OPEN : SoundEvents.BLOCK_CHEST_CLOSE, 0.5F, 1F);
        dataTracker.set(MOUTH_OPEN, mouthOpen);
        if (chestData != null) {
            chestData.onSyncedBlockEvent(1, mouthOpen ? 1 : 0);
        }
    }

    public void playChompAnimation() {
        openTicks = 5;
        setMouthOpen(true);
    }

    public float getPeekAmount() {
        return MathHelper.clamp((float)getVelocity().lengthSquared() * 50F, 0, 1);
    }

    @Override
    public void tick() {
        super.tick();

        if (!getEntityWorld().isClient()) {
            if (age < 12 || (getTarget() == null && ticksSinceLastAttack < 30)) {
                BlockPos pos = getBlockPos();
                setPosition(
                        pos.getX() + 0.5,
                        getY(),
                        pos.getZ() + 0.5
                );
                setBodyYaw(MathHelper.floor(getBodyYaw() / 90) * 90);
                setYaw(MathHelper.floor(getYaw() / 90) * 90);
                setHeadYaw(MathHelper.floor(getHeadYaw() / 90) * 90);
                if (getHealth() < getMaxHealth() && getEntityWorld().random.nextInt(20) == 0) {
                    heal(1);
                } else if (age % 150 == 0 && chestData != null && !isMouthOpen()) {
                    if (getEntityWorld().getClosestPlayer(this, 15) == null) {
                        getEntityWorld().setBlockState(getBlockPos(), chestData.getCachedState().withIfExists(ChestBlock.FACING, getHorizontalFacing()));
                        if (getEntityWorld().getBlockEntity(getBlockPos()) instanceof ChestBlockEntity be) {
                            InventoryUtil.copyInto(chestData, be);
                            ((MimicGeneratable)be).setMimic(true);
                            discard();
                        }
                    }
                }
            }

            if (!observingUsers.isEmpty()) {
                setMouthOpen(true);
            }
        }

        if (chestData == null) {
            setChest((ChestBlock)Blocks.CHEST);
        }

        if (getEntityWorld().isClient()) {
            ((MixinBlockEntity)chestData).setPos(getBlockPos());
            ChestBlockEntity.clientTick(getEntityWorld(), getBlockPos(), chestData.getCachedState(), chestData);
        }

        if (openTicks > 0 && --openTicks <= 0) {
            setMouthOpen(false);
        }

        if (getTarget() != null) {
            if (openTicks <= 0 && age % 20 == 0) {
                playChompAnimation();
            }
        }
    }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (getTarget() == null && chestData != null) {
            player.openHandledScreen(new NamedScreenHandlerFactory() {
                @Override
                public Text getDisplayName() {
                    return chestData.getDisplayName();
                }

                @Override
                public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
                    return createScreenHandler(syncId, inv, player);
                }
            });

            return ActionResult.SUCCESS;
        }
        return ActionResult.PASS;
    }

    public ScreenHandler createScreenHandler(int syncId, PlayerInventory inv, PlayerEntity player) {
        return GenericContainerScreenHandler.createGeneric9x3(syncId, inv, new MimicInventory(chestData, player));
    }

    @Override
    public void setAttacking(boolean attacking) {
        super.setAttacking(attacking);
        if (attacking) {
            playChompAnimation();
        }
    }

    @Override
    protected void playHurtSound(DamageSource source) {
        playChompAnimation();
        if (source.getAttacker()  instanceof LivingEntity l) {
            setTarget(l);
        }
    }

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (MOUTH_OPEN.equals(data)) {
            if (chestData != null) {
                chestData.onSyncedBlockEvent(1, isMouthOpen() ? 1 : 0);
            }
        }
    }

    @Override
    public void readCustomData(ReadView input) {
        super.readCustomData(input);
        setChest(input.getOptionalReadView("chest").map(this::readChestData).orElse(null));
    }

    @Nullable
    private ChestBlockEntity readChestData(ReadView input) {
        @Nullable BlockState state = input.read("state", BlockState.CODEC).orElse(null);
        if (state != null && BlockEntity.createFromNbt(getBlockPos(), state, input.read("data", NbtCompound.CODEC).orElseGet(NbtCompound::new), getRegistryManager()) instanceof ChestBlockEntity data) {
            data.setWorld(getEntityWorld());
            ((MimicGeneratable)data).setAllowMimics(false);
            return data;
        }
        return null;
    }

    @Override
    public void writeCustomData(WriteView output) {
        super.writeCustomData(output);
        if (chestData != null) {
            writeChestData(chestData, output.get("chest"));
        }
    }

    private void writeChestData(ChestBlockEntity chestData, WriteView output) {
        chestData.writeDataWithId(output.get("data"));
        output.put("state", BlockState.CODEC, chestData.getCachedState());
    }

    @Override
    protected void dropLoot(ServerWorld world, DamageSource damageSource, boolean causedByPlayer) {
        if (chestData != null) {
            ItemScatterer.spawn(getEntityWorld(), this, chestData);
            ItemScatterer.spawn(getEntityWorld(), getX(), getY(), getZ(), chestData.getCachedState().getBlock().asItem().getDefaultStack());
        }
    }

    public class AttackGoal extends MeleeAttackGoal {
        private int ticks;

        public AttackGoal(PathAwareEntity mob, double speed, boolean pauseWhenMobIdle) {
            super(mob, speed, pauseWhenMobIdle);
        }

        @Override
        public boolean canStart() {
            return super.canStart() && mob.canTarget(mob.getTarget());
        }

        @Override
        public void start() {
            super.start();
            this.ticks = 0;
        }

        @Override
        public boolean shouldContinue() {
            return super.shouldContinue() && mob.canTarget(mob.getTarget());
        }

        @Override
        public void stop() {
            super.stop();
            setAttacking(false);
        }

        @Override
        public void tick() {
            super.tick();
            setAttacking(++ticks >= 5 && getCooldown() < getMaxCooldown() / 2);
        }
    }

    public interface MimicGeneratable {
        void setAllowMimics(boolean allowMimics);

        void setMimic(boolean mimic);

        void readMimicAttributes(NbtCompound nbt);

        void writeMimicAttributes(NbtCompound nbt);

        void configureMimic(@Nullable PlayerEntity player);

        @Nullable
        MimicEntity triggerMimic(@Nullable PlayerEntity player);
    }

    private final class MimicInventory implements Inventory {
        private final ChestBlockEntity chestData;
        private final PlayerEntity player;

        public MimicInventory(ChestBlockEntity chestData, PlayerEntity player) {
            this.chestData = chestData;
            this.player = player;
        }

        @Override
        public void onOpen(ContainerUser user) {
            observingUsers.add(user);
            setMouthOpen(true);
        }

        @Override
        public void onClose(ContainerUser user) {
            observingUsers.remove(user);
            setMouthOpen(!observingUsers.isEmpty());
        }

        @Override
        public List<ContainerUser> getViewingUsers() {
            return List.copyOf(observingUsers);
        }

        @Override
        public void clear() {
            chestData.clear();
        }

        @Override
        public int size() {
            return chestData.size();
        }

        @Override
        public boolean isEmpty() {
            return chestData.isEmpty();
        }

        @Override
        public ItemStack getStack(int slot) {
            return chestData.getStack(slot);
        }

        @Override
        public ItemStack removeStack(int slot, int amount) {
            ItemStack stack = chestData.removeStack(slot, amount);
            if (!stack.isEmpty()) {
                markDirty();
            }
            return stack;
        }

        @Override
        public ItemStack removeStack(int slot) {
            ItemStack stack = chestData.removeStack(slot);
            if (!stack.isEmpty()) {
                markDirty();
            }
            return stack;
        }

        @Override
        public void setStack(int slot, ItemStack stack) {
            ItemStack oldStack = getStack(slot);
            if (!ItemStack.areEqual(stack, oldStack)) {
                chestData.setStack(slot, ItemStack.EMPTY);
                if (chestData.getWorld() instanceof ServerWorld sw) {
                    dropStack(sw, stack);
                }
                markDirty();
            }
        }

        @Override
        public void markDirty() {
            observingUsers.clear();
            playChompAnimation();
            setTarget(player);
            if (player instanceof ServerPlayerEntity spe) {
                spe.closeHandledScreen();
            }
        }

        @Override
        public boolean canPlayerUse(PlayerEntity player) {
            return true;//chestData.canPlayerUse(player);
        }
    }
}
