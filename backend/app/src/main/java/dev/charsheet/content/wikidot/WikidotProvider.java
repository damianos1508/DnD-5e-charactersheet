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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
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

    /** The page listing all entries of a type, and which of its links lead to them. */
    private record ListPage(String path, Predicate<String> wanted) {
    }

    private static final Map<ContentType, ListPage> LISTS = Map.of(
            ContentType.SPELL, new ListPage("spells", path -> path.startsWith("spell:")),
            ContentType.RACE, new ListPage("lineage", path -> path.startsWith("lineage:")),
            ContentType.BACKGROUND, new ListPage("", path -> path.startsWith("background:")),
            ContentType.CLASS, new ListPage("", WikidotParser.CLASSES::contains),
            ContentType.SUBCLASS, new ListPage("", WikidotParser::isSubclass));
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
        return page(ContentType.RACE, name).flatMap(entry -> read(entry,
                html -> WikidotParser.race(entry, html, json.readTree(entry.payload()).path("version").asString(""))));
    }

    @Override
    public Optional<ClassDetails> findClass(String name) {
        return page(ContentType.CLASS, name).flatMap(entry -> read(entry,
                html -> WikidotParser.characterClass(entry, html)));
    }

    /** Subclasses of different classes may share a name, so the class decides which page is meant. */
    @Override
    public Optional<Subclass> findSubclass(String className, String subclassName) {
        index(ContentType.SUBCLASS);
        return cache.find(ID, ContentType.CLASS, className)
                .flatMap(characterClass -> cache.search(ID, ContentType.SUBCLASS, subclassName, SEARCH_LIMIT).stream()
                        .filter(entry -> entry.name().equalsIgnoreCase(subclassName)
                                && entry.key().startsWith(characterClass.key() + ":"))
                        .findFirst())
                .flatMap(this::fetched)
                .flatMap(entry -> read(entry, html -> WikidotParser.subclass(entry, html, className)));
    }

    @Override
    public Optional<Background> findBackground(String name) {
        return page(ContentType.BACKGROUND, name).flatMap(entry -> read(entry,
                html -> WikidotParser.background(entry, html)));
    }

    @Override
    public Optional<Spell> findSpell(String name) {
        return page(ContentType.SPELL, name).flatMap(entry -> read(entry, html -> WikidotParser.spell(entry, html)));
    }

    /** Items are not looked up on Wikidot: the SRD has the common ones, the rest the player enters by hand. */
    @Override
    public Optional<Item> findItem(String name) {
        return Optional.empty();
    }

    /** A subclass page lies under its class, as "warlock:hexblade" does. */
    @Override
    public List<SearchHit> searchSubclasses(String query, String className) {
        index(ContentType.SUBCLASS);
        return cache.find(ID, ContentType.CLASS, className)
                .map(characterClass -> cache.search(ID, ContentType.SUBCLASS, query, Integer.MAX_VALUE).stream()
                        .filter(entry -> entry.key().startsWith(characterClass.key() + ":"))
                        .limit(SEARCH_LIMIT)
                        .map(entry -> new SearchHit(ContentType.SUBCLASS, entry.name(),
                                WikidotParser.attribution(entry, "")))
                        .toList())
                .orElse(List.of());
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
        return cache.find(ID, type, name).flatMap(this::fetched);
    }

    private Optional<CachedEntry> fetched(CachedEntry entry) {
        return html(entry).isPresent() ? Optional.of(entry) : fetch(entry);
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
            String text = html.orElse("");
            CachedEntry page = new CachedEntry(ID, listed.type(), listed.key(), listed.name(), payload(text, ""),
                    listed.licenseNote(), now());
            List<CachedEntry> entries = new ArrayList<>(List.of(page));
            // Each book version of a race gets its own entry, so the search offers it once the page is known.
            if (listed.type() == ContentType.RACE) {
                WikidotParser.versions(text).forEach(version -> entries.add(new CachedEntry(ID, ContentType.RACE,
                        listed.key() + "#" + version, WikidotParser.versionName(listed.name(), version),
                        payload(text, version), listed.licenseNote(), now())));
            }
            cache.saveAll(entries);
            return page;
        });
    }

    private synchronized void index(ContentType type) {
        ListPage list = LISTS.get(type);
        if (list == null || cache.count(ID, type) > 0) {
            return;
        }
        // The home page lists several types, so one request indexes all of them.
        load(list.path()).ifPresent(html -> html.ifPresentOrElse(
                page -> LISTS.forEach((listed, same) -> {
                    if (same.path().equals(list.path()) && cache.count(ID, listed) == 0) {
                        cache.saveAll(WikidotParser.links(page, same.wanted()).stream()
                                .map(link -> new CachedEntry(ID, listed, link.path(), link.name(), "{}",
                                        WikidotParser.LICENSE_NOTE, now()))
                                .toList());
                    }
                }),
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

    private String payload(String html, String version) {
        return json.writeValueAsString(Map.of("html", html, "version", version));
    }

    /** Parses the page of an entry, and says so if a page that is there cannot be read. */
    private <T> Optional<T> read(CachedEntry entry, Function<String, Optional<T>> parser) {
        String html = html(entry).orElse("");
        Optional<T> found = parser.apply(html);
        if (found.isEmpty() && !html.isEmpty()) {
            LOG.warn("The Wikidot page {} could not be read as a {}: it is 2024 playtest material, or the site has "
                    + "changed", entry.key(), entry.type().name().toLowerCase(Locale.ROOT));
        }
        return found;
    }

    /** Empty while only the list page has named the entry. */
    private Optional<String> html(CachedEntry entry) {
        JsonNode node = json.readTree(entry.payload());
        return node.has("html") ? Optional.of(node.path("html").asString()) : Optional.empty();
    }
}
