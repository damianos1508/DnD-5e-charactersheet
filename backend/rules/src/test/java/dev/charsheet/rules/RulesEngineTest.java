package dev.charsheet.rules;

import static dev.charsheet.rules.Ability.CHARISMA;
import static dev.charsheet.rules.Ability.CONSTITUTION;
import static dev.charsheet.rules.Ability.DEXTERITY;
import static dev.charsheet.rules.Ability.INTELLIGENCE;
import static dev.charsheet.rules.Ability.STRENGTH;
import static dev.charsheet.rules.Ability.WISDOM;
import static dev.charsheet.rules.Operation.ADD;
import static dev.charsheet.rules.Operation.ADVANTAGE;
import static dev.charsheet.rules.Operation.DISADVANTAGE;
import static dev.charsheet.rules.Operation.EXPERTISE;
import static dev.charsheet.rules.Operation.MINIMUM;
import static dev.charsheet.rules.Operation.PROFICIENCY;
import static dev.charsheet.rules.Operation.SET;
import static dev.charsheet.rules.TestClasses.ARTIFICER;
import static dev.charsheet.rules.TestClasses.BARD;
import static dev.charsheet.rules.TestClasses.ELDRITCH_KNIGHT;
import static dev.charsheet.rules.TestClasses.FIGHTER;
import static dev.charsheet.rules.TestClasses.PALADIN;
import static dev.charsheet.rules.TestClasses.WARLOCK;
import static dev.charsheet.rules.TestClasses.WIZARD;
import static org.assertj.core.api.Assertions.assertThat;

