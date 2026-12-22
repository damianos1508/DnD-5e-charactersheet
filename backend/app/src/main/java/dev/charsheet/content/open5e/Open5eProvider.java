package dev.charsheet.content.open5e;

import dev.charsheet.content.Background;
import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.ContentType;
import dev.charsheet.content.Item;
import dev.charsheet.content.Race;
import dev.charsheet.content.SearchHit;
import dev.charsheet.content.Spell;
import dev.charsheet.content.Subclass;
import dev.charsheet.content.cache.ContentCache;
import java.util.List;
import java.util.Optional;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** SRD 5.1 content from Open5e. Answers only from the cache that {@link Open5eMirror} fills. */
@Component
@Order(1)
class Open5eProvider implements ContentProvider {

    static final String ID = "open5e";
    static final String LICENSE_NOTE = "System Reference Document 5.1 by Wizards of the Coast LLC, licensed under "
            + "CC-BY-4.0 (https://creativecommons.org/licenses/by/4.0/), via Open5e (https://open5e.com)";
    private static final int SEARCH_LIMIT = 20;
    private static final int ALL = Integer.MAX_VALUE;

    private final ContentCache cache;

    Open5eProvider(ContentCache cache) {
        this.cache = cache;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Optional<Race> findRace(String name) {
        return cache.find(ID, ContentType.RACE, name)
                .map(entry -> Open5eMapper.race(entry, key -> cache.findByKey(ID, ContentType.RACE, key),
                        cache.search(ID, ContentType.RACE, "", ALL)));
    }

    @Override
    public Optional<ClassDetails> findClass(String name) {
        return cache.find(ID, ContentType.CLASS, name).map(Open5eMapper::classDetails);
    }

    @Override
    public Optional<Subclass> findSubclass(String className, String subclassName) {
        return cache.find(ID, ContentType.SUBCLASS, subclassName)
                .map(Open5eMapper::subclass)
                .filter(subclass -> subclass.className().equalsIgnoreCase(className));
    }

    @Override
    public Optional<Background> findBackground(String name) {
        return cache.find(ID, ContentType.BACKGROUND, name).map(Open5eMapper::background);
    }

    @Override
    public Optional<Spell> findSpell(String name) {
        return cache.find(ID, ContentType.SPELL, name).map(Open5eMapper::spell);
    }

    @Override
    public Optional<Item> findItem(String name) {
        return cache.find(ID, ContentType.ITEM, name).map(Open5eMapper::item);
    }

    @Override
    public List<SearchHit> search(String query, ContentType type) {
        return cache.search(ID, type, query, SEARCH_LIMIT).stream()
                .map(entry -> new SearchHit(type, entry.name(), Open5eMapper.attribution(entry)))
                .toList();
    }

    @Override
    public List<SearchHit> searchSubclasses(String query, String className) {
        return cache.search(ID, ContentType.SUBCLASS, query, ALL).stream()
                .filter(entry -> Open5eMapper.subclass(entry).className().equalsIgnoreCase(className))
                .limit(SEARCH_LIMIT)
                .map(entry -> new SearchHit(ContentType.SUBCLASS, entry.name(), Open5eMapper.attribution(entry)))
                .toList();
    }
}
