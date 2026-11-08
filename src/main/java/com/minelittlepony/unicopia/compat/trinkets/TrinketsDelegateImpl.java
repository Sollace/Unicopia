package com.minelittlepony.unicopia.compat.trinkets;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.container.SpellbookScreenHandler;
import com.minelittlepony.unicopia.item.enchantment.EnchantmentUtil;
import com.minelittlepony.unicopia.item.enchantment.UEnchantments;
import com.minelittlepony.unicopia.util.InventoryUtil;

import io.wispforest.accessories.api.AccessoriesCapability;
import io.wispforest.accessories.api.AccessoriesContainer;
import io.wispforest.accessories.api.core.AccessoryRegistry;
import io.wispforest.accessories.api.events.DropRule;
import io.wispforest.accessories.api.events.OnDropCallback;
import io.wispforest.accessories.api.menu.AccessoriesBasedSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

public class TrinketsDelegateImpl implements TrinketsDelegate {
    public static final TrinketsDelegateImpl INSTANCE = new TrinketsDelegateImpl();

    @Override
    public void bootstrap() {
        OnDropCallback.EVENT.register((rule, stack, ref, entity) -> {
            if (EnchantmentUtil.getLevel(UEnchantments.HEART_BOUND, stack) > 0) {
                return DropRule.KEEP;
            }
            return rule;
        });
    }

    @Override
    public boolean equipStack(LivingEntity entity, ItemStack stack) {
        return getTrinketComponent(entity).map(component -> component.attemptToEquipAccessory(stack, true)).isPresent();
    }

    @Override
    public void registerTrinket(Item item) {
        AccessoryRegistry.register(item, new UnicopiaTrinket(item));
    }

    private Optional<AccessoriesCapability> getTrinketComponent(LivingEntity entity) {
        try {
            return AccessoriesCapability.getOptionally(entity);
        } catch (Throwable ingnored) {}
        return Optional.empty();
    }

    private Optional<AccessoriesContainer> getContainer(LivingEntity entity, SlotKey slot) {
        return getTrinketComponent(entity).stream()
                .flatMap(component -> slot.alternateNames().stream().map(component.getContainers()::get))
                .filter(Objects::nonNull)
                .findFirst();
    }

    @Override
    public Stream<EquippedStack> getEquipped(LivingEntity entity, SlotKey slot, @Nullable Predicate<ItemStack> predicate) {
        return getContainer(entity, slot).stream().flatMap(container -> {
            var inventory = container.getAccessories();
            return InventoryUtil.slots(inventory).map(index -> {
                ItemStack stack = inventory.getStack(index);
                if (stack.isEmpty() || !(predicate == null || predicate.test(inventory.getStack(index)))) {
                    return null;
                }
                return new EquippedStack(stack, () -> {}, newStack -> inventory.setStack(index, newStack), newItem -> container.markChanged());
            }).filter(Objects::nonNull);
        });
    }

    @Override
    public Optional<Slot> createSlot(SpellbookScreenHandler handler, LivingEntity entity, SlotKey slot, int i, int x, int y) {
        return getContainer(entity, slot).map(container -> new SpellbookTrinketSlot(handler, AccessoriesBasedSlot.of(container.capability().entity(), container.slotType(), i, x, y)));
    }

    @Override
    public boolean isTrinketSlot(Slot slot) {
        return slot instanceof AccessoriesBasedSlot || slot instanceof SpellbookTrinketSlot;
    }
}
