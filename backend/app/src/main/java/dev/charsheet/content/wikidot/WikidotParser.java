package dev.charsheet.content.wikidot;

import dev.charsheet.content.Attribution;
import dev.charsheet.content.Spell;
import dev.charsheet.content.cache.CachedEntry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/** Turns Wikidot pages into domain objects. The site has no API, so this reads its HTML (ADR 15). */
final class WikidotParser {

    /** A link of a list page: the page it leads to, such as "spell:hex", and its text. */
    record Link(String path, String name) {
    }

    static final String LICENSE_NOTE = "via dnd5e.wikidot.com, not openly licensed: for private use only";

    private static final Pattern LEVEL = Pattern.compile("^(\\d)(?:st|nd|rd|th)-level (\\w+)");
    private static final Pattern CANTRIP = Pattern.compile("^(\\w+) cantrip");
    // shortcut: recognises the 2024 playtest by words in its source line; extend it if a playtest page gets in.
    private static final Pattern PLAYTEST =
            Pattern.compile("one d&d|playtest|\\b202[2-4]\\b", Pattern.CASE_INSENSITIVE);

    private WikidotParser() {
    }

    /** The links of a list page that lead to pages starting with the prefix, such as "spell:", once each. */
    static List<Link> links(String html, String prefix) {
        Map<String, Link> links = new LinkedHashMap<>();
        for (Element a : Jsoup.parseBodyFragment(html).select("a[href]")) {
            String path = a.attr("href").replaceFirst("^(https?://[^/]+)?/", "");
            if (path.startsWith(prefix) && !a.text().isBlank()) {
                links.putIfAbsent(path, new Link(path, a.text().strip()));
            }
        }
        return List.copyOf(links.values());
    }

    /** Empty if the page holds no spell or belongs to the 2024 playtest. */
    static Optional<Spell> spell(CachedEntry entry, String html) {
        Element page = Jsoup.parseBodyFragment(html).body();
        String source = source(page);
        Optional<Element> kind = page.children().stream().filter(WikidotParser::onlyEmphasis).findFirst();
        Optional<Element> fields = page.select("p:has(strong:containsOwn(Casting Time))").stream().findFirst();
        if (kind.isEmpty() || fields.isEmpty() || PLAYTEST.matcher(source).find()) {
            return Optional.empty();
        }
        String kindText = kind.get().text();
        Matcher leveled = LEVEL.matcher(kindText);
        Matcher cantrip = CANTRIP.matcher(kindText);
        int level;
        String school;
        if (leveled.find()) {
            level = Integer.parseInt(leveled.group(1));
            school = leveled.group(2);
        } else if (cantrip.find()) {
            level = 0;
            school = cantrip.group(1);
        } else {
            return Optional.empty();
        }

        Map<String, String> values = labelled(fields.get());
        List<String> description = new ArrayList<>();
        String higherLevels = "";
        List<String> classes = List.of();
        for (Element block : page.children()) {
            boolean beforeText = block.elementSiblingIndex() <= fields.get().elementSiblingIndex();
            if (beforeText || block.hasClass("content-separator")) {
                continue;
            }
            String text = block.is("ul, ol, table")
                    ? String.join("\n", block.select("li, tr").eachText()) : block.text();
            if (text.startsWith("At Higher Levels.")) {
                higherLevels = text.substring("At Higher Levels.".length()).strip();
            } else if (text.startsWith("Spell Lists.")) {
                classes = block.select("a").eachText();
            } else if (!text.isBlank()) {
                description.add(text);
            }
        }
        String duration = values.getOrDefault("Duration", "");
        return Optional.of(new Spell(entry.name(), level, capitalized(school), classes,
                values.getOrDefault("Casting Time", ""), values.getOrDefault("Range", ""),
                values.getOrDefault("Components", ""), duration, duration.startsWith("Concentration"),
                kindText.contains("ritual"), String.join("\n\n", description), higherLevels,
                attribution(entry, source)));
    }

    /** The book a page names as its source, with the note that the text is not openly licensed. */
    static Attribution attribution(CachedEntry entry, String book) {
        return new Attribution(entry.source(), book.isEmpty() ? LICENSE_NOTE : book + ", " + LICENSE_NOTE,
                entry.fetchedAt());
    }

    private static String source(Element page) {
        return page.select("p").stream().map(Element::text).filter(text -> text.startsWith("Source:"))
                .map(text -> text.substring("Source:".length()).strip()).findFirst().orElse("");
    }

    private static boolean onlyEmphasis(Element block) {
        return block.is("p") && block.children().size() == 1 && block.child(0).is("em")
                && block.text().equals(block.child(0).text());
    }

    /** "<strong>Range:</strong> 90 feet<br>…" as label and value. */
    private static Map<String, String> labelled(Element paragraph) {
        Map<String, String> values = new LinkedHashMap<>();
        String label = null;
        StringBuilder value = new StringBuilder();
        for (Node node : paragraph.childNodes()) {
            if (node instanceof Element element && element.is("strong")) {
                if (label != null) {
                    values.put(label, value.toString().strip());
                }
                label = element.text().replace(":", "").strip();
                value.setLength(0);
            } else if (node instanceof Element element) {
                value.append(element.text());
            } else if (node instanceof TextNode text) {
                value.append(text.text());
            }
        }
        if (label != null) {
            values.put(label, value.toString().strip());
        }
        return values;
    }

    private static String capitalized(String word) {
        return word.isEmpty() ? word : word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }
}
