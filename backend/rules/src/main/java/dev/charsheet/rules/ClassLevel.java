package dev.charsheet.rules;

import java.util.List;
import java.util.Set;

/**
 * Levels in one class. {@code hitPointRolls} holds what the player rolled for each level, levels without a roll
 * count as the average.
 */
public record ClassLevel(String className, int level, int hitDie, List<Integer> hitPointRolls) {

    private static final Set<Integer> HIT_DICE = Set.of(6, 8, 10, 12);

    public ClassLevel {
        hitPointRolls = List.copyOf(hitPointRolls);
        if (level < 1 || !HIT_DICE.contains(hitDie) || hitPointRolls.size() > level
                || hitPointRolls.stream().anyMatch(roll -> roll < 1 || roll > hitDie)) {
            throw new IllegalArgumentException(
                    "Invalid %s level %d with d%d and rolls %s".formatted(className, level, hitDie, hitPointRolls));
        }
    }

    /** Levels whose hit points are all the average. */
    public ClassLevel(String className, int level, int hitDie) {
        this(className, level, hitDie, List.of());
    }
}
