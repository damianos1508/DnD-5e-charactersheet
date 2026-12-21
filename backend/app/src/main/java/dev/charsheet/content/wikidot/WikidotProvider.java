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
    private static final Logger LOG = LoggerFactory.getLogger(WikidotProvider.class);

    private final ContentCache cache;
    private final WikidotClient client;
    private final JsonMapper json;
    private final Clock clock;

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

    private Optional<CachedEntry> fetch(CachedEntry listed) {
        try {
            // A listed page that is gone is kept as empty, so it is not asked for again.
            String html = client.page(listed.key()).orElse("");
            CachedEntry page = new CachedEntry(ID, listed.type(), listed.key(), listed.name(), payload(html),
                    listed.licenseNote(), now());
            cache.saveAll(List.of(page));
            return Optional.of(page);
        } catch (WikidotException e) {
            LOG.warn(e.getMessage());
            return Optional.empty();
        }
    }

    private void index(ContentType type) {
        ListPage list = LISTS.get(type);
        if (list == null || cache.count(ID, type) > 0) {
            return;
        }
        try {
            client.page(list.path()).ifPresentOrElse(html -> cache.saveAll(WikidotParser.links(html, list.prefix())
                            .stream()
                            .map(link -> new CachedEntry(ID, type, link.path(), link.name(), "{}",
                                    WikidotParser.LICENSE_NOTE, now()))
                            .toList()),
                    () -> LOG.warn("The Wikidot list page {} is missing; has the site changed?", list.path()));
        } catch (WikidotException e) {
            LOG.warn(e.getMessage());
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
