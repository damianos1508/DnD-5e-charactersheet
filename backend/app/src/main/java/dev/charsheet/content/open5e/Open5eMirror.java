package dev.charsheet.content.open5e;

import dev.charsheet.content.ContentType;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.content.cache.ContentCache;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Copies the SRD 5.1 from Open5e into the cache on startup, one endpoint at a time and only where the cache has
 * nothing yet (ADR 8). If Open5e is unreachable the app starts anyway and tries again on the next start.
 */
@Component
class Open5eMirror implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(Open5eMirror.class);
    private static final Map<String, ContentType> ENDPOINTS = Map.of(
            "species", ContentType.RACE,
            "classes", ContentType.CLASS,
            "backgrounds", ContentType.BACKGROUND,
            "spells", ContentType.SPELL,
            "items", ContentType.ITEM);

    private final Open5eClient client;
    private final ContentCache cache;
    private final Clock clock;
    private final boolean enabled;

    Open5eMirror(Open5eClient client, ContentCache cache, Clock clock,
            @Value("${content.open5e.mirror-on-startup}") boolean enabled) {
        this.client = client;
        this.cache = cache;
        this.clock = clock;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (enabled) {
            mirrorMissing();
        }
    }

    void mirrorMissing() {
        ENDPOINTS.forEach((endpoint, type) -> {
            if (cache.count(Open5eProvider.ID, type) > 0) {
                return;
            }
            try {
                mirror(endpoint, type);
            } catch (RestClientException e) {
                LOG.warn("Could not mirror Open5e {}, will retry on the next start: {}", endpoint, e.getMessage());
            }
        });
    }

    private void mirror(String endpoint, ContentType type) {
        Instant now = clock.instant();
        List<CachedEntry> entries = client.fetchAll(endpoint).stream()
                .map(node -> new CachedEntry(Open5eProvider.ID,
                        type == ContentType.CLASS ? Open5eMapper.classType(node) : type,
                        node.path("key").asString(), node.path("name").asString(), node.toString(),
                        Open5eProvider.LICENSE_NOTE, now))
                .toList();
        cache.saveAll(entries);
        LOG.info("Mirrored {} Open5e {}", entries.size(), endpoint);
    }
}
