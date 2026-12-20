package dev.charsheet.rules;

import java.util.List;

/** A calculated value that explains itself: the total is always the sum of its parts. */
public record DerivedValue(List<Part> parts, boolean advantage) {

    public record Part(Origin origin, int value) {
    }

    public DerivedValue {
        parts = List.copyOf(parts);
    }

    public int total() {
        return parts.stream().mapToInt(Part::value).sum();
    }
}
