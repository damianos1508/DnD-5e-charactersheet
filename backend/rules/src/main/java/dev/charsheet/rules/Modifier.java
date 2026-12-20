package dev.charsheet.rules;

public record Modifier(Source source, Target target, Operation operation, int value) {

    /** For operations that need no value, such as {@link Operation#PROFICIENCY}. */
    public Modifier(Source source, Target target, Operation operation) {
        this(source, target, operation, 0);
    }
}
