package dev.charsheet.character;

import java.time.Instant;

/** A character with the time of its last change, which tells one stored version from another. */
public record StoredCharacter(CharacterDocument document, Instant updatedAt) {
}
