package dev.charsheet.rules;

import static dev.charsheet.rules.Ability.CHARISMA;
import static dev.charsheet.rules.Ability.CONSTITUTION;
import static dev.charsheet.rules.Ability.DEXTERITY;
import static dev.charsheet.rules.Ability.INTELLIGENCE;
import static dev.charsheet.rules.Ability.STRENGTH;
import static dev.charsheet.rules.Ability.WISDOM;
import static dev.charsheet.rules.Operation.ADD;
import static dev.charsheet.rules.Operation.ADVANTAGE;
import static dev.charsheet.rules.Operation.EXPERTISE;
import static dev.charsheet.rules.Operation.MINIMUM;
import static dev.charsheet.rules.Operation.PROFICIENCY;
import static dev.charsheet.rules.Operation.SET;
import static org.assertj.core.api.Assertions.assertThat;

import dev.charsheet.rules.DerivedValue.Part;
import dev.charsheet.rules.Target.AbilityScore;
import dev.charsheet.rules.Target.SavingThrow;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RulesEngineTest {

    private static final Source RACE = new Source(Source.Type.RACE, "Changeling");
    private static final Source CLASS = new Source(Source.Type.CLASS, "Warlock");
    private static final Source ITEM = new Source(Source.Type.ITEM, "Magic item");
    private static final Source OTHER_ITEM = new Source(Source.Type.ITEM, "Other magic item");
    private static final Source MANUAL = new Source(Source.Type.MANUAL, "House rule");

    @ParameterizedTest
    @CsvSource({"1,-5", "7,-2", "8,-1", "9,-1", "10,0", "11,0", "12,1", "18,4", "30,10"})
    void abilityModifierRoundsDown(int score, int expected) {
        assertThat(engine(1, score).abilityModifier(CHARISMA)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"1,2", "4,2", "5,3", "8,3", "9,4", "12,4", "13,5", "16,5", "17,6", "20,6"})
    void proficiencyBonusGrowsWithLevel(int level, int expected) {
        assertThat(engine(level, 10).proficiencyBonus()).isEqualTo(expected);
    }

    @Test
    void proficiencyBonusUsesTotalLevelOfAllClasses() {
        var build = new CharacterBuild(scores(10, 10, 10, 10, 10, 10),
                List.of(new ClassLevel("Warlock", 3), new ClassLevel("Bard", 2)), false, List.of());

        assertThat(new RulesEngine(build).proficiencyBonus()).isEqualTo(3);
    }

    @Test
    void abilityScoreModifiersReachEverythingDerivedFromThem() {
        var engine = engine(1, 16, new Modifier(RACE, new AbilityScore(CHARISMA), ADD, 2));

        assertThat(engine.derive(new AbilityScore(CHARISMA)).parts())
                .containsExactly(new Part(Rule.BASE, 16), new Part(RACE, 2));
        assertThat(engine.derive(new SavingThrow(CHARISMA)).total()).isEqualTo(4);
        assertThat(engine.derive(Skill.DECEPTION).total()).isEqualTo(4);
    }

    @Test
    void explainsEveryPartInReadingOrder() {
        var value = engine(5, 18,
                new Modifier(ITEM, Skill.DECEPTION, ADD, 1),
                new Modifier(CLASS, Skill.DECEPTION, PROFICIENCY)).derive(Skill.DECEPTION);

        assertThat(value.total()).isEqualTo(8);
        assertThat(value.parts()).containsExactly(
                new Part(CHARISMA, 4), new Part(Rule.PROFICIENCY_BONUS, 3), new Part(ITEM, 1));
    }

    @Test
    void proficiencyFromTwoSourcesCountsOnce() {
        var engine = engine(1, 10,
                new Modifier(CLASS, Skill.DECEPTION, PROFICIENCY), new Modifier(RACE, Skill.DECEPTION, PROFICIENCY));

        assertThat(engine.derive(Skill.DECEPTION).total()).isEqualTo(2);
    }

    @Test
    void expertiseDoublesTheProficiencyBonus() {
        var value = engine(5, 10,
                new Modifier(CLASS, Skill.DECEPTION, PROFICIENCY),
                new Modifier(CLASS, Skill.DECEPTION, EXPERTISE)).derive(Skill.DECEPTION);

        assertThat(value.parts()).containsExactly(
                new Part(CHARISMA, 0), new Part(Rule.PROFICIENCY_BONUS, 3), new Part(Rule.EXPERTISE, 3));
    }

    @Test
    void jackOfAllTradesAddsHalfProficiencyRoundedDownToUntrainedSkillsOnly() {
        var engine = new RulesEngine(new CharacterBuild(scores(10, 10, 10, 10, 10, 10),
                List.of(new ClassLevel("Bard", 5)), true, List.of(
                new Modifier(CLASS, Skill.DECEPTION, PROFICIENCY),
                new Modifier(CLASS, Skill.PERSUASION, EXPERTISE))));

        assertThat(engine.derive(Skill.STEALTH).parts())
                .containsExactly(new Part(DEXTERITY, 0), new Part(Rule.JACK_OF_ALL_TRADES, 1));
        assertThat(engine.derive(Skill.DECEPTION).total()).isEqualTo(3);
        assertThat(engine.derive(Skill.PERSUASION).total()).isEqualTo(6);
        assertThat(engine.derive(new SavingThrow(DEXTERITY)).total()).isZero();
    }

    @Test
    void minimumOnlyRaisesLowerValues() {
        var strongItem = new Modifier(ITEM, new AbilityScore(CHARISMA), MINIMUM, 19);
        var weakItem = new Modifier(OTHER_ITEM, new AbilityScore(CHARISMA), MINIMUM, 17);

        assertThat(engine(1, 8, weakItem, strongItem).derive(new AbilityScore(CHARISMA)).parts())
                .containsExactly(new Part(ITEM, 19));
        assertThat(engine(1, 20, strongItem).derive(new AbilityScore(CHARISMA)).parts())
                .containsExactly(new Part(Rule.BASE, 20));
    }

    @Test
    void setReplacesEverythingAndTheLastOneWins() {
        var value = engine(1, 20,
                new Modifier(ITEM, new AbilityScore(CHARISMA), MINIMUM, 25),
                new Modifier(ITEM, new AbilityScore(CHARISMA), SET, 15),
                new Modifier(MANUAL, new AbilityScore(CHARISMA), SET, 12),
                new Modifier(RACE, new AbilityScore(CHARISMA), ADD, 2)).derive(new AbilityScore(CHARISMA));

        assertThat(value.parts()).containsExactly(new Part(MANUAL, 12));
    }

    @Test
    void advantageIsMarkedButDoesNotChangeTheTotal() {
        var engine = engine(1, 10, new Modifier(ITEM, Skill.DECEPTION, ADVANTAGE));

        assertThat(engine.derive(Skill.DECEPTION)).isEqualTo(
                new DerivedValue(List.of(new Part(CHARISMA, 0)), true));
        assertThat(engine.derive(Skill.PERSUASION).advantage()).isFalse();
    }

    /**
     * Expected values are copied from an existing character sheet: Hexblade 1 / Bard 1.
     */
    @Test
    void matchesRealMulticlassSheet() {
        Stream<Target> proficiencies = Stream.of(
                new SavingThrow(WISDOM), new SavingThrow(CHARISMA), Skill.DECEPTION, Skill.INSIGHT,
                Skill.INTIMIDATION, Skill.INVESTIGATION, Skill.PERCEPTION, Skill.PERSUASION, Skill.SLEIGHT_OF_HAND);
        var engine = new RulesEngine(new CharacterBuild(scores(7, 16, 15, 10, 12, 18),
                List.of(new ClassLevel("Warlock", 1), new ClassLevel("Bard", 1)), false,
                proficiencies.map(target -> new Modifier(CLASS, target, PROFICIENCY)).toList()));

        Map<Target, Integer> expected = Map.ofEntries(
                Map.entry(new SavingThrow(STRENGTH), -2), Map.entry(new SavingThrow(DEXTERITY), 3),
                Map.entry(new SavingThrow(CONSTITUTION), 2), Map.entry(new SavingThrow(INTELLIGENCE), 0),
                Map.entry(new SavingThrow(WISDOM), 3), Map.entry(new SavingThrow(CHARISMA), 6),
                Map.entry(Skill.ACROBATICS, 3), Map.entry(Skill.ANIMAL_HANDLING, 1), Map.entry(Skill.ARCANA, 0),
                Map.entry(Skill.ATHLETICS, -2), Map.entry(Skill.DECEPTION, 6), Map.entry(Skill.HISTORY, 0),
                Map.entry(Skill.INSIGHT, 3), Map.entry(Skill.INTIMIDATION, 6), Map.entry(Skill.INVESTIGATION, 2),
                Map.entry(Skill.MEDICINE, 1), Map.entry(Skill.NATURE, 0), Map.entry(Skill.PERCEPTION, 3),
                Map.entry(Skill.PERFORMANCE, 4), Map.entry(Skill.PERSUASION, 6), Map.entry(Skill.RELIGION, 0),
                Map.entry(Skill.SLEIGHT_OF_HAND, 5), Map.entry(Skill.STEALTH, 3), Map.entry(Skill.SURVIVAL, 1));

        assertThat(engine.proficiencyBonus()).isEqualTo(2);
        assertThat(engine.passivePerception().total()).isEqualTo(13);
        assertThat(expected).allSatisfy((target, total) ->
                assertThat(engine.derive(target).total()).as(target.toString()).isEqualTo(total));
    }

    @Test
    void passivePerceptionGainsFiveFromAdvantage() {
        var engine = engine(1, 10, new Modifier(ITEM, Skill.PERCEPTION, ADVANTAGE));

        assertThat(engine.passivePerception().parts())
                .containsExactly(
                        new Part(Rule.BASE, 10),
                        new Part(WISDOM, 0),
                        new Part(Rule.ADVANTAGE, 5));
    }

    static Map<Ability, Integer> scores(int str, int dex, int con, int intelligence, int wis, int cha) {
        return Map.of(STRENGTH, str, DEXTERITY, dex, CONSTITUTION, con,
                INTELLIGENCE, intelligence, WISDOM, wis, CHARISMA, cha);
    }

    private static RulesEngine engine(int level, int charisma, Modifier... modifiers) {
        return new RulesEngine(new CharacterBuild(scores(10, 10, 10, 10, 10, charisma),
                List.of(new ClassLevel("Warlock", level)), false, List.of(modifiers)));
    }
}
