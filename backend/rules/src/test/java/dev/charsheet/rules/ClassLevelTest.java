package dev.charsheet.rules;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.util.List;
import org.junit.jupiter.api.Test;

class ClassLevelTest {

    @Test
    void acceptsRollsWithinTheHitDie() {
        assertThatNoException().isThrownBy(() -> new ClassLevel("Bard", 2, 8, List.of(1, 8)));
    }

    @Test
    void rejectsImpossibleValues() {
        assertThatIllegalArgumentException().as("level").isThrownBy(() -> new ClassLevel("Bard", 0, 8));
        assertThatIllegalArgumentException().as("die").isThrownBy(() -> new ClassLevel("Bard", 1, 7));
        assertThatIllegalArgumentException().as("too many rolls")
                .isThrownBy(() -> new ClassLevel("Bard", 1, 8, List.of(3, 4)));
        assertThatIllegalArgumentException().as("roll too low")
                .isThrownBy(() -> new ClassLevel("Bard", 1, 8, List.of(0)));
        assertThatIllegalArgumentException().as("roll too high")
                .isThrownBy(() -> new ClassLevel("Bard", 1, 8, List.of(9)));
    }
}
