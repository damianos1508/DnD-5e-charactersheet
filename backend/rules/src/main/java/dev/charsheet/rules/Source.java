package dev.charsheet.rules;

/** What grants a modifier, for example {@code ITEM "Shield"}. */
public record Source(Type type, String name) implements Origin {

    public enum Type {
        RACE, CLASS, SUBCLASS, BACKGROUND, ITEM, FEAT, SPELL, MANUAL
    }
}
