package dev.charsheet.rules;

import java.util.List;

/**
 * Levels in one class. {@code hitPointRolls} holds what the player rolled for each level, levels without a roll
 * count as the average.
 */
public record ClassLevel(CharacterClass characterClass, int level, List<Integer> hitPointRolls) {

    public ClassLevel {
        hitPointRolls = List.copyOf(hitPointRolls);
        int hitDie = characterClass.hitDie();
        if (level < 1 || hitPointRolls.size() > level
                || hitPointRolls.stream().anyMatch(roll -> roll < 1 || roll > hitDie)) {
            throw new IllegalArgumentException("Invalid %s level %d with rolls %s"
                    .formatted(characterClass.name(), level, hitPointRolls));
        }
    }

    /** Levels whose hit points are all the average. */
    public ClassLevel(CharacterClass characterClass, int level) {
        this(characterClass, level, List.of());
    }
}
