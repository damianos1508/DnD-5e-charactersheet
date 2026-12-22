package dev.charsheet.content;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Asks the providers in their {@code @Order} and takes the first answer, so Open5e wins over Wikidot. Search results
 * are merged, and a name found by an earlier provider hides the same name from later ones.
 */
@Primary
@Component
public class CompositeContentProvider implements ContentProvider {

    private final List<ContentProvider> providers;

    public CompositeContentProvider(List<ContentProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    @Override
    public String id() {
        return "composite";
    }

    @Override
    public Optional<Race> findRace(String name) {
        return first(provider -> provider.findRace(name));
    }

    @Override
    public Optional<ClassDetails> findClass(String name) {
        return first(provider -> provider.findClass(name));
    }

    @Override
    public Optional<Subclass> findSubclass(String className, String subclassName) {
        return first(provider -> provider.findSubclass(className, subclassName));
    }

    @Override
    public Optional<Background> findBackground(String name) {
        return first(provider -> provider.findBackground(name));
    }

    @Override
    public Optional<Spell> findSpell(String name) {
        return first(provider -> provider.findSpell(name));
    }

    @Override
    public Optional<Item> findItem(String name) {
        return first(provider -> provider.findItem(name));
    }

    @Override
    public List<SearchHit> search(String query, ContentType type) {
        return merged(provider -> provider.search(query, type));
    }

    @Override
    public List<SearchHit> searchSubclasses(String query, String className) {
        return merged(provider -> provider.searchSubclasses(query, className));
    }

    private List<SearchHit> merged(Function<ContentProvider, List<SearchHit>> search) {
        Map<String, SearchHit> hits = new LinkedHashMap<>();
        for (ContentProvider provider : providers) {
            for (SearchHit hit : search.apply(provider)) {
                hits.putIfAbsent(hit.name().toLowerCase(Locale.ROOT), hit);
            }
        }
        return List.copyOf(hits.values());
    }

    private <T> Optional<T> first(Function<ContentProvider, Optional<T>> lookup) {
        return providers.stream().map(lookup).flatMap(Optional::stream).findFirst();
    }
}
