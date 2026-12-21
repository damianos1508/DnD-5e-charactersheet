package dev.charsheet.rules;

import java.util.List;

/**
 * Levels in one class. {@code hitPointRolls} holds what the player rolled for each level, levels without a roll
 * count as the average.
 */
public record ClassLevel(CharacterClass characterClass, int level, List<Integer> hitPointRolls) {

    public ClassLevel {
        hitPointRolls = List.copyOf(hitPointRolls);
        String name = characterClass.name();
        int hitDie = characterClass.hitDie();
        // The messages reach the player as they are, see SheetCalculator.
        if (level < 1) {
            throw new IllegalArgumentException(name + " needs a level of at least 1");
        }
        if (hitPointRolls.size() > level) {
            throw new IllegalArgumentException("%s has %d hit point rolls for %d levels"
                    .formatted(name, hitPointRolls.size(), level));
        }
        if (hitPointRolls.stream().anyMatch(roll -> roll < 1 || roll > hitDie)) {
            throw new IllegalArgumentException("%s hit point rolls must be 1 to %d, got %s"
                    .formatted(name, hitDie, hitPointRolls));
        }
    }

    /** Levels whose hit points are all the average. */
    public ClassLevel(CharacterClass characterClass, int level) {
        this(characterClass, level, List.of());
    }
}
