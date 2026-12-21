package dev.charsheet.character;

import dev.charsheet.rules.Operation;

/**
 * Anything the content does not cover, such as a magic item or a feat. {@code target} is written as
 * {@code score:STRENGTH}, {@code save:DEXTERITY}, {@code skill:STEALTH} or {@code stat:ARMOR_CLASS}.
 */
public record ManualModifier(String source, String target, Operation operation, int value) {
}
