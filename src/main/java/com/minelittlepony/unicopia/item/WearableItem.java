package com.minelittlepony.unicopia.item;

import com.minelittlepony.unicopia.compat.trinkets.TrinketsDelegate;

import net.minecraft.block.DispenserBlock;
import net.minecraft.block.dispenser.DispenserBehavior;
import net.minecraft.block.dispenser.ItemDispenserBehavior;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;
import net.minecraft.world.World;

public abstract class WearableItem extends Item {

    public WearableItem(Item.Settings settings, RegistryEntry<SoundEvent> equipSound, EquipmentSlot defaultSlot) {
        super(settings.component(DataComponentTypes.EQUIPPABLE, createEquippable(equipSound, defaultSlot)));
        DispenserBlock.registerBehavior(this, DISPENSER_BEHAVIOR);
        TrinketsDelegate.getInstance(null).registerTrinket(this);
    }

    public static EquippableComponent createEquippable(RegistryEntry<SoundEvent> equipSound, EquipmentSlot slot) {
        return EquippableComponent.builder(slot)
                .equipSound(equipSound)
                .build();
    }

    @Override
    public ActionResult use(World world, PlayerEntity player, Hand hand) {
        return TrinketsDelegate.getInstance(player).equipStack(player, player.getStackInHand(hand)) ? ActionResult.SUCCESS : ActionResult.FAIL;
    }

    public static boolean dispenseArmor(BlockPointer pointer, ItemStack armor) {
        return pointer.world().getEntitiesByClass(
                    LivingEntity.class,
                    new Box(pointer.pos().offset(pointer.state().get(DispenserBlock.FACING))),
                    EntityPredicates.EXCEPT_SPECTATOR
                )
                .stream()
                .filter(entity -> TrinketsDelegate.getInstance(entity).equipStack(entity, armor))
                .findFirst()
                .isPresent();
    }

    private static final DispenserBehavior DISPENSER_BEHAVIOR = new ItemDispenserBehavior(){
        @Override
        protected ItemStack dispenseSilently(BlockPointer pointer, ItemStack stack) {
            return dispenseArmor(pointer, stack) ? stack : super.dispenseSilently(pointer, stack);
        }
    };
}
