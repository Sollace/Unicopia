package com.minelittlepony.unicopia;

import java.util.Optional;

import net.minecraft.text.Text;
import net.minecraft.world.attribute.BedRule;

public class BedRules {
    public static final BedRule SUCCESS = new BedRule(BedRule.Condition.ALWAYS, BedRule.Condition.NEVER, false, Optional.empty());
    public static final BedRule WHEN_LIGHT = failure(Text.translatable("block.unicopia.bed.no_sleep.nocturnal"));
    public static final BedRule NOT_TIRED = failure(Text.translatable("block.unicopia.bed.not_tired"));
    public static final BedRule NOT_SAFE = failure(Text.translatable("block.unicopia.bed.not_safe"));

    static BedRule failure(Text reason) {
        return new BedRule(BedRule.Condition.NEVER, BedRule.Condition.NEVER, false, Optional.of(reason));
    }
}
