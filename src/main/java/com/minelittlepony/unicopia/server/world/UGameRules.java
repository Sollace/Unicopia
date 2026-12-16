package com.minelittlepony.unicopia.server.world;

import java.util.function.ToIntFunction;

import com.minelittlepony.unicopia.Unicopia;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.Codec;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.resource.featuretoggle.FeatureSet;
import net.minecraft.world.rule.GameRule;
import net.minecraft.world.rule.GameRuleCategory;
import net.minecraft.world.rule.GameRuleType;
import net.minecraft.world.rule.GameRuleVisitor;
import net.minecraft.world.rule.GameRules;

public interface UGameRules {
    GameRule<Boolean> SWAP_TRIBE_ON_DEATH = bool("swapTribeOnDeath", GameRuleCategory.SPAWNING, false);
    GameRule<Boolean> ANNOUNCE_TRIBE_JOINS = bool("announceTribeJoins", GameRuleCategory.SPAWNING, false);
    GameRule<Boolean> DO_NOCTURNAL_BAT_PONIES = bool("doNocturnalBatPonies", GameRuleCategory.PLAYER, true);
    GameRule<Integer> WEATHER_EFFECTS_STRENGTH = integer("weatherEffectsStrength", GameRuleCategory.MISC, 100, 0, 100);
    GameRule<Boolean> DO_TIME_MAGIC = bool("doTimeMagic", GameRuleCategory.PLAYER, true);
    GameRule<Integer> MAX_DARK_VORTEX_SIZE = integer("maxDarkVortexSize", GameRuleCategory.PLAYER, 20, 1, 25);

    private static GameRule<Integer> integer(String name, GameRuleCategory category, int defaultValue, int minValue, int maxValue) {
        return register(name, category, GameRuleType.INT, IntegerArgumentType.integer(minValue, maxValue), Codec.intRange(minValue, maxValue), defaultValue, GameRuleVisitor::visitInt, v -> v);
    }

    private static GameRule<Boolean> bool(String name, GameRuleCategory category, boolean defaultValue) {
        return register(name, category, GameRuleType.BOOL, BoolArgumentType.bool(), Codec.BOOL, defaultValue, GameRuleVisitor::visitBoolean, value -> value ? 1 : 0);
    }

    private static <T> GameRule<T> register(String name, GameRuleCategory category, GameRuleType type, ArgumentType<T> argumentType, Codec<T> codec, T defaultValue, GameRules.Acceptor<T> acceptor, ToIntFunction<T> commandResultSupplier) {
        return Registry.register(Registries.GAME_RULE, Unicopia.id(name), new GameRule<>(category, type, argumentType, acceptor, codec, commandResultSupplier, defaultValue, FeatureSet.empty()));
    }

    static void bootstrap() { }
}
