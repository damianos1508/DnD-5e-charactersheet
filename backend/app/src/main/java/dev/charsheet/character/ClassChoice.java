package dev.charsheet.character;

import java.util.List;

/** Levels in one class. {@code subclass} may be empty; {@code hitPointRolls} as in the rules engine. */
public record ClassChoice(ContentRef characterClass, ContentRef subclass, int level, List<Integer> hitPointRolls) {

    public ClassChoice {
        hitPointRolls = hitPointRolls == null ? List.of() : List.copyOf(hitPointRolls);
    }
}
