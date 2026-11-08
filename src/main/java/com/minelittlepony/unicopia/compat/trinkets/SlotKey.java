package com.minelittlepony.unicopia.compat.trinkets;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;

public record SlotKey(String group, String name, Set<String> alternateNames) implements Comparable<SlotKey> {
    private static final Interner<SlotKey> INTERNER = Interners.newWeakInterner();

    public static final SlotKey MAIN_GLOVE = SlotKey.of("hand", "glove", Set.of("wrist", "accessories:wrist"));
    public static final SlotKey SECONDARY_GLOVE = SlotKey.of("offhand", "glove", Set.of("offhand_wrist", "unicopia-offhand_wrist", "unicopia/offhand_writst", "unicopia:offhand_wrist"));
    public static final SlotKey NECKLACE = SlotKey.of("chest", "necklace", Set.of("necklace", "accessories:necklace"));
    public static final SlotKey FACE = SlotKey.of("head", "face", Set.of("face", "accessories:face"));

    public static final Set<SlotKey> ALL = new TreeSet<>(List.of(MAIN_GLOVE, SECONDARY_GLOVE, NECKLACE, FACE));

    public static SlotKey of(String group, String name) {
        return of(group, name, Set.of(name));
    }

    public static SlotKey of(String group, String name, Set<String> alternateNames) {
        return INTERNER.intern(new SlotKey(group, name, alternateNames));
    }

    @Override
    public int compareTo(SlotKey o) {
        int g = group.compareTo(o.group());
        if (g == 0) {
            g = name.compareTo(o.name());
        }
        return g;
    }

    @Override
    public String toString() {
        return group + ":" + name;
    }
}
