package dev.charsheet.rules;

import java.util.Arrays;
import java.util.List;

/** The multiclass spellcaster table of the Player's Handbook (2014), which equals the full caster table. */
public final class SpellSlotTable {

    private static final int SPELL_LEVELS = 9;

    private static final int[][] SLOTS_BY_CASTER_LEVEL = {
        {2},
        {3},
        {4, 2},
        {4, 3},
        {4, 3, 2},
        {4, 3, 3},
        {4, 3, 3, 1},
        {4, 3, 3, 2},
        {4, 3, 3, 3, 1},
        {4, 3, 3, 3, 2},
        {4, 3, 3, 3, 2, 1},
        {4, 3, 3, 3, 2, 1},
        {4, 3, 3, 3, 2, 1, 1},
        {4, 3, 3, 3, 2, 1, 1},
        {4, 3, 3, 3, 2, 1, 1, 1},
        {4, 3, 3, 3, 2, 1, 1, 1},
        {4, 3, 3, 3, 2, 1, 1, 1, 1},
        {4, 3, 3, 3, 3, 1, 1, 1, 1},
        {4, 3, 3, 3, 3, 2, 1, 1, 1},
        {4, 3, 3, 3, 3, 2, 2, 1, 1},
    };

    private SpellSlotTable() {
    }

    /** Slots for spell levels 1 to 9. Caster level 0 means no slots. */
    public static List<Integer> forCasterLevel(int casterLevel) {
        int[] row = casterLevel == 0 ? new int[0] : SLOTS_BY_CASTER_LEVEL[casterLevel - 1];
        return Arrays.stream(Arrays.copyOf(row, SPELL_LEVELS)).boxed().toList();
    }
}
