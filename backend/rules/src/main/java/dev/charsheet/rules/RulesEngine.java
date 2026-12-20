package dev.charsheet.rules;

import dev.charsheet.rules.DerivedValue.Part;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Derives every value from a {@link CharacterBuild}. Nothing is cached or stored.
 */
public final class RulesEngine {

    private final CharacterBuild build;

    public RulesEngine(CharacterBuild build) {
        this.build = build;
    }

    public int proficiencyBonus() {
        return 2 + (build.totalLevel() - 1) / 4;
    }

    public int abilityModifier(Ability ability) {
        // The rules round down: a score of 7 gives -2, plain integer division would give -1.
        return Math.floorDiv(derive(new Target.AbilityScore(ability)).total() - 10, 2);
    }

    public DerivedValue derive(Target target) {
        return switch (target) {
            case Target.AbilityScore(Ability ability) ->
                    applyModifiers(target, new Part(Rule.BASE, build.baseScores().get(ability)));
            case Target.SavingThrow(Ability ability) -> applyModifiers(target, modifierPart(ability));
            case Skill skill -> applyModifiers(target, modifierPart(skill.ability()));
        };
    }

    private Part modifierPart(Ability ability) {
        return new Part(ability, abilityModifier(ability));
    }

    private DerivedValue applyModifiers(Target target, Part base) {
        List<Modifier> modifiers = build.modifiers().stream().filter(m -> m.target().equals(target)).toList();

        List<Part> parts = new ArrayList<>();
        parts.add(base);
        if (has(modifiers, Operation.EXPERTISE)) {
            parts.add(new Part(Rule.PROFICIENCY_BONUS, proficiencyBonus()));
            parts.add(new Part(Rule.EXPERTISE, proficiencyBonus()));
        } else if (has(modifiers, Operation.PROFICIENCY)) {
            parts.add(new Part(Rule.PROFICIENCY_BONUS, proficiencyBonus()));
        } else if (build.jackOfAllTrades() && target instanceof Skill) {
            parts.add(new Part(Rule.JACK_OF_ALL_TRADES, proficiencyBonus() / 2));
        }
        partsOf(modifiers, Operation.ADD).forEach(parts::add);

        int sum = parts.stream().mapToInt(Part::value).sum();
        List<Part> result = partsOf(modifiers, Operation.SET).reduce((earlier, later) -> later)
                .or(() -> partsOf(modifiers, Operation.MINIMUM)
                        .filter(minimum -> minimum.value() > sum)
                        .max(Comparator.comparingInt(Part::value)))
                .map(List::of)
                .orElse(parts);
        return new DerivedValue(result, has(modifiers, Operation.ADVANTAGE));
    }

    public DerivedValue passivePerception() {
        var perception = derive(Skill.PERCEPTION);
        List<Part> parts = new ArrayList<>();
        parts.add(new Part(Rule.BASE, 10));
        parts.addAll(perception.parts());
        if (perception.advantage()) {
            parts.add(new Part(Rule.ADVANTAGE, 5));
        }
        return new DerivedValue(parts, false);
    }

    private static boolean has(List<Modifier> modifiers, Operation operation) {
        return modifiers.stream().anyMatch(m -> m.operation() == operation);
    }

    private static Stream<Part> partsOf(List<Modifier> modifiers, Operation operation) {
        return modifiers.stream()
                .filter(m -> m.operation() == operation)
                .map(m -> new Part(m.source(), m.value()));
    }
}
