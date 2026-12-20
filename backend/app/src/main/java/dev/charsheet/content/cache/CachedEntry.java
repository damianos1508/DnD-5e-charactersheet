package dev.charsheet.content.cache;

import dev.charsheet.content.ContentType;
import java.time.Instant;

/** One provider answer as stored. {@code payload} is the provider's JSON, unchanged. */
public record CachedEntry(
        String source, ContentType type, String key, String name, String payload, String licenseNote,
        Instant fetchedAt) {
}
