package dev.charsheet.content.open5e;

import dev.charsheet.content.ContentType;
import dev.charsheet.content.cache.CachedEntry;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Shortened SRD 5.1 responses of the Open5e API, see the NOTICE next to them. */
final class Fixtures {

    static final Instant FETCHED_AT = Instant.parse("2026-12-21T10:00:00Z");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private Fixtures() {
    }

    /** A whole API page, such as {@code "spells"}. */
    static String page(String endpoint) {
        try (InputStream in = Fixtures.class.getResourceAsStream("/open5e/" + endpoint + ".json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static CachedEntry entry(String endpoint, ContentType type, String name) {
        return find(endpoint, type, node -> node.path("name").asString().equals(name))
                .orElseThrow(() -> new IllegalArgumentException(name + " is not in the " + endpoint + " fixture"));
    }

    static List<CachedEntry> all(String endpoint, ContentType type) {
        return StreamSupport.stream(JSON.readTree(page(endpoint)).path("results").spliterator(), false)
                .map(node -> entry(endpoint, type, node.path("name").asString()))
                .toList();
    }

    static Optional<CachedEntry> byKey(String endpoint, ContentType type, String key) {
        return find(endpoint, type, node -> node.path("key").asString().equals(key));
    }

    private static Optional<CachedEntry> find(
            String endpoint, ContentType type, Predicate<JsonNode> match) {
        return StreamSupport.stream(JSON.readTree(page(endpoint)).path("results").spliterator(), false)
                .filter(match)
                .findFirst()
                .map(node -> new CachedEntry(Open5eProvider.ID, type, node.path("key").asString(),
                        node.path("name").asString(), node.toString(), Open5eProvider.LICENSE_NOTE, FETCHED_AT));
    }
}
