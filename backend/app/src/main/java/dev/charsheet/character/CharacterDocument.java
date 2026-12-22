package dev.charsheet.character;

import dev.charsheet.rules.Ability;
import dev.charsheet.rules.Skill;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Everything the player entered, and nothing derived. Drafts are allowed: missing texts become empty, missing lists
 * and maps become empty, and references stay empty until chosen.
 *
 * @param abilityScoreIncreases increases the player chose, such as the half-elf's or those at level 4, on top of the
 *     fixed increases of the race
 * @param usedSpellSlots how many slots of each spell level are used up since the last long rest
 * @param classes the starting class first
 * @param otherWeapons weapons outside the simple and martial groups, such as a bard's rapiers
 * @param tools tools and other proficiencies, one per entry like the lines of the sheet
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
        Set<EquipmentProficiency> equipmentProficiencies,
        String otherWeapons,
        List<String> languages,
        List<String> tools,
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
        Map<Integer, Integer> usedSpellSlots,
        int usedPactSlots,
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
        abilityScores = map(abilityScores);
        abilityScoreIncreases = map(abilityScoreIncreases);
        savingThrowProficiencies = set(savingThrowProficiencies);
        skillProficiencies = set(skillProficiencies);
        skillExpertise = set(skillExpertise);
        equipmentProficiencies = set(equipmentProficiencies);
        otherWeapons = text(otherWeapons);
        languages = list(languages);
        tools = list(tools);
        inventory = list(inventory);
        coins = coins == null ? Coins.NONE : coins;
        attacks = list(attacks);
        spells = list(spells);
        feats = list(feats);
        modifiers = list(modifiers);
        usedSpellSlots = map(usedSpellSlots);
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

    // Gaps such as [null] or {"STRENGTH": null} are dropped: they mean nothing and the copies below refuse them.

    private static <T> List<T> list(List<T> values) {
        return values == null ? List.of() : values.stream().filter(Objects::nonNull).toList();
    }

    private static <T> Set<T> set(Set<T> values) {
        return values == null ? Set.of()
                : values.stream().filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());
    }

    private static <K, V> Map<K, V> map(Map<K, V> values) {
        return values == null ? Map.of() : values.entrySet().stream()
                .filter(entry -> entry.getKey() != null && entry.getValue() != null)
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
