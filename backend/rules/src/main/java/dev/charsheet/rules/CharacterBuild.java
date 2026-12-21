package dev.charsheet.rules;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Everything the player chose: the only input of the rules engine. The first class level is the class the character
 * started with. {@code armorClassFormulas} only apply while no armor is worn. {@code coins} counts coins of every kind,
 * since they all weigh the same.
 */
public record CharacterBuild(
        Map<Ability, Integer> baseScores,
        List<ClassLevel> classLevels,
        boolean jackOfAllTrades,
        Optional<Armor> armor,
        List<ArmorClassFormula> armorClassFormulas,
        List<Modifier> modifiers,
        List<InventoryItem> inventory,
        int coins) {

    private static final int MAX_LEVEL = 20;

    public CharacterBuild {
        baseScores = Map.copyOf(baseScores);
        classLevels = List.copyOf(classLevels);
        armorClassFormulas = List.copyOf(armorClassFormulas);
        modifiers = List.copyOf(modifiers);
        inventory = List.copyOf(inventory);
        if (coins < 0) {
            throw new IllegalArgumentException("Coins cannot be negative: " + coins);
        }
        if (baseScores.size() != Ability.values().length) {
            throw new IllegalArgumentException("All six ability scores are required, got " + baseScores.keySet());
        }
        int totalLevel = totalLevel(classLevels);
        if (totalLevel < 1 || totalLevel > MAX_LEVEL) {
            throw new IllegalArgumentException("The class levels add up to %d, a character has 1 to %d levels"
                    .formatted(totalLevel, MAX_LEVEL));
        }
        ClassLevel startingClass = classLevels.getFirst();
        if (startingClass.hitPointRolls().size() >= startingClass.level()) {
            throw new IllegalArgumentException("The first character level always has maximum hit points, so "
                    + startingClass.characterClass().name() + " allows one roll less than its levels");
        }
    }

    /** A build without inventory and coins. */
    public CharacterBuild(Map<Ability, Integer> baseScores, List<ClassLevel> classLevels, boolean jackOfAllTrades,
            Optional<Armor> armor, List<ArmorClassFormula> armorClassFormulas, List<Modifier> modifiers) {
        this(baseScores, classLevels, jackOfAllTrades, armor, armorClassFormulas, modifiers, List.of(), 0);
    }

    public int totalLevel() {
        return totalLevel(classLevels);
    }

    private static int totalLevel(List<ClassLevel> classLevels) {
        return classLevels.stream().mapToInt(ClassLevel::level).sum();
    }
}
