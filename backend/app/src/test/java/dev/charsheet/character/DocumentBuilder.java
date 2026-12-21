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
    private List<InventoryLine> inventory = List.of();
    private Coins coins;
    private List<Attack> attacks = List.of();
    private List<ManualModifier> modifiers = List.of();
    private int currentHitPoints;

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

    CharacterDocument build() {
        return new CharacterDocument("Test", null, null, 0, race, null, classes, scores, increases, savingThrows,
                skills, null, false, armor, shield, inventory, coins, attacks, null, null, modifiers, currentHitPoints,
                0, 0, 0, false, null, null, null, null, null, null, null);
    }
}
