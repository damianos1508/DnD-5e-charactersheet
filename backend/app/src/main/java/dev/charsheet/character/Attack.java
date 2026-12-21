package dev.charsheet.character;

import dev.charsheet.rules.Ability;

/** As on the paper sheet: the player picks the ability and whether they are proficient. */
public record Attack(String name, Ability ability, boolean proficient, String damage) {
}
