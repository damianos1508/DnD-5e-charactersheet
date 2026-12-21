package dev.charsheet.content;

import dev.charsheet.rules.Ability;
import dev.charsheet.rules.CharacterClass;
import java.util.List;

/**
 * A class: what the rules engine needs, plus what the character sheet shows.
 *
 * @param proficiencies what a character starting in this class is proficient in, as text; empty if unknown
 * @param equipment the starting equipment with its choices, as text; empty if unknown
 */
public record ClassDetails(
        CharacterClass characterClass,
        List<Ability> savingThrows,
        String proficiencies,
        String equipment,
        List<Feature> features,
        Attribution attribution) {

    public ClassDetails {
        savingThrows = List.copyOf(savingThrows);
        features = List.copyOf(features);
    }
}
