package dev.charsheet.content.wikidot;

import dev.charsheet.content.Background;
import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.ContentType;
import dev.charsheet.content.Item;
import dev.charsheet.content.Race;
import dev.charsheet.content.SearchHit;
import dev.charsheet.content.Spell;
import dev.charsheet.content.Subclass;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.content.cache.ContentCache;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * What the SRD lacks, from dnd5e.wikidot.com, only if {@code content.wikidot.enabled} (ADR 15). Open5e is asked first.
 * A type's list page is fetched once for the names, a single page the first time it is needed; both stay cached.
 */
@Component
@Order(2)
@ConditionalOnProperty(name = "content.wikidot.enabled", havingValue = "true")
class WikidotProvider implements ContentProvider {

    static final String ID = "wikidot";

    /** The page listing all entries of a type, and how the paths of those entries start. */
    private record ListPage(String path, String prefix) {
    }

    private static final Map<ContentType, ListPage> LISTS = Map.of(ContentType.SPELL, new ListPage("spells", "spell:"));
    private static final int SEARCH_LIMIT = 20;
    /** How long to leave Wikidot alone after a failed request, so lookups do not wait for timeouts one by one. */
    private static final Duration PAUSE_AFTER_FAILURE = Duration.ofMinutes(5);
    private static final Logger LOG = LoggerFactory.getLogger(WikidotProvider.class);

    private final ContentCache cache;
    private final WikidotClient client;
    private final JsonMapper json;
    private final Clock clock;
    private Instant pausedUntil = Instant.MIN;

    WikidotProvider(ContentCache cache, WikidotClient client, JsonMapper json, Clock clock) {
        this.cache = cache;
        this.client = client;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Optional<Race> findRace(String name) {
        return Optional.empty();
    }

    @Override
    public Optional<ClassDetails> findClass(String name) {
        return Optional.empty();
    }

    @Override
    public Optional<Subclass> findSubclass(String className, String subclassName) {
        return Optional.empty();
    }

    @Override
    public Optional<Background> findBackground(String name) {
        return Optional.empty();
    }

    @Override
    public Optional<Spell> findSpell(String name) {
        return page(ContentType.SPELL, name).flatMap(entry -> WikidotParser.spell(entry, html(entry).orElse("")));
    }

    /** Items are not looked up on Wikidot: the SRD has the common ones, the rest the player enters by hand. */
    @Override
    public Optional<Item> findItem(String name) {
        return Optional.empty();
    }

    @Override
    public List<SearchHit> search(String query, ContentType type) {
        index(type);
        return cache.search(ID, type, query, SEARCH_LIMIT).stream()
                .map(entry -> new SearchHit(type, entry.name(), WikidotParser.attribution(entry, "")))
                .toList();
    }

    /** The listed entry with that name, its page fetched the first time it is needed. */
    private Optional<CachedEntry> page(ContentType type, String name) {
        index(type);
        return cache.find(ID, type, name).flatMap(entry -> html(entry).isPresent() ? Optional.of(entry) : fetch(entry));
    }

    // synchronized, and the cache read again inside, so lookups at the same time fetch a page only once.
    private synchronized Optional<CachedEntry> fetch(CachedEntry listed) {
        Optional<CachedEntry> fetched = cache.findByKey(ID, listed.type(), listed.key())
                .filter(entry -> html(entry).isPresent());
        if (fetched.isPresent()) {
            return fetched;
        }
        // A listed page that is gone is kept as empty, so it is not asked for again.
        return load(listed.key()).map(html -> {
            CachedEntry page = new CachedEntry(ID, listed.type(), listed.key(), listed.name(),
                    payload(html.orElse("")), listed.licenseNote(), now());
            cache.saveAll(List.of(page));
            return page;
        });
    }

    private synchronized void index(ContentType type) {
        ListPage list = LISTS.get(type);
        if (list == null || cache.count(ID, type) > 0) {
            return;
        }
        load(list.path()).ifPresent(html -> html.ifPresentOrElse(
                page -> cache.saveAll(WikidotParser.links(page, list.prefix()).stream()
                        .map(link -> new CachedEntry(ID, type, link.path(), link.name(), "{}",
                                WikidotParser.LICENSE_NOTE, now()))
                        .toList()),
                () -> LOG.warn("The Wikidot list page {} is missing; has the site changed?", list.path())));
    }

    /** The page, or an inner empty if the site says there is none; an outer empty if it could not be asked. */
    private Optional<Optional<String>> load(String path) {
        if (now().isBefore(pausedUntil)) {
            return Optional.empty();
        }
        try {
            return Optional.of(client.page(path));
        } catch (WikidotException e) {
            pausedUntil = now().plus(PAUSE_AFTER_FAILURE);
            LOG.warn("{}. Wikidot is left alone until {}.", e.getMessage(), pausedUntil);
            return Optional.empty();
        }
    }

    /** As precise as PostgreSQL keeps it, so a page read back equals the one just fetched. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private String payload(String html) {
        return json.writeValueAsString(Map.of("html", html));
    }

    /** Empty while only the list page has named the entry. */
    private Optional<String> html(CachedEntry entry) {
        JsonNode node = json.readTree(entry.payload());
        return node.has("html") ? Optional.of(node.path("html").asString()) : Optional.empty();
    }
}
