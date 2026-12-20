package dev.charsheet.content;

import dev.charsheet.rules.Ability;
import dev.charsheet.rules.CharacterClass;
import java.util.List;

/** A class: what the rules engine needs, plus what the character sheet shows. */
public record ClassDetails(
        CharacterClass characterClass, List<Ability> savingThrows, List<Feature> features, Attribution attribution) {

    public ClassDetails {
        savingThrows = List.copyOf(savingThrows);
        features = List.copyOf(features);
    }
}
