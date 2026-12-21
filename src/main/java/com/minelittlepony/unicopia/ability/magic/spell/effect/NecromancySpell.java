package com.minelittlepony.unicopia.ability.magic.spell.effect;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.google.common.base.Suppliers;
import com.minelittlepony.unicopia.USounds;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.spell.AbstractAreaEffectSpell;
import com.minelittlepony.unicopia.ability.magic.spell.Situation;
import com.minelittlepony.unicopia.ability.magic.spell.attribute.AttributeFormat;
import com.minelittlepony.unicopia.ability.magic.spell.attribute.SpellAttribute;
import com.minelittlepony.unicopia.ability.magic.spell.attribute.SpellAttributeType;
import com.minelittlepony.unicopia.ability.magic.spell.attribute.TooltipFactory;
import com.minelittlepony.unicopia.ability.magic.spell.trait.Trait;
import com.minelittlepony.unicopia.entity.Creature;
import com.minelittlepony.unicopia.entity.EntityReference;
import com.minelittlepony.unicopia.entity.Equine;
import com.minelittlepony.unicopia.projectile.MagicBeamEntity;
import com.minelittlepony.unicopia.projectile.MagicProjectileEntity;
import com.minelittlepony.unicopia.projectile.ProjectileDelegate;
import com.minelittlepony.unicopia.util.Weighted;
import com.minelittlepony.unicopia.util.shape.Shape;
import com.minelittlepony.unicopia.util.shape.Sphere;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.*;
import net.minecraft.entity.conversion.EntityConversionContext;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.WorldEvents;

/**
 * An area-effect spell that summons the undead.
 */
public class NecromancySpell extends AbstractAreaEffectSpell implements ProjectileDelegate.EntityHitListener, ProjectileDelegate.BlockHitListener {
    private final Supplier<Optional<EntityType<? extends LivingEntity>>> spawnPool = new Weighted.Builder<EntityType<? extends LivingEntity>>()
            .put(7, EntityType.ZOMBIE)
            .put(4, EntityType.HUSK)
            .put(3, EntityType.DROWNED)
            .put(2, EntityType.ZOMBIFIED_PIGLIN)
            .put(1, EntityType.ZOMBIE_VILLAGER)
            .build();

    static final Supplier<Map<Predicate<Entity>, EntityType<? extends MobEntity>>> NECROMANTIC_CONVERSIONS = Suppliers.memoize(() -> Map.of(
            match(EntityType.PIGLIN), EntityType.ZOMBIFIED_PIGLIN,
            match(EntityType.HOGLIN), EntityType.ZOGLIN,
            match(EntityType.HORSE), EntityType.ZOMBIE_HORSE,
            match(EntityType.DONKEY), EntityType.SKELETON_HORSE,
            match(EntityType.ZOMBIE), EntityType.HUSK,
            match(EntityType.SKELETON), EntityType.WITHER_SKELETON,
            match(EntityType.WANDERING_TRADER), EntityType.WITCH,
            match(EntityType.WITHER), EntityType.WARDEN,
            match(EntityType.WARDEN), EntityType.RABBIT,
            (e -> e instanceof VillagerEntity), EntityType.ZOMBIE_VILLAGER
    ));
    static final Supplier<Item[][]> GEAR = Suppliers.memoize(() -> new Item[][]{
            { Items.LEATHER_HELMET, Items.TURTLE_HELMET, Items.IRON_HELMET, Items.GOLDEN_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET },
            { Items.LEATHER_CHESTPLATE, Items.IRON_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE },
            { Items.LEATHER_LEGGINGS, Items.IRON_LEGGINGS, Items.GOLDEN_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS },
            { Items.LEATHER_BOOTS, Items.IRON_BOOTS, Items.GOLDEN_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS },
            { Items.STONE_SHOVEL, Items.IRON_SHOVEL, Items.GOLDEN_SHOVEL,
              Items.STONE_SWORD, Items.IRON_SWORD, Items.GOLDEN_SWORD,
              Items.STONE_AXE, Items.IRON_AXE, Items.GOLDEN_AXE, Items.DIAMOND_AXE,
              Items.DIAMOND_SHOVEL, Items.DIAMOND_SWORD
            }
    });

