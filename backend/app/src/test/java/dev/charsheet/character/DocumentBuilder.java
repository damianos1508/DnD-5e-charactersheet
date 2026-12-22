package dev.charsheet.character;

import dev.charsheet.rules.Ability;
import dev.charsheet.rules.Skill;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds the many-fielded {@link CharacterDocument} for tests, naming only what a test cares about. */
final class DocumentBuilder {

    private final Map<Ability, Integer> scores;
    private final ContentRef race;
    private final List<ClassChoice> classes;
    private final Map<Ability, Integer> increases = new HashMap<>();
    private Set<Ability> savingThrows = Set.of();
    private Set<Skill> skills = Set.of();
    private ContentRef armor;
    private boolean shield;
    private boolean jackOfAllTrades;
    private List<InventoryLine> inventory = List.of();
    private Coins coins;
    private List<Attack> attacks = List.of();
    private List<ManualModifier> modifiers = List.of();
    private int currentHitPoints;
    private Set<Skill> expertise = Set.of();
    private int[] trackers = new int[4];
    private Set<EquipmentProficiency> equipment = Set.of();

    DocumentBuilder(Map<Ability, Integer> scores, ContentRef race, List<ClassChoice> classes) {
        this.scores = scores;
        this.race = race;
        this.classes = classes;
    }

    DocumentBuilder withIncrease(Ability ability, int increase) {
        increases.put(ability, increase);
        return this;
    }

    DocumentBuilder withProficiencies(Set<Ability> savingThrows, Set<Skill> skills) {
        this.savingThrows = savingThrows;
        this.skills = skills;
        return this;
    }

    DocumentBuilder withArmor(ContentRef armor) {
        this.armor = armor;
        return this;
    }

    DocumentBuilder withShield() {
        this.shield = true;
        return this;
    }

    DocumentBuilder withJackOfAllTrades() {
        this.jackOfAllTrades = true;
        return this;
    }

    DocumentBuilder withInventory(InventoryLine... lines) {
        this.inventory = List.of(lines);
        return this;
    }

    DocumentBuilder withCoins(Coins coins) {
        this.coins = coins;
        return this;
    }

    DocumentBuilder withAttacks(Attack... attacks) {
        this.attacks = List.of(attacks);
        return this;
    }

    DocumentBuilder withModifiers(ManualModifier... modifiers) {
        this.modifiers = List.of(modifiers);
        return this;
    }

    DocumentBuilder withCurrentHitPoints(int hitPoints) {
        this.currentHitPoints = hitPoints;
        return this;
    }

    DocumentBuilder withEquipment(EquipmentProficiency... proficiencies) {
        this.equipment = Set.of(proficiencies);
        return this;
    }

    DocumentBuilder withExpertise(Set<Skill> skills) {
        this.expertise = skills;
        return this;
    }

    /** Experience points, temporary hit points, death save successes and failures. */
    DocumentBuilder withTrackers(int experiencePoints, int temporaryHitPoints, int successes, int failures) {
        this.trackers = new int[] {experiencePoints, temporaryHitPoints, successes, failures};
        return this;
    }

    CharacterDocument build() {
        return new CharacterDocument("Test", null, null, trackers[0], race, null, classes, scores, increases,
                savingThrows, skills, expertise, jackOfAllTrades, equipment, null, null, null, armor, shield, inventory,
                coins, attacks, null, null, modifiers,
                currentHitPoints, trackers[1], trackers[2], trackers[3], Map.of(), 0, false, null, null, null, null,
                null, null, null);
    }
}