import dev.charsheet.rules.DerivedValue.Part;
import dev.charsheet.rules.Target.AbilityScore;
import dev.charsheet.rules.Target.SavingThrow;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private static final Source BARBARIAN = new Source(Source.Type.CLASS, "Barbarian");
    private static final Source MAGE_ARMOR = new Source(Source.Type.SPELL, "Mage Armor");
    private static final Source SHIELD = new Source(Source.Type.ITEM, "Shield");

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
        var build = build(scores(10, 10, 10, 10, 10, 10),
                List.of(new ClassLevel(WARLOCK, 3), new ClassLevel(BARD, 2)));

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
                List.of(new ClassLevel(BARD, 5)), true, Optional.empty(), List.of(), List.of(
                new Modifier(CLASS, Skill.DECEPTION, PROFICIENCY),
                new Modifier(CLASS, Skill.PERSUASION, EXPERTISE))));

        assertThat(engine.derive(Skill.STEALTH).parts())
                .containsExactly(new Part(DEXTERITY, 0), new Part(Rule.JACK_OF_ALL_TRADES, 1));
        assertThat(engine.derive(Skill.DECEPTION).total()).isEqualTo(3);
        assertThat(engine.derive(Skill.PERSUASION).total()).isEqualTo(6);
        assertThat(engine.derive(new SavingThrow(DEXTERITY)).total()).isZero();
        assertThat(engine.derive(Stat.INITIATIVE).parts())
                .containsExactly(new Part(DEXTERITY, 0), new Part(Rule.JACK_OF_ALL_TRADES, 1));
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
                new DerivedValue(List.of(new Part(CHARISMA, 0)), true, false));
        assertThat(engine.derive(Skill.PERSUASION).advantage()).isFalse();
    }

    @Test
    void advantageAndDisadvantageCancelOut() {
        var both = engine(1, 10, new Modifier(ITEM, Skill.DECEPTION, ADVANTAGE),
                new Modifier(OTHER_ITEM, Skill.DECEPTION, DISADVANTAGE)).derive(Skill.DECEPTION);
        var onlyDisadvantage = engine(1, 10, new Modifier(ITEM, Skill.DECEPTION, DISADVANTAGE)).derive(Skill.DECEPTION);

        assertThat(both.advantage()).isFalse();
        assertThat(both.disadvantage()).isFalse();
        assertThat(onlyDisadvantage.disadvantage()).isTrue();
    }

    @Test
    void withoutArmorTheBestFormulaWins() {
        var mageArmor = new ArmorClassFormula(MAGE_ARMOR, 13, List.of(DEXTERITY));
        var unarmoredDefense = new ArmorClassFormula(BARBARIAN, 10, List.of(DEXTERITY, CONSTITUTION));
        var tough = scores(10, 14, 18, 10, 10, 10);
        var frail = scores(10, 14, 8, 10, 10, 10);

        assertThat(armorClass(tough, Optional.empty(), List.of()).parts())
                .containsExactly(new Part(Rule.BASE, 10), new Part(DEXTERITY, 2));
        assertThat(armorClass(tough, Optional.empty(), List.of(mageArmor, unarmoredDefense)).parts())
                .containsExactly(new Part(BARBARIAN, 10), new Part(DEXTERITY, 2), new Part(CONSTITUTION, 4));
        assertThat(armorClass(frail, Optional.empty(), List.of(unarmoredDefense)).parts())
                .containsExactly(new Part(Rule.BASE, 10), new Part(DEXTERITY, 2));
    }

    @ParameterizedTest
    @CsvSource({"LIGHT,11,15", "MEDIUM,13,15", "HEAVY,16,16"})
    void armorCategoryLimitsDexterityAndReplacesUnarmoredFormulas(Armor.Category category, int base, int expected) {
        var armor = new Armor(ITEM, category, base, 0, false);
        var mageArmor = new ArmorClassFormula(MAGE_ARMOR, 13, List.of(DEXTERITY));

        assertThat(armorClass(scores(10, 18, 10, 10, 10, 10), Optional.of(armor), List.of(mageArmor)).total())
                .isEqualTo(expected);
    }

    @Test
    void shieldAddsToArmorClass() {
        var value = engine(1, 10, new Modifier(SHIELD, Stat.ARMOR_CLASS, ADD, 2)).derive(Stat.ARMOR_CLASS);

        assertThat(value.parts())
                .containsExactly(new Part(Rule.BASE, 10), new Part(DEXTERITY, 0), new Part(SHIELD, 2));
    }

    @Test
    void heavyArmorSlowsTooWeakWearersAndCanHamperStealth() {
        var chainMail = new Armor(ITEM, Armor.Category.HEAVY, 16, 13, true);
        var racialSpeed = new Modifier(RACE, Stat.SPEED, ADD, 30);

        var weak = new RulesEngine(new CharacterBuild(scores(12, 10, 10, 10, 10, 10), List.of(warlock(1)), false,
                Optional.of(chainMail), List.of(), List.of(racialSpeed)));
        var strong = new RulesEngine(new CharacterBuild(scores(13, 10, 10, 10, 10, 10), List.of(warlock(1)), false,
                Optional.of(chainMail), List.of(), List.of(racialSpeed)));

        assertThat(weak.derive(Stat.SPEED).parts()).containsExactly(new Part(RACE, 30), new Part(ITEM, -10));
        assertThat(strong.derive(Stat.SPEED).total()).isEqualTo(30);
        assertThat(strong.derive(Skill.STEALTH).disadvantage()).isTrue();
    }

    @Test
    void hitPointsUseTheFullDieOnceThenRollsThenAverages() {
        var engine = new RulesEngine(build(scores(10, 10, 14, 10, 10, 10), List.of(
                new ClassLevel(FIGHTER, 3, List.of(7)), new ClassLevel(WIZARD, 2, List.of(2)))));

        assertThat(engine.derive(Stat.HIT_POINT_MAXIMUM).parts()).containsExactly(
                new Part(new Source(Source.Type.CLASS, "Fighter"), 10 + 7 + 6),
                new Part(new Source(Source.Type.CLASS, "Wizard"), 2 + 4),
                new Part(CONSTITUTION, 2 * 5));
        assertThat(engine.hitDice()).containsExactly(Map.entry(6, 2), Map.entry(10, 3));
    }

    @Test
    void everyLevelGainedAddsAtLeastOneHitPoint() {
        // Constitution 5 is -3: the rolls 1 and 3 count as 1 each, the roll 4 and the average 4 already give 1.
        var engine = new RulesEngine(build(scores(10, 10, 5, 10, 10, 10),
                List.of(new ClassLevel(WIZARD, 5, List.of(1, 3, 4)))));

        assertThat(engine.derive(Stat.HIT_POINT_MAXIMUM).parts()).containsExactly(
                new Part(new Source(Source.Type.CLASS, "Wizard"), 6 + 1 + 3 + 4 + 4),
                new Part(CONSTITUTION, -3 * 5),
                new Part(Rule.MINIMUM_PER_LEVEL, 3 + 1));
        assertThat(engine.derive(Stat.HIT_POINT_MAXIMUM).total()).isEqualTo(3 + 4);
    }

    @Test
    void attackAddsProficiencyOnlyWhenProficientDamageNever() {
        var engine = engine(5, 18);

        assertThat(engine.attackBonus(CHARISMA, true).parts())
                .containsExactly(new Part(CHARISMA, 4), new Part(Rule.PROFICIENCY_BONUS, 3));
        assertThat(engine.attackBonus(CHARISMA, false).total()).isEqualTo(4);
        assertThat(engine.damageBonus(CHARISMA).parts()).containsExactly(new Part(CHARISMA, 4));
    }

    /**
     * Expected values are copied from an existing character sheet: Hexblade 1 / Bard 1.
     */
    @Test
    void matchesRealMulticlassSheet() {
        Stream<Target> proficiencies = Stream.of(
                new SavingThrow(WISDOM), new SavingThrow(CHARISMA), Skill.DECEPTION, Skill.INSIGHT,
                Skill.INTIMIDATION, Skill.INVESTIGATION, Skill.PERCEPTION, Skill.PERSUASION, Skill.SLEIGHT_OF_HAND);
        var chainShirt = new Armor(new Source(Source.Type.ITEM, "Chain shirt"), Armor.Category.MEDIUM, 13, 0, false);
        var modifiers = Stream.concat(
                proficiencies.map(target -> new Modifier(CLASS, target, PROFICIENCY)),
                Stream.of(new Modifier(RACE, Stat.SPEED, ADD, 30))).toList();
        var engine = new RulesEngine(new CharacterBuild(scores(7, 16, 15, 10, 12, 18),
                List.of(new ClassLevel(WARLOCK, 1), new ClassLevel(BARD, 1, List.of(1))), false,
                Optional.of(chainShirt), List.of(), modifiers));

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
        assertThat(engine.derive(Stat.ARMOR_CLASS).total()).isEqualTo(15);
        assertThat(engine.derive(Stat.INITIATIVE).total()).isEqualTo(3);
        assertThat(engine.derive(Stat.SPEED).total()).isEqualTo(30);
        assertThat(engine.derive(Stat.HIT_POINT_MAXIMUM).total()).isEqualTo(13);
        assertThat(engine.hitDice()).containsExactly(Map.entry(8, 2));
        assertThat(engine.attackBonus(CHARISMA, true).total()).as("spear").isEqualTo(6);
        assertThat(engine.damageBonus(CHARISMA).total()).as("spear").isEqualTo(4);
        assertThat(engine.attackBonus(DEXTERITY, true).total()).as("light crossbow").isEqualTo(5);
        assertThat(engine.damageBonus(DEXTERITY).total()).as("light crossbow").isEqualTo(3);
        assertThat(engine.carryingCapacity()).isEqualTo(105);
        assertThat(engine.pushDragLiftLimit()).isEqualTo(210);
        assertThat(engine.spellSaveDc(CHARISMA).total()).isEqualTo(14);
        assertThat(engine.spellAttackBonus(CHARISMA).total()).isEqualTo(6);
        assertThat(engine.pactMagic()).contains(new PactMagic(1, 1));
        assertThat(engine.unmetMulticlassRequirements()).isEmpty();
        assertThat(expected).allSatisfy((target, total) ->
                assertThat(engine.derive(target).total()).as(target.toString()).isEqualTo(total));
        assertThat(engine.spellSlots()).containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void spellSaveDcAndAttackUseTheGivenAbility() {
        var engine = engine(5, 18);

        assertThat(engine.spellSaveDc(CHARISMA).parts()).containsExactly(
                new Part(Rule.BASE, 8), new Part(Rule.PROFICIENCY_BONUS, 3), new Part(CHARISMA, 4));
        assertThat(engine.spellAttackBonus(CHARISMA).parts())
                .containsExactly(new Part(CHARISMA, 4), new Part(Rule.PROFICIENCY_BONUS, 3));
    }

    @ParameterizedTest
    @CsvSource({"1,1,1", "2,2,1", "3,2,2", "9,2,5", "10,2,5", "11,3,5", "16,3,5", "17,4,5", "20,4,5"})
    void pactMagicFollowsWarlockLevelsOnly(int warlockLevel, int slots, int slotLevel) {
        assertThat(engine(warlockLevel, 10).pactMagic()).contains(new PactMagic(slots, slotLevel));
    }

    @Test
    void noPactMagicWithoutWarlockLevels() {
        assertThat(new RulesEngine(build(scores(10, 10, 10, 10, 10, 10), List.of(new ClassLevel(BARD, 3))))
                .pactMagic()).isEmpty();
    }

    @Test
    void reportsClassesWhoseMulticlassRequirementIsNotMet() {
        var noRequirement = new CharacterClass("Homebrew", 8, Optional.empty(), CharacterClass.Progression.NONE,
                List.of());
        var levels = List.of(new ClassLevel(FIGHTER, 1), new ClassLevel(WIZARD, 1), new ClassLevel(PALADIN, 1),
                new ClassLevel(noRequirement, 1));

        // Fighter is met through DEX 13 alone, Paladin needs STR and CHA.
        assertThat(new RulesEngine(build(scores(12, 13, 10, 12, 10, 13), levels)).unmetMulticlassRequirements())
                .containsExactly(WIZARD, PALADIN);
        assertThat(new RulesEngine(build(scores(8, 8, 8, 8, 8, 8), List.of(new ClassLevel(WIZARD, 2))))
                .unmetMulticlassRequirements()).isEmpty();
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

    @Test
    void passivePerceptionLosesFiveFromDisadvantage() {
        var engine = engine(1, 10, new Modifier(ITEM, Skill.PERCEPTION, DISADVANTAGE));

        assertThat(engine.passivePerception().parts())
                .containsExactly(new Part(Rule.BASE, 10), new Part(WISDOM, 0), new Part(Rule.DISADVANTAGE, -5));
    }

    @Test
    void spellSlotsAddUpCasterLevels() {
        assertThat(slotsFor(new ClassLevel(WIZARD, 3), new ClassLevel(PALADIN, 4)))
                .containsExactly(4, 3, 2, 0, 0, 0, 0, 0, 0);
        assertThat(slotsFor(new ClassLevel(PALADIN, 5), new ClassLevel(ELDRITCH_KNIGHT, 3)))
                .containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slotsFor(new ClassLevel(PALADIN, 5), new ClassLevel(FIGHTER, 3)))
                .containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slotsFor(new ClassLevel(PALADIN, 1)))
                .containsExactly(0, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slotsFor(new ClassLevel(ELDRITCH_KNIGHT, 3)))
                .containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slotsFor(new ClassLevel(ELDRITCH_KNIGHT, 2)))
                .containsExactly(0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void artificersCastFromLevelOneAndRoundUpAlsoWhenMulticlassing() {
        assertThat(slotsFor(new ClassLevel(ARTIFICER, 1))).containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slotsFor(new ClassLevel(ARTIFICER, 5))).containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slotsFor(new ClassLevel(ARTIFICER, 20))).containsExactly(4, 3, 3, 3, 2, 0, 0, 0, 0);
        // Artificer 3 counts as 2, the paladin as 1, the wizard as 1: caster level 4.
        assertThat(slotsFor(new ClassLevel(ARTIFICER, 3), new ClassLevel(PALADIN, 2), new ClassLevel(WIZARD, 1)))
                .containsExactly(4, 3, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void classesWithoutSpellcastingYetDoNotMakeAMulticlassCaster() {
        // Paladins cast from level 2, Eldritch Knights from level 3. Below that the other class uses its own table.
        assertThat(slotsFor(new ClassLevel(PALADIN, 1), new ClassLevel(ELDRITCH_KNIGHT, 7)))
                .containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
        assertThat(slotsFor(new ClassLevel(PALADIN, 3), new ClassLevel(ELDRITCH_KNIGHT, 2)))
                .containsExactly(3, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void inventoryWeightIsCorrect() {
        assertThat(loadOf(0, new InventoryItem("Arrow", new BigDecimal("0.05"), 20))).isEqualByComparingTo("1");
        assertThat(loadOf(0, new InventoryItem("Arrow", new BigDecimal("0.05"), 10))).isEqualByComparingTo("0.5");
        assertThat(loadOf(75, new InventoryItem("Arrow", new BigDecimal("0.05"), 20),
                new InventoryItem("Chain shirt", new BigDecimal("20"), 1)))
                .isEqualByComparingTo("22.5");
        assertThat(loadOf(0)).isEqualByComparingTo("0");
        assertThat(loadOf(75)).isEqualByComparingTo("1.5");
    }

    static Map<Ability, Integer> scores(int str, int dex, int con, int intelligence, int wis, int cha) {
        return Map.of(STRENGTH, str, DEXTERITY, dex, CONSTITUTION, con,
                INTELLIGENCE, intelligence, WISDOM, wis, CHARISMA, cha);
    }

    static CharacterBuild build(Map<Ability, Integer> scores, List<ClassLevel> classLevels, Modifier... modifiers) {
        return new CharacterBuild(scores, classLevels, false, Optional.empty(), List.of(), List.of(modifiers));
    }

    private static ClassLevel warlock(int level) {
        return new ClassLevel(WARLOCK, level);
    }

    private static RulesEngine engine(int level, int charisma, Modifier... modifiers) {
        return new RulesEngine(build(scores(10, 10, 10, 10, 10, charisma), List.of(warlock(level)), modifiers));
    }

    private static List<Integer> slotsFor(ClassLevel... levels) {
        return new RulesEngine(build(scores(10, 10, 10, 10, 10, 10), List.of(levels))).spellSlots();
    }

    private static BigDecimal loadOf(int coins, InventoryItem... items) {
        return new RulesEngine(new CharacterBuild(scores(10, 10, 10, 10, 10, 10), List.of(warlock(1)), false,
                Optional.empty(), List.of(), List.of(), List.of(items), coins)).totalLoad();
    }

    private static DerivedValue armorClass(
            Map<Ability, Integer> scores, Optional<Armor> armor, List<ArmorClassFormula> formulas) {
        return new RulesEngine(new CharacterBuild(scores, List.of(warlock(1)), false, armor, formulas, List.of()))
                .derive(Stat.ARMOR_CLASS);
    }
}
