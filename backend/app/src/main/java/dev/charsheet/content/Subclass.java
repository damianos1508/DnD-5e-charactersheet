package dev.charsheet.content;

import java.util.List;

public record Subclass(String name, String className, List<Feature> features, Attribution attribution) {

    public Subclass {
        features = List.copyOf(features);
    }
}
