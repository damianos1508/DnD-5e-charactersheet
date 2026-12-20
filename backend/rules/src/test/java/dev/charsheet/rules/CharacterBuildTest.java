package dev.charsheet.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CharacterBuildTest {

    @Test
    void totalLevelIsTheSumOfAllClassLevels() {
        assertThat(withLevels(new ClassLevel("Warlock", 3, 8), new ClassLevel("Bard", 2, 8)).totalLevel())
                .isEqualTo(5);
    }

    @Test
    void rejectsMissingAbilityScores() {
        assertThatIllegalArgumentException().isThrownBy(() -> RulesEngineTest.build(
                Map.of(Ability.STRENGTH, 10), List.of(new ClassLevel("Bard", 1, 8))));
    }

    @Test
    void rejectsTotalLevelsOutsideOneToTwenty() {
        assertThatIllegalArgumentException().isThrownBy(CharacterBuildTest::withLevels);
        assertThatIllegalArgumentException().isThrownBy(
                () -> withLevels(new ClassLevel("Warlock", 11, 8), new ClassLevel("Bard", 10, 8)));
    }

    @Test
    void onlyTheStartingClassHasNoRollForItsFirstLevel() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> withLevels(new ClassLevel("Warlock", 1, 8, List.of(5)), new ClassLevel("Bard", 1, 8)));
        assertThatNoException().isThrownBy(
                () -> withLevels(new ClassLevel("Warlock", 1, 8), new ClassLevel("Bard", 1, 8, List.of(5))));
    }

    private static CharacterBuild withLevels(ClassLevel... levels) {
        return RulesEngineTest.build(RulesEngineTest.scores(10, 10, 10, 10, 10, 10), List.of(levels));
    }
}
