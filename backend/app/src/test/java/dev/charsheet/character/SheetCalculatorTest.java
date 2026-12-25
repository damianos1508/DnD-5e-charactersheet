package dev.charsheet.character;

import static dev.charsheet.rules.Ability.CHARISMA;
import static dev.charsheet.rules.Ability.CONSTITUTION;
import static dev.charsheet.rules.Ability.DEXTERITY;
import static dev.charsheet.rules.Ability.INTELLIGENCE;
import static dev.charsheet.rules.Ability.STRENGTH;
import static dev.charsheet.rules.Ability.WISDOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.charsheet.content.Attribution;
import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.Item;
import dev.charsheet.content.Race;
import dev.charsheet.content.Subclass;
import dev.charsheet.content.Trait;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.Armor;
import dev.charsheet.rules.CharacterClass;
import dev.charsheet.rules.CharacterClass.Progression;
import dev.charsheet.rules.Operation;
import dev.charsheet.rules.PactMagic;
import dev.charsheet.rules.Skill;
import dev.charsheet.rules.Source;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SheetCalculatorTest {

    private static final Attribution SRD = new Attribution("open5e", "SRD 5.1", Instant.EPOCH);
    private static final Map<Ability, Integer> SHEET_SCORES =
            Map.of(STRENGTH, 7, DEXTERITY, 16, CONSTITUTION, 15, INTELLIGENCE, 10, WISDOM, 12, CHARISMA, 18);

    private final ContentProvider content = mock(ContentProvider.class);
    private final SheetCalculator calculator = new SheetCalculator(content);

    @BeforeEach
    void content() {
        when(content.findRace(anyString())).thenReturn(Optional.empty());
        when(content.findClass(anyString())).thenReturn(Optional.empty());
        when(content.findItem(anyString())).thenReturn(Optional.empty());
        when(content.findRace("Testling"))
                .thenReturn(Optional.of(new Race("Testling", 30, Map.of(), List.of(), List.of(), SRD)));
        when(content.findRace("Strongling"))
                .thenReturn(Optional.of(new Race("Strongling", 25, Map.of(STRENGTH, 2), List.of(), List.of(), SRD)));
        caster("Warlock", Progression.PACT);
        caster("Bard", Progression.FULL);
        when(content.findClass("Paladin")).thenReturn(Optional.of(new ClassDetails(new CharacterClass("Paladin", 10,
                Optional.of(CHARISMA), Progression.HALF, List.of(Set.of(STRENGTH, CHARISMA))), List.of(), "", "",
                List.of(), SRD)));
        when(content.findItem("Chain Shirt")).thenReturn(Optional.of(item("Chain Shirt", "20", Optional.of(
                new Armor(new Source(Source.Type.ITEM, "Chain Shirt"), Armor.Category.MEDIUM, 13, 0, false)))));
        when(content.findItem("Spear")).thenReturn(Optional.of(item("Spear", "3", Optional.empty())));
        when(content.findItem("Rope")).thenReturn(Optional.of(item("Rope", "10", Optional.empty())));
        when(content.findItem("Shield")).thenReturn(Optional.of(item("Shield", "6", Optional.empty())));
    }

    @Test
    void calculatesTheExistingMulticlassSheet() {
        var document = document(SHEET_SCORES, ref("Testling"), List.of(
                new ClassChoice(ref("Warlock"), null, 1, List.of()),
                new ClassChoice(ref("Bard"), null, 1, List.of(1))))
                .withProficiencies(Set.of(WISDOM, CHARISMA), Set.of(Skill.DECEPTION, Skill.INSIGHT,
                        Skill.INTIMIDATION, Skill.INVESTIGATION, Skill.PERCEPTION, Skill.PERSUASION,
                        Skill.SLEIGHT_OF_HAND))
                .withArmor(ref("Chain Shirt"))
                .withEquipment(EquipmentProficiency.LIGHT_ARMOR, EquipmentProficiency.MEDIUM_ARMOR)
                .withInventory(new InventoryLine(ref("Chain Shirt"), null, 1, false))
                .withAttacks(new Attack("Spear", CHARISMA, true, "1d6 piercing", null),
                        new Attack("Light crossbow", DEXTERITY, true, "1d8 piercing", true),
                        new Attack("Eldritch Blast", CHARISMA, true, "1d10 force", false))
                .build();

        Sheet sheet = calculator.calculate(document);

        assertThat(sheet.armorClass().parts())
                .containsExactly(new Value.Part("Chain Shirt", 13), new Value.Part("Dexterity", 2));
        assertThat(sheet.armorClass().total()).isEqualTo(15);
        assertThat(sheet.speed().parts()).containsExactly(new Value.Part("Testling", 30));
        assertThat(sheet.hitPointMaximum().total()).isEqualTo(13);
        assertThat(sheet.totalLoad()).as("worn and listed counts once").isEqualByComparingTo("20");
        assertThat(sheet.passivePerception().total()).isEqualTo(13);
        assertThat(sheet.abilities().get(CHARISMA).savingThrow().total()).isEqualTo(6);
        assertThat(sheet.skills().get(Skill.DECEPTION).parts())
                .containsExactly(new Value.Part("Charisma", 4), new Value.Part("Proficiency bonus", 2));
        assertThat(sheet.attacks()).extracting(a -> a.attackBonus().total(), a -> a.damageBonus().total())
                .containsExactly(Tuple.tuple(6, 4), Tuple.tuple(5, 3), Tuple.tuple(6, 0));
        assertThat(sheet.spellcasting()).singleElement().satisfies(casting -> {
            assertThat(casting.ability()).isEqualTo(CHARISMA);
            assertThat(casting.spellSaveDc().total()).isEqualTo(14);
            assertThat(casting.spellAttackBonus().total()).isEqualTo(6);
        });
        assertThat(sheet.spellSlots()).containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(sheet.pactMagic()).isEqualTo(new PactMagic(1, 1));
        assertThat(sheet.warnings()).isEmpty();
    }

    @Test
    void addsRacialAndChosenIncreasesShieldModifiersAndLoad() {
        var document = document(scores(10), ref("Strongling"), List.of(
                new ClassChoice(ref("Paladin"), null, 1, List.of()), new ClassChoice(ref("Bard"), null, 1, null)))
                .withIncrease(STRENGTH, 1)
                .withShield()
                .withEquipment(EquipmentProficiency.SHIELDS)
                .withModifiers(new ManualModifier("Ring of Protection", "stat:ARMOR_CLASS", Operation.ADD, 1),
                        new ManualModifier(" ", "stat:SPEED", Operation.ADD, 5))
                .withInventory(new InventoryLine(ref("Rope"), null, 1, true),
                        new InventoryLine(new ContentRef("Lucky coin", null), new BigDecimal("0.5"), 2, true),
                        new InventoryLine(new ContentRef("Mystery box", null), null, 1, true),
                        new InventoryLine(new ContentRef("Amulet", null), BigDecimal.ZERO, 1, true))
                .withCoins(new Coins(10, 0, 0, 40, 0))
                .build();

        Sheet sheet = calculator.calculate(document);

        assertThat(sheet.abilities().get(STRENGTH).score().parts()).containsExactly(new Value.Part("Base", 10),
                new Value.Part("Strongling", 2), new Value.Part("Ability score increase", 1));
        assertThat(sheet.armorClass().parts()).contains(new Value.Part("Shield", 2),
                new Value.Part("Ring of Protection", 1));
        assertThat(sheet.speed().parts()).contains(new Value.Part("Manual modifier", 5));
        assertThat(sheet.totalLoad()).as("12 lb carried + 6 lb shield").isEqualByComparingTo("18");
        assertThat(sheet.warnings()).containsExactlyInAnyOrder(
                "Mystery box has no weight, counted as 0 lb. Enter its weight, 0 if it weighs nothing",
                "Only 3 items can be attuned, 4 are",
                "The multiclass requirement of Paladin is not met",
                "The multiclass requirement of Bard is not met");
    }

    @Test
    void explainsWhatIsMissingInADraft() {
        assertThatExceptionOfType(IncompleteCharacterException.class)
                .isThrownBy(() -> calculator.calculate(document(Map.of(), null, List.of()).build()))
                .satisfies(e -> assertThat(e.problems())
                        .containsExactly("Enter all six ability scores", "Choose a race", "Add a class"));
    }

    @Test
    void reportsEveryInvalidInput() {
        var document = document(SHEET_SCORES, new ContentRef("Tabaxi", "wikidot"), List.of(
                new ClassChoice(ref("Warlock"), null, 0, List.of()), new ClassChoice(null, null, 1, List.of())))
                .withArmor(ref("Spear"))
                .withModifiers(new ManualModifier("Curse", "luck:ALL", Operation.ADD, -1),
                        new ManualModifier("Typo", "skill:STEALTH", null, 1),
                        new ManualModifier("", "skill:STEALTH", null, 1))
                .withAttacks(new Attack("Fist", null, false, "1", true), new Attack("", null, false, "", true))
                .build();

        assertThatExceptionOfType(IncompleteCharacterException.class)
                .isThrownBy(() -> calculator.calculate(document))
                .satisfies(e -> assertThat(e.problems()).containsExactly(
                        "Unknown race 'Tabaxi' from wikidot",
                        "Warlock needs a level of at least 1",
                        "Choose a class",
                        "Spear is not armor",
                        "Unknown modifier target 'luck:ALL' of 'Curse'",
                        "Choose an operation for the modifier 'Typo'",
                        "Choose an operation for the modifier 'Manual modifier'",
                        "Choose an ability for the attack Fist",
                        "Choose an ability for the attack without a name"));
    }

    @Test
    void refusesTheSameClassTwiceAndNegativeAmounts() {
        var document = document(SHEET_SCORES, ref("Testling"), List.of(
                new ClassChoice(ref("Bard"), null, 1, List.of()), new ClassChoice(ref("Bard"), null, 2, List.of())))
                .withInventory(new InventoryLine(ref("Rope"), null, -1, false),
                        new InventoryLine(new ContentRef("Rock", null), new BigDecimal("-2"), 1, false))
                .build();

        assertThatExceptionOfType(IncompleteCharacterException.class)
                .isThrownBy(() -> calculator.calculate(document))
                .satisfies(e -> assertThat(e.problems()).containsExactly(
                        "Bard is listed twice, raise its level instead",
                        "Rope: quantity and weight cannot be negative",
                        "Rock: quantity and weight cannot be negative"));
    }

    @Test
    void refusesNegativeCoinsEvenWhenTheOthersOutweighThemAndMoreCoinsThanItCanCount() {
        Map.of(new Coins(10, 0, 0, -1, 0), "Coins cannot be negative",
                new Coins(Integer.MAX_VALUE, 1, 0, 0, 0), "Too many coins: 2147483648").forEach((coins, problem) -> {
                    var document = document(SHEET_SCORES, ref("Testling"),
                            List.of(new ClassChoice(ref("Bard"), null, 1, List.of()))).withCoins(coins).build();

                    assertThatExceptionOfType(IncompleteCharacterException.class)
                            .isThrownBy(() -> calculator.calculate(document))
                            .satisfies(e -> assertThat(e.problems()).containsExactly(problem));
                });
    }

    @Test
    void warnsAboutArmorAndAShieldWithoutProficiencyEvenWhenHeavierArmorIsTicked() {
        var document = document(SHEET_SCORES, ref("Testling"),
                List.of(new ClassChoice(ref("Bard"), null, 1, List.of())))
                .withArmor(ref("Chain Shirt"))
                .withShield()
                .withEquipment(EquipmentProficiency.LIGHT_ARMOR, EquipmentProficiency.HEAVY_ARMOR)
                .build();

        assertThat(calculator.calculate(document).warnings()).containsExactly(
                "Chain Shirt needs proficiency with medium armor: disadvantage on Strength and Dexterity rolls,"
                        + " no spellcasting",
                "The shield needs proficiency with shields: disadvantage on Strength and Dexterity rolls,"
                        + " no spellcasting");
    }

    @Test
    void refusesNegativeNumbersAndMoreThanThreeDeathSaves() {
        var document = document(SHEET_SCORES, ref("Testling"),
                List.of(new ClassChoice(ref("Bard"), null, 1, List.of())))
                .withCurrentHitPoints(-1)
                .withTrackers(-5, -2, 4, 0)
                .build();

        assertThatExceptionOfType(IncompleteCharacterException.class)
                .isThrownBy(() -> calculator.calculate(document))
                .satisfies(e -> assertThat(e.problems()).containsExactly(
                        "Experience points cannot be negative",
                        "Current hit points cannot be negative",
                        "Temporary hit points cannot be negative",
                        "Death saves are 0 to 3 each"));
    }

    @Test
    void warnsAboutScoresAboveThirtyAndExpertiseWithoutProficiency() {
        var document = document(SHEET_SCORES, ref("Testling"),
                List.of(new ClassChoice(ref("Bard"), null, 1, List.of())))
                .withIncrease(CHARISMA, 13)
                .withProficiencies(Set.of(), Set.of(Skill.ARCANA))
                .withExpertise(Set.of(Skill.ARCANA, Skill.SLEIGHT_OF_HAND))
                .build();

        assertThat(calculator.calculate(document).warnings()).containsExactly(
                "Expertise in Sleight of hand needs proficiency in it",
                "Charisma is 31, above the maximum of 30");
    }

    @Test
    void warnsAboutChoicesThatCountForNothing() {
        when(content.findRace("Elfling")).thenReturn(Optional.of(
                new Race("Elfling", 30, Map.of(), List.of(), List.of("High Elfling", "Wood Elfling"), SRD)));
        var document = document(SHEET_SCORES, ref("Elfling"),
                List.of(new ClassChoice(ref("Bard"), ref("Banana Knight"), 1, List.of())))
                .withInventory(new InventoryLine(null, null, 1, false),
                        new InventoryLine(new ContentRef(" ", null), null, 1, false))
                .withCurrentHitPoints(99)
                .build();

        assertThat(calculator.calculate(document).warnings()).containsExactly(
                "Pick a subrace or version of Elfling: High Elfling, Wood Elfling",
                "Unknown subclass 'Banana Knight' of Bard, its features are not counted",
                "Current hit points are above the maximum of 10");
    }

    @Test
    void remindsOfIncreasesThePlayerChoosesUntilOneIsEntered() {
        when(content.findRace("Halfling-ish")).thenReturn(Optional.of(new Race("Halfling-ish", 30, Map.of(),
                List.of(new Trait("Ability Score Increase", "One ability score of your choice increases by 1.")),
                List.of(), SRD)));
        var bard = List.of(new ClassChoice(ref("Bard"), null, 1, List.of()));

        assertThat(calculator.calculate(document(SHEET_SCORES, ref("Halfling-ish"), bard).build()).warnings())
                .containsExactly("Enter the ability score increases you choose for Halfling-ish, under Character: "
                        + "One ability score of your choice increases by 1.");
        assertThat(calculator.calculate(document(SHEET_SCORES, ref("Halfling-ish"), bard)
                .withIncrease(WISDOM, 1).build()).warnings()).isEmpty();
    }

    @Test
    void remindsABardOfJackOfAllTradesFromLevel2UntilItIsTicked() {
        var first = document(SHEET_SCORES, ref("Testling"), List.of(new ClassChoice(ref("Bard"), null, 1, List.of())));
        var second = document(SHEET_SCORES, ref("Testling"), List.of(new ClassChoice(ref("Bard"), null, 2, List.of())));

        assertThat(calculator.calculate(first.build()).warnings()).isEmpty();
        assertThat(calculator.calculate(second.build()).warnings())
                .containsExactly("Tick Jack of All Trades, under Character: a bard has it from level 2");
        assertThat(calculator.calculate(second.withJackOfAllTrades().build()).warnings()).isEmpty();
    }

    @Test
    void countsFeaturesOfRaceClassAndSubclass() {
        when(content.findRace("Hill Dwarf"))
                .thenReturn(Optional.of(new Race("Hill Dwarf", 25, Map.of(), List.of(), List.of(), SRD)));
        when(content.findClass("Monk")).thenReturn(Optional.of(new ClassDetails(new CharacterClass("Monk", 8,
                Optional.empty(), Progression.NONE, List.of(Set.of(DEXTERITY, WISDOM))), List.of(), "", "", List.of(),
                SRD)));
        caster("Sorcerer", Progression.FULL);
        when(content.findSubclass("Sorcerer", "Draconic Bloodline"))
                .thenReturn(Optional.of(new Subclass("Draconic Bloodline", "Sorcerer", List.of(), Optional.empty(),
                        SRD)));
        var monk = document(SHEET_SCORES, ref("Hill Dwarf"),
                List.of(new ClassChoice(ref("Monk"), null, 2, List.of()))).build();
        var sorcerer = document(SHEET_SCORES, ref("Testling"),
                List.of(new ClassChoice(ref("Sorcerer"), ref("Draconic Bloodline"), 1, List.of()))).build();

        Sheet monkSheet = calculator.calculate(monk);
        Sheet sorcererSheet = calculator.calculate(sorcerer);

        assertThat(monkSheet.armorClass().parts()).containsExactly(new Value.Part("Unarmored Defense", 10),
                new Value.Part("Dexterity", 3), new Value.Part("Wisdom", 1));
        assertThat(monkSheet.speed().parts()).containsExactly(new Value.Part("Hill Dwarf", 25),
                new Value.Part("Unarmored Movement", 10));
        assertThat(monkSheet.hitPointMaximum().parts()).contains(new Value.Part("Dwarven Toughness", 2));
        assertThat(sorcererSheet.armorClass().total()).isEqualTo(16);
        assertThat(sorcererSheet.hitPointMaximum().parts()).contains(new Value.Part("Draconic Resilience", 1));
    }

    @Test
    void passesRuleViolationsOnAsProblems() {
        var document = document(SHEET_SCORES, ref("Testling"),
                List.of(new ClassChoice(ref("Warlock"), null, 1, List.of(5)))).build();

        assertThatExceptionOfType(IncompleteCharacterException.class)
                .isThrownBy(() -> calculator.calculate(document))
                .satisfies(e -> assertThat(e.problems()).singleElement().asString()
                        .startsWith("The first character level always has maximum hit points"));
    }

    @Test
    void refusesMoreLinesThanACharacterNeedsBeforeAnyLookup() {
        var line = new InventoryLine(ref("Rope"), null, 1, false);
        var choice = new ClassChoice(ref("Warlock"), null, 1, List.of());
        var tooMany = document(SHEET_SCORES, ref("Testling"), Collections.nCopies(21, choice))
                .withInventory(Collections.nCopies(201, line).toArray(InventoryLine[]::new)).build();
        var full = document(SHEET_SCORES, ref("Testling"), List.of(choice))
                .withInventory(Collections.nCopies(200, line).toArray(InventoryLine[]::new)).build();

        assertThatExceptionOfType(IncompleteCharacterException.class)
                .isThrownBy(() -> calculator.calculate(tooMany))
                .satisfies(e -> assertThat(e.problems()).containsExactly("The inventory takes at most 200 lines",
                        "A character has at most 20 classes"));
        verifyNoInteractions(content);
        assertThat(calculator.calculate(full)).isNotNull();
    }

    @Test
    void aSubclassThatGrantsSpellcastingMakesItsClassAThirdCaster() {
        when(content.findClass("Fighter")).thenReturn(Optional.of(new ClassDetails(new CharacterClass("Fighter", 10,
                Optional.empty(), Progression.NONE, List.of(Set.of(STRENGTH), Set.of(DEXTERITY))), List.of(), "", "",
                List.of(), SRD)));
        when(content.findSubclass("Fighter", "Eldritch Knight")).thenReturn(Optional.of(new Subclass(
                "Eldritch Knight", "Fighter", List.of(), Optional.of(INTELLIGENCE), SRD)));
        var document = document(SHEET_SCORES, ref("Testling"),
                List.of(new ClassChoice(ref("Fighter"), ref("Eldritch Knight"), 3, List.of()))).build();

        Sheet sheet = calculator.calculate(document);

        assertThat(sheet.spellcasting()).extracting(Sheet.Spellcasting::ability).containsExactly(INTELLIGENCE);
        assertThat(sheet.spellSlots()).containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void aSubclassThatGrantsSpellcastingLeavesAClassThatAlreadyCastsAlone() {
        caster("Sorcerer", Progression.FULL);
        when(content.findSubclass("Sorcerer", "Odd Magic")).thenReturn(Optional.of(new Subclass(
                "Odd Magic", "Sorcerer", List.of(), Optional.of(INTELLIGENCE), SRD)));
        var document = document(SHEET_SCORES, ref("Testling"),
                List.of(new ClassChoice(ref("Sorcerer"), ref("Odd Magic"), 3, List.of()))).build();

        Sheet sheet = calculator.calculate(document);

        assertThat(sheet.spellcasting()).extracting(Sheet.Spellcasting::ability).containsExactly(CHARISMA);
        assertThat(sheet.spellSlots()).containsExactly(4, 2, 0, 0, 0, 0, 0, 0, 0);
    }

    private void caster(String name, Progression progression) {
        when(content.findClass(name)).thenReturn(Optional.of(new ClassDetails(new CharacterClass(name, 8,
                Optional.of(CHARISMA), progression, List.of(Set.of(CHARISMA))), List.of(), "", "", List.of(), SRD)));
    }

    private static Item item(String name, String weight, Optional<Armor> armor) {
        return new Item(name, "gear", new BigDecimal(weight), BigDecimal.ONE, "", armor, Optional.empty(), SRD);
    }

    private static ContentRef ref(String name) {
        return new ContentRef(name, "open5e");
    }

    private static Map<Ability, Integer> scores(int score) {
        return Map.of(STRENGTH, score, DEXTERITY, score, CONSTITUTION, score, INTELLIGENCE, score, WISDOM, score,
                CHARISMA, score);
    }

    private static DocumentBuilder document(Map<Ability, Integer> scores, ContentRef race, List<ClassChoice> classes) {
        return new DocumentBuilder(scores, race, classes);
    }
}
