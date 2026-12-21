package dev.charsheet.character;

import java.time.Instant;
import java.util.UUID;

public record CharacterSummary(UUID id, String name, Instant updatedAt) {
}
