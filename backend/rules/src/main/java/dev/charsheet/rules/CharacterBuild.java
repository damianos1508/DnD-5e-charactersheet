package dev.charsheet.rules;

import java.util.List;
import java.util.Map;

/** Everything the player chose: the only input of the rules engine. */
public record CharacterBuild(
        Map<Ability, Integer> baseScores,
        List<ClassLevel> classLevels,
        boolean jackOfAllTrades,
        List<Modifier> modifiers) {

    private static final int MAX_LEVEL = 20;

    public CharacterBuild {
        baseScores = Map.copyOf(baseScores);
        classLevels = List.copyOf(classLevels);
        modifiers = List.copyOf(modifiers);
        if (baseScores.size() != Ability.values().length) {
            throw new IllegalArgumentException("All six ability scores are required, got " + baseScores.keySet());
        }
        int totalLevel = totalLevel(classLevels);
        if (classLevels.stream().anyMatch(c -> c.level() < 1) || totalLevel < 1 || totalLevel > MAX_LEVEL) {
            throw new IllegalArgumentException("Class levels must be positive and add up to 1-20, got " + classLevels);
        }
    }

    public int totalLevel() {
        return totalLevel(classLevels);
    }

    private static int totalLevel(List<ClassLevel> classLevels) {
        return classLevels.stream().mapToInt(ClassLevel::level).sum();
    }
}