    static Predicate<Entity> match(EntityType<?> type) {
        return e -> e.getType() == type;
    }

    static final SpellAttribute<Integer> WAVE_SIZE = SpellAttribute.create(SpellAttributeType.WAVE_SIZE, AttributeFormat.REGULAR, AttributeFormat.PERCENTAGE, Trait.CHAOS, chaos -> 10 + (int)MathHelper.clamp(chaos, 0, 10));
    static final TooltipFactory TOOLTIP = TooltipFactory.of(RANGE, WAVE_SIZE);

    private final List<EntityReference<LivingEntity>> summonedEntities = new ArrayList<>();

    private int spawnCountdown;

    protected NecromancySpell(CustomisedSpellType<?> type) {
        super(type);
    }

    @Override
    public boolean tick(Caster<?> source, Situation situation) {

        float radius = source.getLevel().getScaled(4) * 4 + RANGE.get(getTraits());

        if (radius <= 0) {
            return false;
        }

        boolean rainy = source.asWorld().hasRain(source.getOrigin());

        source.spawnParticles(new Sphere(true, radius * 2), rainy ? 98 : 125, pos -> {
            BlockPos bpos = BlockPos.ofFloored(pos);

            if (source.asWorld().isAir(bpos) && !source.asWorld().isAir(bpos.down())) {
                source.addParticle(source.asWorld().hasRain(bpos) ? ParticleTypes.SMOKE : ParticleTypes.FLAME, pos, Vec3d.ZERO);
            }
        });

        if (source.isClient() || source.asWorld().getDifficulty() == Difficulty.PEACEFUL) {
            return true;
        }

        summonedEntities.removeIf(ref -> ref.getOrEmpty(source.asWorld()).filter(e -> {
            if (e.isRemoved()) {
                return false;
            }
            if (e.getEntityPos().distanceTo(source.getOriginVector()) > radius * 2) {
                e.getEntityWorld().sendEntityStatus(e, (byte)60);
                Vec3d pos = source.getOriginVector();
                e.setPos(pos.x, pos.y, pos.z);
            }
            return true;
        }).isEmpty());

        if (--spawnCountdown > 0 && !summonedEntities.isEmpty()) {
            return true;
        }
        // TODO: refactory speed attribute
        // TODO: weather resistant attribute
        spawnCountdown = 1200 + source.asWorld().random.nextInt(rainy ? 2000 : 1000);

        float additional = source.asServerWorld().getLocalDifficulty(source.getOrigin()).getLocalDifficulty() + WAVE_SIZE.get(getTraits());

        if (summonedEntities.size() > additional) {
            return true;
        }

        Shape affectRegion = new Sphere(false, radius);

        for (int i = 0; i < 10; i++) {
            Vec3d pos = affectRegion.computePoint(source.asWorld().random).add(source.getOriginVector());

            BlockPos loc = BlockPos.ofFloored(pos);

            if (source.asWorld().isAir(loc.up()) && !source.asWorld().isAir(loc)) {
                spawnPool.get().ifPresent(type -> {
                    spawnMonster(source, pos, type);
                });
            }
        }

        return true;
    }

    @Override
    protected void onDestroyed(Caster<?> caster) {
        super.onDestroyed(caster);
        if (caster.isClient()) {
            return;
        }
        LivingEntity master = caster.getMaster();
        summonedEntities.forEach(ref -> {
            ref.ifPresent(caster.asWorld(), e -> {
                if (caster.asWorld() instanceof ServerWorld sw) {
                    EnchantmentHelper.onTargetDamaged(sw, e, e.getDamageSources().indirectMagic(e, master));
                }
                e.getEntityWorld().sendEntityStatus(e, EntityStatuses.ADD_DEATH_PARTICLES);
                e.discard();
            });
        });
    }

