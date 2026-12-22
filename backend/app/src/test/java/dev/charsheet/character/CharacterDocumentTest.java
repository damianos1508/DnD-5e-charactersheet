package dev.charsheet.character;

import static org.assertj.core.api.Assertions.assertThat;

import dev.charsheet.rules.Ability;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CharacterDocumentTest {

    @Test
    void dropsGapsInListsSetsAndMaps() {
        Map<Ability, Integer> scores = new HashMap<>(Map.of(Ability.STRENGTH, 10));
        scores.put(Ability.DEXTERITY, null);
        Map<Integer, Integer> used = new HashMap<>(Map.of(1, 2));
        used.put(3, null);
        var document = new CharacterDocument("Gappy", null, null, 0, null, null, Arrays.asList(null, null), scores,
                null, new HashSet<>(Arrays.asList(Ability.WISDOM, null)), null, null, false,
                new HashSet<>(Arrays.asList(EquipmentProficiency.SHIELDS, null)), null, Arrays.asList("Common", null),
                null, null, false, null, null, null, Arrays.asList(new ContentRef("Hex", "open5e"), null),
                Arrays.asList("Grappler", null), null, 0, 0, 0, 0, used, 0, false, null, null, null, null,
                null, null, null);

        assertThat(document.classes()).isEmpty();
        assertThat(document.abilityScores()).isEqualTo(Map.of(Ability.STRENGTH, 10));
        assertThat(document.usedSpellSlots()).isEqualTo(Map.of(1, 2));
        assertThat(document.savingThrowProficiencies()).containsExactly(Ability.WISDOM);
        assertThat(document.spells()).containsExactly(new ContentRef("Hex", "open5e"));
        assertThat(document.feats()).isEqualTo(List.of("Grappler"));
        assertThat(document.equipmentProficiencies()).containsExactly(EquipmentProficiency.SHIELDS);
        assertThat(document.languages()).isEqualTo(List.of("Common"));
        assertThat(document.otherWeapons()).isEmpty();
        assertThat(document.tools()).isEmpty();
    }
}
