package dev.charsheet.rules;

import static dev.charsheet.rules.Ability.CHARISMA;
import static dev.charsheet.rules.Ability.DEXTERITY;
import static dev.charsheet.rules.Ability.INTELLIGENCE;
import static dev.charsheet.rules.Ability.STRENGTH;
import static dev.charsheet.rules.CharacterClass.Progression.FULL;
import static dev.charsheet.rules.CharacterClass.Progression.HALF;
import static dev.charsheet.rules.CharacterClass.Progression.HALF_ROUNDED_UP;
import static dev.charsheet.rules.CharacterClass.Progression.NONE;
import static dev.charsheet.rules.CharacterClass.Progression.PACT;
import static dev.charsheet.rules.CharacterClass.Progression.THIRD;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Hand-written class data for tests, following the Player's Handbook (2014). */
final class TestClasses {

    static final CharacterClass BARD =
            new CharacterClass("Bard", 8, Optional.of(CHARISMA), FULL, List.of(Set.of(CHARISMA)));
    static final CharacterClass WARLOCK =
            new CharacterClass("Warlock", 8, Optional.of(CHARISMA), PACT, List.of(Set.of(CHARISMA)));
    static final CharacterClass WIZARD =
            new CharacterClass("Wizard", 6, Optional.of(INTELLIGENCE), FULL, List.of(Set.of(INTELLIGENCE)));
    static final CharacterClass PALADIN =
            new CharacterClass("Paladin", 10, Optional.of(CHARISMA), HALF, List.of(Set.of(STRENGTH, CHARISMA)));
    /** From Tasha's Cauldron of Everything. */
    static final CharacterClass ARTIFICER = new CharacterClass("Artificer", 8, Optional.of(INTELLIGENCE),
            HALF_ROUNDED_UP, List.of(Set.of(INTELLIGENCE)));
    static final CharacterClass FIGHTER =
            new CharacterClass("Fighter", 10, Optional.empty(), NONE, List.of(Set.of(STRENGTH), Set.of(DEXTERITY)));
    static final CharacterClass ELDRITCH_KNIGHT = new CharacterClass("Fighter (Eldritch Knight)", 10,
            Optional.of(INTELLIGENCE), THIRD, List.of(Set.of(STRENGTH), Set.of(DEXTERITY)));

    private TestClasses() {
    }
}
