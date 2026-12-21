package dev.charsheet.character;

import dev.charsheet.rules.Ability;
import dev.charsheet.rules.Skill;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything the player entered, and nothing derived. Drafts are allowed: missing texts become empty, missing lists
 * and maps become empty, and references stay empty until chosen.
 *
 * @param abilityScoreIncreases increases the player chose, such as the half-elf's or those at level 4, on top of the
 *     fixed increases of the race
 * @param classes the starting class first
 */
public record CharacterDocument(
        String name,
        String player,
        String alignment,
        int experiencePoints,
        ContentRef race,
        ContentRef background,
        List<ClassChoice> classes,
        Map<Ability, Integer> abilityScores,
        Map<Ability, Integer> abilityScoreIncreases,
        Set<Ability> savingThrowProficiencies,
        Set<Skill> skillProficiencies,
        Set<Skill> skillExpertise,
        boolean jackOfAllTrades,
        ContentRef armor,
        boolean shield,
        List<InventoryLine> inventory,
        Coins coins,
        List<Attack> attacks,
        List<ContentRef> spells,
        List<String> feats,
        List<ManualModifier> modifiers,
        int currentHitPoints,
        int temporaryHitPoints,
        int deathSaveSuccesses,
        int deathSaveFailures,
        boolean inspiration,
        String personalityTraits,
        String ideals,
        String bonds,
        String flaws,
        String appearance,
        String backstory,
        String notes) {

    public CharacterDocument {
        name = text(name);
        player = text(player);
        alignment = text(alignment);
        classes = list(classes);
        abilityScores = abilityScores == null ? Map.of() : Map.copyOf(abilityScores);
        abilityScoreIncreases = abilityScoreIncreases == null ? Map.of() : Map.copyOf(abilityScoreIncreases);
        savingThrowProficiencies = set(savingThrowProficiencies);
        skillProficiencies = set(skillProficiencies);
        skillExpertise = set(skillExpertise);
        inventory = list(inventory);
        coins = coins == null ? Coins.NONE : coins;
        attacks = list(attacks);
        spells = list(spells);
        feats = list(feats);
        modifiers = list(modifiers);
        personalityTraits = text(personalityTraits);
        ideals = text(ideals);
        bonds = text(bonds);
        flaws = text(flaws);
        appearance = text(appearance);
        backstory = text(backstory);
        notes = text(notes);
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static <T> List<T> list(List<T> values) {
        return values == null ? List.of() : List.copyOf(values);
    }

    private static <T> Set<T> set(Set<T> values) {
        return values == null ? Set.of() : Set.copyOf(values);
    }
}
