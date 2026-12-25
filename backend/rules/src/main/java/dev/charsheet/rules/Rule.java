package dev.charsheet.rules;

/** Parts of a derived value that come from the core rules, not from a modifier. */
public enum Rule implements Origin {
    BASE, PROFICIENCY_BONUS, EXPERTISE, JACK_OF_ALL_TRADES, MINIMUM_PER_LEVEL, ADVANTAGE, DISADVANTAGE
}
