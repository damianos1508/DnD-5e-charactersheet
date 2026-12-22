package dev.charsheet.content;

import java.util.List;
import java.util.Optional;

/** A source of game content. The rest of the app only knows this port, see ADR 1. Names match case-insensitively. */
public interface ContentProvider {

    String id();

    Optional<Race> findRace(String name);

    Optional<ClassDetails> findClass(String name);

    Optional<Subclass> findSubclass(String className, String subclassName);

    Optional<Background> findBackground(String name);

    Optional<Spell> findSpell(String name);

    Optional<Item> findItem(String name);

    /** Entries whose name contains the query, names starting with it first. */
    List<SearchHit> search(String query, ContentType type);

    /** Like {@link #search}, but only the subclasses of the class with that name. */
    List<SearchHit> searchSubclasses(String query, String className);
}
