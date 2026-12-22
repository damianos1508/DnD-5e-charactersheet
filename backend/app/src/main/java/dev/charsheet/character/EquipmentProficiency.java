package dev.charsheet.character;

import java.util.Locale;

/** The kinds of armor and weapons the paper sheet has a box for. */
public enum EquipmentProficiency {
    LIGHT_ARMOR, MEDIUM_ARMOR, HEAVY_ARMOR, SHIELDS, SIMPLE_WEAPONS, MARTIAL_WEAPONS;

    /** "medium armor", as a sentence names it. */
    String label() {
        return name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
