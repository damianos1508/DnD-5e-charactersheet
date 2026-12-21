package dev.charsheet.rules;

import static dev.charsheet.rules.TestClasses.BARD;
import static dev.charsheet.rules.TestClasses.WARLOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CharacterBuildTest {

    @Test
    void totalLevelIsTheSumOfAllClassLevels() {
        assertThat(withLevels(new ClassLevel(WARLOCK, 3), new ClassLevel(BARD, 2)).totalLevel()).isEqualTo(5);
    }

    @Test
    void rejectsMissingAbilityScores() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> RulesEngineTest.build(Map.of(Ability.STRENGTH, 10), List.of(new ClassLevel(BARD, 1))));
    }

    @Test
    void rejectsAbilityScoresOutsideOneToThirty() {
        List<ClassLevel> bard = List.of(new ClassLevel(BARD, 1));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> RulesEngineTest.build(RulesEngineTest.scores(10, 0, 10, 10, 10, 10), bard))
                .withMessage("Dexterity is 0, an ability score is 1 to 30");
        assertThatIllegalArgumentException().isThrownBy(
                () -> RulesEngineTest.build(RulesEngineTest.scores(10, 10, 10, 10, 10, 31), bard));
        assertThatNoException().isThrownBy(
                () -> RulesEngineTest.build(RulesEngineTest.scores(1, 30, 10, 10, 10, 10), bard));
    }

    @Test
    void rejectsTotalLevelsOutsideOneToTwenty() {
        assertThatIllegalArgumentException().isThrownBy(CharacterBuildTest::withLevels);
        assertThatIllegalArgumentException().isThrownBy(
                () -> withLevels(new ClassLevel(WARLOCK, 11), new ClassLevel(BARD, 10)));
    }

    @Test
    void onlyTheStartingClassHasNoRollForItsFirstLevel() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> withLevels(new ClassLevel(WARLOCK, 1, List.of(5)), new ClassLevel(BARD, 1)));
        assertThatNoException().isThrownBy(
                () -> withLevels(new ClassLevel(WARLOCK, 1), new ClassLevel(BARD, 1, List.of(5))));
    }

    @Test
    void rejectsNegativeCoins() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CharacterBuild(
                RulesEngineTest.scores(10, 10, 10, 10, 10, 10), List.of(new ClassLevel(BARD, 1)), false,
                Optional.empty(), List.of(), List.of(), List.of(), -1));
    }

    private static CharacterBuild withLevels(ClassLevel... levels) {
        return RulesEngineTest.build(RulesEngineTest.scores(10, 10, 10, 10, 10, 10), List.of(levels));
    }
}
