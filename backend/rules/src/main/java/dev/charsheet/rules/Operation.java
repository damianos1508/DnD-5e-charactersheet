package dev.charsheet.rules;

public enum Operation {
    /** Adds the modifier's value. */
    ADD,
    /** Replaces the result, whatever the other modifiers say. With several, the last one wins. */
    SET,
    /** Raises the result to the modifier's value, has no effect if it is already higher. */
    MINIMUM,
    /** Adds the proficiency bonus, at most once. */
    PROFICIENCY,
    /** Adds twice the proficiency bonus, replaces {@link #PROFICIENCY}. */
    EXPERTISE,
    /** Marks rolls with this value as made with advantage. */
    ADVANTAGE,
    /** Marks rolls with this value as made with disadvantage. Cancels out with advantage. */
    DISADVANTAGE
}
