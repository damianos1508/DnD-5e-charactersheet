package dev.charsheet.rules;

/** Where one part of a derived value comes from. */
public sealed interface Origin permits Ability, Rule, Source {
}
