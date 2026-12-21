package com.minelittlepony.unicopia.projectile;

import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.USounds;
import com.minelittlepony.unicopia.UTags;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.entity.damage.UDamageTypes;
import com.minelittlepony.unicopia.entity.mob.UEntities;
import com.minelittlepony.unicopia.item.UItems;
import com.mojang.serialization.Codec;

import net.minecraft.block.BlockState;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.HopperBlock;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FlyingItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageSources;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.rule.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

public class PhysicsBodyProjectileEntity extends PersistentProjectileEntity implements FlyingItemEntity {
    private static final Codec<RegistryKey<DamageType>> DAMAGE_TYPE_CODEC = RegistryKey.createCodec(RegistryKeys.DAMAGE_TYPE);
    private static final TrackedData<ItemStack> ITEM = DataTracker.registerData(PhysicsBodyProjectileEntity.class, TrackedDataHandlerRegistry.ITEM_STACK);
    private static final TrackedData<Boolean> BOUNCY = DataTracker.registerData(PhysicsBodyProjectileEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private int inWaterTime;

    private RegistryKey<DamageType> damageType = UDamageTypes.ROCK;

    public PhysicsBodyProjectileEntity(EntityType<PhysicsBodyProjectileEntity> type, World world, ItemStack stack) {
        super(type, 0, 0, 0, world, stack, null);
        setStack(stack);
    }

    public PhysicsBodyProjectileEntity(World world, ItemStack stack) {
        this(UEntities.MUFFIN, world, stack);
    }

    public PhysicsBodyProjectileEntity(World world, @Nullable LivingEntity thrower, ItemStack stack) {
        super(UEntities.MUFFIN, thrower, world, stack, null);
        setStack(stack);
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        super.initDataTracker(builder);
        builder.add(ITEM, ItemStack.EMPTY).add(BOUNCY, false);
    }

    @Override
    public void setStack(ItemStack stack) {
        getDataTracker().set(ITEM, stack.isEmpty() ? getDefaultItemStack() : stack.copy());
        super.setStack(stack);
    }

    @Override
    public ItemStack getStack() {
        return getDataTracker().get(ITEM);
    }

    @Override
    protected ItemStack getDefaultItemStack() {
        return UItems.MUFFIN.getDefaultStack();
    }

    public void setDamageType(RegistryKey<DamageType> damageType) {
        this.damageType = damageType;
    }

    @Override
    protected ItemStack asItemStack() {
        return getStack().copy();
    }

    @Override
    public ItemStack getItemStack() {
        return getStack();
    }

    public void setBouncy() {
        getDataTracker().set(BOUNCY, true);
    }

    public boolean isBouncy() {
        return getDataTracker().get(BOUNCY);
    }

    @Override
    public void tick() {
        super.tick();
        if (inGroundTime > 0) {
            Vec3d vel = getVelocity();
            vel = vel.multiply(0, 1, 0);

            move(MovementType.SELF, vel);

            setVelocity(vel.multiply(0.3));
            addVelocity(0, -0.025, 0);
        }

        if (isBouncy() && isTouchingWater()) {
            setVelocity(getVelocity().multiply(0.3).add(0, 0.05125, 0));
            inWaterTime++;
        } else {
            inWaterTime = 0;
        }
    }

    @Override
    public void onPlayerCollision(PlayerEntity player) {

        if (getEntityWorld().isClient() || isNoClip() || shake > 0) {
            return;
        }

        if (inWaterTime <= 0) {
            super.onPlayerCollision(player);
        } else if (tryPickup(player)) {
            player.sendPickup(this, 1);
            discard();
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        if (isBouncy()) {
            setVelocity(getVelocity().multiply(-0.1, -0.3, -0.1));
            setYaw(getYaw() + 180);
            lastYaw += 180;
            return;
        } else {
            ItemStack stack = asItemStack();
            if (stack.isIn(UTags.Items.HORSE_SHOES)) {
                if (getEntityWorld() instanceof ServerWorld sw) {
                    stack.damage(1 + random.nextInt(10), sw, null, i -> {
                        playSound(USounds.Vanilla.ENTITY_ITEM_BREAK.value(), 1, 1);
                    });
                    if (!stack.isEmpty()) {
                        dropStack(sw, stack);
                    }
                    discard();
                }
            }
        }
        super.onEntityHit(hit);
    }

    @Override
    public DamageSources getDamageSources() {
        return new DamageSources(getRegistryManager()) {
            @Override
            public DamageSource arrow(PersistentProjectileEntity source, @Nullable Entity attacker) {
                return create(damageType, source, attacker);
            }
        };
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        BlockPos buttonPos = hit.getBlockPos().offset(hit.getSide());
        BlockState state = getEntityWorld().getBlockState(buttonPos);

        @Nullable
        PlayerEntity player = this.getOwner() instanceof PlayerEntity p ? p : null;

        if (state.isIn(BlockTags.WOODEN_BUTTONS) && state.getBlock() instanceof ButtonBlock button) {
            button.powerOn(state, getEntityWorld(), buttonPos, player);
        } else if (state.getBlock() instanceof LeverBlock lever) {
            lever.togglePower(state, getEntityWorld(), buttonPos, player);
        }

        BlockPos belowPos = buttonPos.down();
        BlockState below = getEntityWorld().getBlockState(belowPos);
        ItemStack stack = getStack();
        if (below.getBlock() instanceof HopperBlock) {
            BlockEntity e = getEntityWorld().getBlockEntity(belowPos);
            if (e instanceof Inventory inventory) {
                for (int i = 0; i < inventory.size(); i++) {
                    ItemStack slotStack = inventory.getStack(i);
                    if (slotStack.isEmpty()) {
                        inventory.setStack(i, stack);
                        discard();
                        break;
                    }

                    if (ItemStack.areItemsAndComponentsEqual(slotStack, stack) && slotStack.getCount() < slotStack.getMaxCount()) {
                        slotStack.increment(1);
                        discard();
                        break;
                    }
                }
            }
        }

        if (getVelocity().length() > 0.2F) {
            boolean ownerCanModify = !getEntityWorld().isClient() && Caster.of(getOwner()).filter(pony -> pony.canModifyAt(hit.getBlockPos())).isPresent();

            if (ownerCanModify && ((ServerWorld)getEntityWorld()).getGameRules().getValue(GameRules.DO_MOB_GRIEFING)) {
                if ((!isBouncy() || getEntityWorld().random.nextInt(200) == 0) && getEntityWorld().getBlockState(hit.getBlockPos()).isIn(UTags.Blocks.FRAGILE)) {
                    getEntityWorld().breakBlock(hit.getBlockPos(), true);
                }
            }

            if (isBouncy()) {
                Direction.Axis side = hit.getSide().getAxis();

                double randomisation = ((getEntityWorld().random.nextFloat() - 0.5F) / 5);

                double inflectionAmount = randomisation + -0.4;
                double deflectionAmount = randomisation + 0.3;

                if (side == Direction.Axis.X) {
                    setVelocity(getVelocity().multiply(inflectionAmount, deflectionAmount, deflectionAmount));
                }

                if (side == Direction.Axis.Y) {
                    setVelocity(getVelocity().multiply(deflectionAmount, inflectionAmount, deflectionAmount));
                }

                if (side == Direction.Axis.Z) {
                    setVelocity(getVelocity().multiply(deflectionAmount, deflectionAmount, inflectionAmount));
                }

                addVelocity(
                        ((getEntityWorld().random.nextFloat() - 0.5F) / 5),
                        ((getEntityWorld().random.nextFloat() - 0.5F) / 5),
                        ((getEntityWorld().random.nextFloat() - 0.5F) / 5)
                );
            } else {
                super.onBlockHit(hit);
            }
        } else {
            super.onBlockHit(hit);
        }

        setSound(state.getSoundGroup().getStepSound());
        emitGameEvent(GameEvent.STEP);

        if (!isBouncy()) {
            if (stack.isIn(UTags.Items.HORSE_SHOES)) {
                if (getEntityWorld() instanceof ServerWorld sw) {
                    stack.damage(1 + random.nextInt(10), sw, null, i -> {
                        playSound(USounds.Vanilla.ENTITY_ITEM_BREAK.value(), 1, 1);
                    });
                }
                if (stack.isEmpty()) {
                    discard();
                    return;
                }
            }

            getEntityWorld().playSoundFromEntity(null, this, getHitSound(), SoundCategory.BLOCKS, 0.6F, 1);
        } else {
            getEntityWorld().playSoundFromEntity(null, this, state.getSoundGroup().getStepSound(), SoundCategory.BLOCKS, 1, 1);
        }
    }

    @Override
    public boolean canBreakBlocks(ServerWorld world) {
        return !isBouncy() && super.canBreakBlocks(world);
    }

    @Override
    protected SoundEvent getHitSound() {
        if (getStack().isIn(UTags.Items.HORSE_SHOES)) {
            return USounds.Vanilla.ITEM_TRIDENT_HIT_GROUND;
        }
        return isBouncy() ? USounds.ITEM_MUFFIN_BOUNCE.value() : USounds.ITEM_ROCK_LAND;
    }

    @Override
    public void writeCustomData(WriteView output) {
        super.writeCustomData(output);
        ItemStack stack = getStack();
        if (!stack.isEmpty()) {
            output.put("item", ItemStack.CODEC, stack);
        }
        output.putString("damageType", damageType.getValue().toString());
    }

    @Override
    public void readCustomData(ReadView input) {
        super.readCustomData(input);
        input.read("item", ItemStack.CODEC).ifPresent(this::setStack);
        input.read("damageType", DAMAGE_TYPE_CODEC).ifPresent(this::setDamageType);
    }
}
