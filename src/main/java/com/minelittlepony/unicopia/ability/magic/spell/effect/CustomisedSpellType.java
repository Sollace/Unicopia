package com.minelittlepony.unicopia.ability.magic.spell.effect;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.minelittlepony.unicopia.InteractionManager;
import com.minelittlepony.unicopia.ability.magic.Caster;
import com.minelittlepony.unicopia.ability.magic.SpellPredicate;
import com.minelittlepony.unicopia.ability.magic.spell.CastingMethod;
import com.minelittlepony.unicopia.ability.magic.spell.Spell;
import com.minelittlepony.unicopia.ability.magic.spell.trait.SpellTraits;
import com.minelittlepony.unicopia.client.TextHelper;
import com.minelittlepony.unicopia.entity.effect.EffectUtils;
import com.minelittlepony.unicopia.item.component.UDataComponentTypes;
import com.minelittlepony.unicopia.util.TypedActionResult;
import com.minelittlepony.unicopia.util.Untyped;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.component.ComponentsAccess;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipAppender;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public record CustomisedSpellType<T extends Spell> (
        SpellType<T> type,
        SpellTraits traits,
        Supplier<SpellTraits> traitsDifferenceSupplier
    ) implements SpellPredicate<T>, TooltipAppender {
    public static final MapCodec<CustomisedSpellType<?>> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        SpellType.CODEC.fieldOf("effect_id").forGetter(CustomisedSpellType::type),
        SpellTraits.CODEC.fieldOf("traits").forGetter(CustomisedSpellType::traits)
    ).apply(i, (type, traits) -> type.withTraits(traits)));
    public static final PacketCodec<RegistryByteBuf, CustomisedSpellType<?>> PACKET_CODEC = PacketCodec.tuple(
            SpellType.PACKET_CODEC, CustomisedSpellType::type,
            SpellTraits.PACKET_CODEC, CustomisedSpellType::traits,
            SpellType::withTraits
    );

    public static <T extends Spell> CustomisedSpellType<T> empty() {
        return SpellType.<T>empty().withTraits();
    }

    public static <T extends Spell> MapCodec<CustomisedSpellType<T>> codec() {
        return Untyped.cast(CODEC);
    }

    public boolean isEmpty() {
        return type.isEmpty();
    }

    public boolean isStackable() {
        return type().isStackable();
    }

    public SpellTraits relativeTraits() {
        return traitsDifferenceSupplier.get();
    }

    @Nullable
    public T create() {
        try {
            return type.getFactory().create(this);
        } catch (Exception e) {
            e.printStackTrace();
        }

        return null;
    }

    @Nullable
    public T create(NbtCompound compound, WrapperLookup lookup) {
        T spell = create();
        if (spell != null) {
            spell.fromNBT(compound, lookup);
        }
        return spell;
    }

    @Nullable
    public T apply(Caster<?> caster, CastingMethod method) {
        if (isEmpty()) {
            return null;
        }

        T spell = create();
        if (spell != null) {
            Spell s = spell.prepareForCast(caster, method);
            if (s != null && s.apply(caster)) {
                return spell;
            }
        }

        return null;
    }

    @Override
    public boolean test(@Nullable Spell spell) {
        return spell != null && spell.getTypeAndTraits().equals(this);
    }

    public ItemStack getDefaultStack() {
        return traits.applyTo(type.getDefualtStack());
    }

    public ItemStack applyTo(ItemStack stack) {
        if (stack.isEmpty() || type.isEmpty()) {
            stack.remove(UDataComponentTypes.STORED_SPELL);
            stack.remove(UDataComponentTypes.SPELL_TRAITS);
            return stack;
        }
        stack.set(UDataComponentTypes.STORED_SPELL, type);
        return traits().applyTo(stack);
    }

    @Override
    public void appendTooltip(Item.TooltipContext context, Consumer<Text> textConsumer, TooltipType type, ComponentsAccess components) {
        if (isEmpty()) {
            return;
        }
        MutableText lore = Text.translatable(type().getTranslationKey() + ".lore").formatted(type().getAffinity().getColor());

        if (!InteractionManager.getInstance().getClientSpecies().canCast()) {
            lore = lore.formatted(Formatting.OBFUSCATED);
        }
        TextHelper.wrap(lore, 180).forEach(textConsumer);
        float corruption = ((int)traits().getCorruption() * 10) + type().getAffinity().getCorruption();
        List<Text> modifiers = new ArrayList<>();
        type().getTooltip().appendTooltip(this, modifiers);
        if (corruption != 0) {
            modifiers.add(EffectUtils.formatModifierChange("affinity.unicopia.corruption", corruption, true));
        }
        if (!modifiers.isEmpty()) {
            textConsumer.accept(Text.empty());
            textConsumer.accept(Text.translatable("affinity.unicopia.when_cast").formatted(Formatting.GRAY));
            modifiers.forEach(textConsumer);
        }
    }

    public TypedActionResult<CustomisedSpellType<?>> toAction() {
        return isEmpty() ? TypedActionResult.fail(this) : TypedActionResult.pass(this);
    }
}
