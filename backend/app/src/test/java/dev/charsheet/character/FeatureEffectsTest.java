package dev.charsheet.character;

import static dev.charsheet.rules.Ability.CONSTITUTION;
import static dev.charsheet.rules.Ability.DEXTERITY;
import static dev.charsheet.rules.Ability.WISDOM;
import static org.assertj.core.api.Assertions.assertThat;

import dev.charsheet.rules.Armor;
import dev.charsheet.rules.ArmorClassFormula;
import dev.charsheet.rules.Modifier;
import dev.charsheet.rules.Source;
import dev.charsheet.rules.Stat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FeatureEffectsTest {

    private static final Source ITEM = new Source(Source.Type.ITEM, "Armor");
    private static final Optional<Armor> CHAIN_MAIL = Optional.of(new Armor(ITEM, Armor.Category.HEAVY, 16, 13, true));
    private static final Optional<Armor> LEATHER = Optional.of(new Armor(ITEM, Armor.Category.LIGHT, 11, 0, false));

    @ParameterizedTest(name = "monk {0}: +{1} ft")
    @CsvSource({"1, 0", "2, 10", "5, 10", "6, 15", "10, 20", "14, 25", "18, 30", "20, 30"})
    void unarmoredMovementGrowsWithMonkLevels(int level, int feet) {
        assertThat(speed(FeatureEffects.modifiers("Human", Map.of("Monk", level), Set.of(), Optional.empty(), false)))
                .isEqualTo(feet);
    }

    @Test
    void movementFeaturesNeedTheRightArmor() {
        assertThat(speed(FeatureEffects.modifiers("Human", Map.of("Monk", 2), Set.of(), LEATHER, false))).isZero();
        assertThat(speed(FeatureEffects.modifiers("Human", Map.of("Monk", 2), Set.of(), Optional.empty(), true)))
                .isZero();
        assertThat(speed(FeatureEffects.modifiers("Human", Map.of("Barbarian", 4), Set.of(), LEATHER, false)))
                .isZero();
        assertThat(speed(FeatureEffects.modifiers("Human", Map.of("Barbarian", 5), Set.of(), LEATHER, true)))
                .isEqualTo(10);
        assertThat(speed(FeatureEffects.modifiers("Human", Map.of("Barbarian", 5), Set.of(), CHAIN_MAIL, false)))
                .isZero();
    }

    @Test
    void hitPointsGrowWithTheLevelsTheFeatureCountsOn() {
        assertThat(FeatureEffects.modifiers("Hill Dwarf", Map.of("Fighter", 3, "Sorcerer", 2),
                Set.of("Draconic Bloodline"), Optional.empty(), false))
                .extracting(Modifier::value)
                .containsExactly(5, 2);
        assertThat(FeatureEffects.modifiers("Dwarf", Map.of("Sorcerer", 2), Set.of(), Optional.empty(), false))
                .isEmpty();
    }

    @Test
    void unarmoredDefenseDependsOnClassSubclassAndShield() {
        assertThat(FeatureEffects.armorClassFormulas(Map.of("Barbarian", 1), Set.of(), true))
                .extracting(ArmorClassFormula::abilities)
                .containsExactly(List.of(DEXTERITY, CONSTITUTION));
        assertThat(FeatureEffects.armorClassFormulas(Map.of("Monk", 1), Set.of(), false))
                .extracting(ArmorClassFormula::abilities)
                .containsExactly(List.of(DEXTERITY, WISDOM));
        assertThat(FeatureEffects.armorClassFormulas(Map.of("Sorcerer", 1), Set.of("Draconic Bloodline"), true))
                .extracting(ArmorClassFormula::base)
                .containsExactly(13);
        assertThat(FeatureEffects.armorClassFormulas(Map.of("Sorcerer", 1), Set.of(), false)).isEmpty();
    }

    @Test
    void unarmoredDefenseComesFromTheFirstClassThatHasIt() {
        Map<String, Integer> monkFirst = new LinkedHashMap<>();
        monkFirst.put("Fighter", 1);
        monkFirst.put("Monk", 1);
        monkFirst.put("Barbarian", 1);
        Map<String, Integer> barbarianFirst = new LinkedHashMap<>();
        barbarianFirst.put("Barbarian", 1);
        barbarianFirst.put("Monk", 1);

        assertThat(FeatureEffects.armorClassFormulas(monkFirst, Set.of(), false))
                .extracting(ArmorClassFormula::abilities).containsExactly(List.of(DEXTERITY, WISDOM));
        assertThat(FeatureEffects.armorClassFormulas(monkFirst, Set.of(), true)).isEmpty();
        assertThat(FeatureEffects.armorClassFormulas(barbarianFirst, Set.of(), false))
                .extracting(ArmorClassFormula::abilities).containsExactly(List.of(DEXTERITY, CONSTITUTION));
    }

    @Test
    void dwarvesAreNotSlowedByHeavyArmor() {
        assertThat(FeatureEffects.armorFor("Hill Dwarf", CHAIN_MAIL)).get()
                .extracting(Armor::strengthRequirement, Armor::stealthDisadvantage)
                .containsExactly(0, true);
        assertThat(FeatureEffects.armorFor("Human", CHAIN_MAIL)).isEqualTo(CHAIN_MAIL);
        assertThat(FeatureEffects.armorFor("Dwarf", Optional.empty())).isEmpty();
    }

    private static int speed(List<Modifier> modifiers) {
        return modifiers.stream().filter(m -> m.target() == Stat.SPEED).mapToInt(Modifier::value).sum();
    }
}
