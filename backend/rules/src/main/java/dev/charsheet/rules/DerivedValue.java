package dev.charsheet.rules;

import java.util.List;

/**
 * A calculated value that explains itself: the total is always the sum of its parts. Advantage and disadvantage
 * cancel each other out, so at most one of them is set.
 */
public record DerivedValue(List<Part> parts, boolean advantage, boolean disadvantage) {

    public record Part(Origin origin, int value) {
    }

    public DerivedValue {
        parts = List.copyOf(parts);
    }

    /** A value that is not rolled, or rolled normally. */
    public DerivedValue(List<Part> parts) {
        this(parts, false, false);
    }

    public int total() {
        return parts.stream().mapToInt(Part::value).sum();
    }
}
