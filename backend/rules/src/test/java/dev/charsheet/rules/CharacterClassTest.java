package dev.charsheet.rules;

import static dev.charsheet.rules.CharacterClass.Progression.FULL;
import static dev.charsheet.rules.CharacterClass.Progression.NONE;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CharacterClassTest {

    @Test
    void rejectsInconsistentData() {
        assertThatIllegalArgumentException().as("hit die")
                .isThrownBy(() -> new CharacterClass("X", 7, Optional.empty(), NONE, List.of()));
        assertThatIllegalArgumentException().as("caster without ability")
                .isThrownBy(() -> new CharacterClass("X", 8, Optional.empty(), FULL, List.of()));
        assertThatIllegalArgumentException().as("ability without casting")
                .isThrownBy(() -> new CharacterClass("X", 8, Optional.of(Ability.WISDOM), NONE, List.of()));
    }
}
