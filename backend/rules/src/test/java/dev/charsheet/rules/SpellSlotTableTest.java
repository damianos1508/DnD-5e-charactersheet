package dev.charsheet.rules;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SpellSlotTableTest {

    @Test
    void returnsNineSpellLevelsPaddedWithZeros() {
        assertThat(SpellSlotTable.forCasterLevel(0)).containsExactly(0, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(SpellSlotTable.forCasterLevel(1)).containsExactly(2, 0, 0, 0, 0, 0, 0, 0, 0);
        assertThat(SpellSlotTable.forCasterLevel(5)).containsExactly(4, 3, 2, 0, 0, 0, 0, 0, 0);
        assertThat(SpellSlotTable.forCasterLevel(20)).containsExactly(4, 3, 3, 3, 3, 2, 2, 1, 1);
    }
}
