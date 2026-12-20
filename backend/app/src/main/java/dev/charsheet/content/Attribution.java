package dev.charsheet.content;

import java.time.Instant;

/** Where a content entry comes from. The app shows it next to every entry, as the licences require. */
public record Attribution(String source, String licenseNote, Instant fetchedAt) {
}
