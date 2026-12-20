package dev.charsheet.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CharacterBuildTest {

    @Test
    void totalLevelIsTheSumOfAllClassLevels() {
        assertThat(withLevels(new ClassLevel("Warlock", 3), new ClassLevel("Bard", 2)).totalLevel()).isEqualTo(5);
    }

    @Test
    void rejectsMissingAbilityScores() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CharacterBuild(
                Map.of(Ability.STRENGTH, 10), List.of(new ClassLevel("Bard", 1)), false, List.of()));
    }

    @Test
    void rejectsInvalidLevels() {
        assertThatIllegalArgumentException().isThrownBy(CharacterBuildTest::withLevels);
        assertThatIllegalArgumentException().isThrownBy(
                () -> withLevels(new ClassLevel("Warlock", 2), new ClassLevel("Bard", 0)));
        assertThatIllegalArgumentException().isThrownBy(
                () -> withLevels(new ClassLevel("Warlock", 11), new ClassLevel("Bard", 10)));
    }

    private static CharacterBuild withLevels(ClassLevel... levels) {
        return new CharacterBuild(RulesEngineTest.scores(10, 10, 10, 10, 10, 10), List.of(levels), false, List.of());
    }
}
