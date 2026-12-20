package dev.charsheet.content;

import java.util.List;

/** A spell. Level 0 is a cantrip. Texts such as range and duration are kept as the source writes them. */
public record Spell(
        String name,
        int level,
        String school,
        List<String> classes,
        String castingTime,
        String range,
        String components,
        String duration,
        boolean concentration,
        boolean ritual,
        String description,
        String higherLevels,
        Attribution attribution) {

    public Spell {
        classes = List.copyOf(classes);
    }
}
