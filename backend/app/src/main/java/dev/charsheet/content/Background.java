package dev.charsheet.content;

import java.util.List;

public record Background(String name, String description, List<Trait> benefits, Attribution attribution) {

    public Background {
        benefits = List.copyOf(benefits);
    }
}
