package dev.charsheet.content;

import java.util.List;

/** A class or subclass feature and the class levels at which it is gained or improves. */
public record Feature(String name, String description, List<Integer> levels) {

    public Feature {
        levels = List.copyOf(levels);
    }
}
