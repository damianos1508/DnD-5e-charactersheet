package dev.charsheet.rules;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What a class is, as the content provider describes it. A subclass that grants spellcasting, such as the Eldritch
 * Knight, is described as its class with that progression.
 *
 * @param multiclassRequirement alternatives, each a set of abilities that all need a score of 13, for example
 *     {@code [[STRENGTH], [DEXTERITY]]} for the fighter. Empty if the class has none.
 */
public record CharacterClass(
        String name,
        int hitDie,
        Optional<Ability> spellcastingAbility,
        Progression progression,
        List<Set<Ability>> multiclassRequirement) {

    /** How the class's levels count towards spell slots. The artificer casts from level 1 and rounds its half up. */
    public enum Progression {
        NONE, FULL, HALF, HALF_ROUNDED_UP, THIRD, PACT
    }

    private static final Set<Integer> HIT_DICE = Set.of(6, 8, 10, 12);

    public CharacterClass {
        multiclassRequirement = multiclassRequirement.stream().map(Set::copyOf).toList();
        if (!HIT_DICE.contains(hitDie)) {
            throw new IllegalArgumentException(name + " has no valid hit die: d" + hitDie);
        }
        if (spellcastingAbility.isPresent() != (progression != Progression.NONE)) {
            throw new IllegalArgumentException(name + " needs a spellcasting ability exactly when it casts spells");
        }
    }
}
