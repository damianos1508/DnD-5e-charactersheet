package dev.charsheet.rules;

/** A value that modifiers can change and the engine can derive. */
public sealed interface Target permits Target.AbilityScore, Target.SavingThrow, Skill, Stat {

    record AbilityScore(Ability ability) implements Target {
    }

    record SavingThrow(Ability ability) implements Target {
    }
}
