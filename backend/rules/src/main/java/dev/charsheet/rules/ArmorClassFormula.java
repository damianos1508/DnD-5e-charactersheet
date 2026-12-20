package dev.charsheet.rules;

import java.util.List;

/** A way to calculate AC while no armor is worn, for example Unarmored Defense or Mage Armor. */
public record ArmorClassFormula(Source source, int base, List<Ability> abilities) {

    public ArmorClassFormula {
        abilities = List.copyOf(abilities);
    }
}
