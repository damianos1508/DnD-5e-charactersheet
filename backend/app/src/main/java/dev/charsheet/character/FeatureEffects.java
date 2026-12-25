package dev.charsheet.character;

import static dev.charsheet.rules.Ability.CONSTITUTION;
import static dev.charsheet.rules.Ability.DEXTERITY;
import static dev.charsheet.rules.Ability.WISDOM;

import dev.charsheet.rules.Armor;
import dev.charsheet.rules.ArmorClassFormula;
import dev.charsheet.rules.Modifier;
import dev.charsheet.rules.Operation;
import dev.charsheet.rules.Source;
import dev.charsheet.rules.Stat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * SRD features that change numbers on the sheet. Open5e describes them only in text, so this hand table says what
 * they do, as the class supplement of the Open5e adapter does for spellcasting (ADR 13). Features that need a choice,
 * such as a Fighting Style, stay manual modifiers, and proficiencies stay ticks.
 */
final class FeatureEffects {

    private static final Set<String> DWARVES = Set.of("dwarf", "hill dwarf");
    private static final String DRACONIC_BLOODLINE = "Draconic Bloodline";

    private FeatureEffects() {
    }

    /**
     * Speed and hit point bonuses.
     *
     * @param classes the level in each class, by class name
     * @param subclasses the names of the chosen subclasses that exist
     */
    static List<Modifier> modifiers(String race, Map<String, Integer> classes, Set<String> subclasses,
            Optional<Armor> armor, boolean shield) {
        List<Modifier> modifiers = new ArrayList<>();
        if (race.equalsIgnoreCase("Hill Dwarf")) {
            int totalLevel = classes.values().stream().mapToInt(Integer::intValue).sum();
            modifiers.add(new Modifier(new Source(Source.Type.RACE, "Dwarven Toughness"), Stat.HIT_POINT_MAXIMUM,
                    Operation.ADD, totalLevel));
        }
        int monk = classes.getOrDefault("Monk", 0);
        if (monk >= 2 && armor.isEmpty() && !shield) {
            // +10 ft at level 2, 5 ft more at levels 6, 10, 14 and 18.
            modifiers.add(speed("Unarmored Movement", 10 + 5 * ((monk - 2) / 4)));
        }
        boolean heavyArmor = armor.filter(worn -> worn.category() == Armor.Category.HEAVY).isPresent();
        if (classes.getOrDefault("Barbarian", 0) >= 5 && !heavyArmor) {
            modifiers.add(speed("Fast Movement", 10));
        }
        int sorcerer = classes.getOrDefault("Sorcerer", 0);
        if (sorcerer > 0 && subclasses.contains(DRACONIC_BLOODLINE)) {
            modifiers.add(new Modifier(new Source(Source.Type.SUBCLASS, "Draconic Resilience"),
                    Stat.HIT_POINT_MAXIMUM, Operation.ADD, sorcerer));
        }
        return modifiers;
    }

    /**
     * Ways to calculate AC without armor; the rules engine uses the best one while no armor is worn.
     *
     * @param classes in the order the character took them
     */
    static List<ArmorClassFormula> armorClassFormulas(Map<String, Integer> classes, Set<String> subclasses,
            boolean shield) {
        List<ArmorClassFormula> formulas = new ArrayList<>();
        // Whoever has Unarmored Defense cannot gain it again from another class.
        String unarmoredDefense = classes.keySet().stream()
                .filter(name -> name.equals("Barbarian") || name.equals("Monk")).findFirst().orElse("");
        if (unarmoredDefense.equals("Barbarian")) {
            formulas.add(new ArmorClassFormula(new Source(Source.Type.CLASS, "Unarmored Defense"), 10,
                    List.of(DEXTERITY, CONSTITUTION)));
        }
        if (unarmoredDefense.equals("Monk") && !shield) {
            formulas.add(new ArmorClassFormula(new Source(Source.Type.CLASS, "Unarmored Defense"), 10,
                    List.of(DEXTERITY, WISDOM)));
        }
        if (classes.containsKey("Sorcerer") && subclasses.contains(DRACONIC_BLOODLINE)) {
            formulas.add(new ArmorClassFormula(new Source(Source.Type.SUBCLASS, "Draconic Resilience"), 13,
                    List.of(DEXTERITY)));
        }
        return formulas;
    }

    /** Dwarves are not slowed by heavy armor, so for them the rules engine sees no Strength requirement. */
    static Optional<Armor> armorFor(String race, Optional<Armor> armor) {
        if (!DWARVES.contains(race.toLowerCase(Locale.ROOT))) {
            return armor;
        }
        return armor.map(worn -> new Armor(worn.source(), worn.category(), worn.baseArmorClass(), 0,
                worn.stealthDisadvantage()));
    }

    private static Modifier speed(String feature, int feet) {
        return new Modifier(new Source(Source.Type.CLASS, feature), Stat.SPEED, Operation.ADD, feet);
    }
}