    protected void spawnMonster(Caster<?> source, Vec3d pos, EntityType<? extends LivingEntity> type) {
        LivingEntity minion = type.create(source.asWorld(), SpawnReason.EVENT);

        if (!source.subtractEnergyCost(3)) {
            setDead();
        }

        minion.updatePositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
        minion.setVelocity(0, 0.3, 0);

        source.asWorld().syncWorldEvent(WorldEvents.DRAGON_BREATH_CLOUD_SPAWNS, minion.getBlockPos(), 0);
        source.playSound(USounds.SPELL_NECROMANCY_ACTIVATE, 1, 0.3F);
        source.spawnParticles(ParticleTypes.LARGE_SMOKE, 10);

        int level = source.getLevel().get();
        float levelSqr = MathHelper.clamp(level * level, 0, source.getLevel().getMax());
        float powerScale = levelSqr / source.getLevel().getMax();

        var gear = GEAR.get();
        for (int i = source.asWorld().random.nextInt(gear.length); i < gear.length; i++) {
            ItemStack pick = gear[i][(int)(powerScale * gear[i].length) % gear[i].length].getDefaultStack();

            minion.equipStack(minion.getPreferredEquipmentSlot(pick), pick);

            if (source.asWorld().random.nextFloat() > powerScale) {
                break;
            }
        }

        Equine.of(minion).filter(eq -> eq instanceof Creature).ifPresent(eq -> {
            ((Creature)eq).setMaster(source);
            if (source.asWorld().random.nextFloat() < source.getCorruption().getScaled(1)) {
                ((Creature)eq).setDiscorded(true);
            }
        });

        source.asWorld().spawnEntity(minion);
        summonedEntities.add(new EntityReference<>(minion));
    }

    @Override
    public void toNBT(NbtCompound compound, WrapperLookup lookup) {
        super.toNBT(compound, lookup);
        compound.putInt("spawnCountdown", spawnCountdown);
        if (summonedEntities.size() > 0) {
            NbtList list = new NbtList();
            summonedEntities.forEach(ref -> list.add(ref.toNBT(lookup)));
            compound.put("summonedEntities", list);
        }
    }

    @Override
    public void fromNBT(NbtCompound compound, WrapperLookup lookup) {
        super.fromNBT(compound, lookup);
        spawnCountdown = compound.getInt("spawnCountdown", 0);
        summonedEntities.clear();
        compound.getList("summonedEntities").ifPresent(l -> l.forEach(tag -> {
            summonedEntities.add(new EntityReference<>((NbtCompound)tag, lookup));
        }));
    }

    @Override
    public void onImpact(MagicProjectileEntity projectile, BlockHitResult hit) {
        if (!(projectile instanceof MagicBeamEntity source)) {
            return;
        }

        Shape affectRegion = new Sphere(false, 3);

        for (int i = 0; i < 10; i++) {
            Vec3d pos = affectRegion.computePoint(source.asWorld().random).add(source.getOriginVector());

            BlockPos loc = BlockPos.ofFloored(pos);

            if (source.asWorld().isAir(loc.up()) && !source.asWorld().isAir(loc)) {
                spawnPool.get().ifPresent(type -> {
                    spawnMonster(source, pos, type);
                });
            }
        }

        summonedEntities.clear();
    }

    @Override
    public void onImpact(MagicProjectileEntity projectile, EntityHitResult hit) {
        NECROMANTIC_CONVERSIONS.get().entrySet().stream().filter(entry -> entry.getKey().test(hit.getEntity())).findFirst().ifPresent(entry -> {
            MobEntity target = ((MobEntity)hit.getEntity());
            target.convertTo(entry.getValue(), EntityConversionContext.create(target, true, true), newEntity -> {
                newEntity.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 200, 0));
            });
        });
    }
}
