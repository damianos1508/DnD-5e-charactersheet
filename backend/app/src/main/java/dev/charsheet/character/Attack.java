package dev.charsheet.character;

import dev.charsheet.rules.Ability;

/**
 * As on the paper sheet: the player picks the ability, whether they are proficient, and whether the ability modifier
 * adds to the damage, which it does not for most spell attacks or the off-hand attack.
 */
public record Attack(String name, Ability ability, boolean proficient, String damage, Boolean modifierOnDamage) {

    public Attack {
        modifierOnDamage = modifierOnDamage == null || modifierOnDamage; // attacks saved before the choice existed
    }
}
