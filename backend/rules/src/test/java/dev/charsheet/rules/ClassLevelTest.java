package dev.charsheet.rules;

import static dev.charsheet.rules.TestClasses.BARD;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.util.List;
import org.junit.jupiter.api.Test;

class ClassLevelTest {

    @Test
    void acceptsRollsWithinTheHitDie() {
        assertThatNoException().isThrownBy(() -> new ClassLevel(BARD, 2, List.of(1, 8)));
    }

    @Test
    void rejectsImpossibleValues() {
        assertThatIllegalArgumentException().as("level").isThrownBy(() -> new ClassLevel(BARD, 0));
        assertThatIllegalArgumentException().as("too many rolls")
                .isThrownBy(() -> new ClassLevel(BARD, 1, List.of(3, 4)));
        assertThatIllegalArgumentException().as("roll too low").isThrownBy(() -> new ClassLevel(BARD, 1, List.of(0)));
        assertThatIllegalArgumentException().as("roll too high").isThrownBy(() -> new ClassLevel(BARD, 1, List.of(9)));
    }
}
