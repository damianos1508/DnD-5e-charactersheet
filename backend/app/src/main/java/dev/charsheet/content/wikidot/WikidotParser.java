package dev.charsheet.content.wikidot;

import static java.util.stream.Collectors.joining;

import dev.charsheet.content.Attribution;
import dev.charsheet.content.Background;
import dev.charsheet.content.Race;
import dev.charsheet.content.Spell;
import dev.charsheet.content.Trait;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.rules.Ability;
import java.util.ArrayList;
import java.util.EnumMap;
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
    private static final Pattern SPEED = Pattern.compile("walking speed is (\\d+) feet");
    // "either your Dexterity or your Intelligence score increases by 1" is a choice, not a fixed increase.
    private static final Pattern INCREASE = Pattern.compile("(?<!or your )(?<!or )"
            + "(Strength|Dexterity|Constitution|Intelligence|Wisdom|Charisma) score increases by (\\d)");
    private static final int MAX_TRAIT_WORDS = 6;
    private static final Pattern UA_PATH = Pattern.compile("-ua(-|$)");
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
            // shortcut: skips variants that are a section of another page, such as the Gladiator; read them when asked.
            if (path.startsWith(prefix) && !path.contains("#") && !a.text().isBlank()) {
                String name = a.text().strip();
                boolean unmarked = UA_PATH.matcher(path).find() && !name.contains("(UA)");
                links.putIfAbsent(path, new Link(path, unmarked ? name + " (UA)" : name));
            }
        }
        return List.copyOf(links.values());
    }

    /** Empty if the page holds no spell or belongs to the 2024 playtest. */
    static Optional<Spell> spell(CachedEntry entry, String html) {
        Element page = body(html);
        String source = sourceLine(page.children()).orElse("");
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
            String text = text(block);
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

    /** The book versions on a race page, such as Volo's Guide and Monsters of the Multiverse; empty if it has one. */
    static List<String> versions(String html) {
        List<String> headings = Jsoup.parseBodyFragment(html).select("h1").eachText();
        return headings.size() > 1 ? headings : List.of();
    }

    static String versionName(String race, String version) {
        return race + " (" + version + ")";
    }

    /**
     * The race in the version named or, with none named, in the first version, listing all versions as subraces.
     * Empty if the page holds no race or belongs to the 2024 playtest.
     */
    // shortcut: subraces on the page, such as the Aasimar's, end up among its traits; separate them when needed.
    static Optional<Race> race(CachedEntry entry, String html, String version) {
        List<String> versions = versions(html);
        String chosen = version.isEmpty() && !versions.isEmpty() ? versions.getFirst() : version;
        List<Element> blocks = new ArrayList<>();
        String heading = "";
        for (Element block : body(html).children()) {
            if (block.is("h1")) {
                heading = block.text();
            } else if (chosen.isEmpty() || heading.equals(chosen)) {
                blocks.add(block);
            }
        }
        String source = sourceLine(blocks).orElse(chosen);
        List<Trait> traits = new ArrayList<>();
        for (Element block : blocks) {
            if (block.is("table") && !traits.isEmpty()) {
                Trait last = traits.removeLast();
                traits.add(new Trait(last.name(), last.description() + "\n" + text(block)));
            }
            for (Element item : block.is("ul") ? block.children() : List.of(block)) {
                Element label = item.children().first();
                // A trait starts with its bold name; a bold introduction is too long to be one.
                if (item.is("li, p") && label != null && label.is("strong") && label.text().endsWith(".")
                        && label.text().split(" ").length <= MAX_TRAIT_WORDS && item.text().startsWith(label.text())) {
                    traits.add(new Trait(label.text().substring(0, label.text().length() - 1),
                            item.text().substring(label.text().length()).strip()));
                }
            }
        }
        Matcher speed = SPEED.matcher(traits.stream().map(Trait::description).collect(joining("\n")));
        if (!speed.find() || PLAYTEST.matcher(source).find()) {
            return Optional.empty();
        }
        Map<Ability, Integer> increases = new EnumMap<>(Ability.class);
        traits.stream().filter(trait -> trait.name().equals("Ability Score Increase")).forEach(trait -> {
            Matcher increase = INCREASE.matcher(trait.description());
            while (increase.find()) {
                increases.merge(Ability.valueOf(increase.group(1).toUpperCase(Locale.ROOT)),
                        Integer.parseInt(increase.group(2)), Integer::sum);
            }
        });
        List<String> subraces = version.isEmpty()
                ? versions.stream().map(other -> versionName(entry.name(), other)).toList()
                : List.of();
        return Optional.of(new Race(entry.name(), Integer.parseInt(speed.group(1)), increases, traits, subraces,
                attribution(entry, source)));
    }

    /** Empty if the page holds no background or belongs to the 2024 playtest. */
    static Optional<Background> background(CachedEntry entry, String html) {
        Element page = body(html);
        String source = sourceLine(page.children()).orElse("");
        Optional<Element> fields = page.select("p:has(strong:containsOwn(Skill Proficiencies))").stream().findFirst();
        if (fields.isEmpty() || PLAYTEST.matcher(source).find()) {
            return Optional.empty();
        }
        List<String> description = new ArrayList<>();
        List<Trait> benefits = new ArrayList<>();
        labelled(fields.get()).forEach((name, value) -> benefits.add(new Trait(name, value)));
        Map<String, List<String>> features = new LinkedHashMap<>();
        String section = "";
        String feature = "";
        for (Element block : page.children()) {
            if (block.is("h1")) {
                section = block.text();
                feature = "";
            } else if (block.is("h2, h3") && section.equals("Features")) {
                feature = block.text();
                features.put(feature, new ArrayList<>());
            } else if (!feature.isEmpty()) {
                features.get(feature).add(text(block));
            } else if (section.isEmpty() && block.is("p") && !block.equals(fields.get())
                    && !block.text().startsWith("Source:")) {
                description.add(block.text());
            }
        }
        features.forEach((name, texts) -> benefits.add(new Trait(name, String.join("\n\n", texts))));
        return Optional.of(new Background(entry.name(), String.join("\n\n", description), benefits,
                attribution(entry, source)));
    }

    /** The book a page names as its source, with the note that the text is not openly licensed. */
    static Attribution attribution(CachedEntry entry, String book) {
        return new Attribution(entry.source(), book.isEmpty() ? LICENSE_NOTE : book + ", " + LICENSE_NOTE,
                entry.fetchedAt());
    }

    /** The page without the tooltips the site hides in it, such as the value and weight of an item. */
    private static Element body(String html) {
        Element body = Jsoup.parseBodyFragment(html).body();
        body.select("span.hover > span").remove();
        return body;
    }

    private static Optional<String> sourceLine(List<Element> blocks) {
        return blocks.stream().filter(block -> block.is("p")).map(Element::text)
                .filter(text -> text.startsWith("Source:"))
                .map(text -> text.substring("Source:".length()).strip()).findFirst();
    }

    /** A block as text, lists and tables row by row. */
    private static String text(Element block) {
        return block.is("ul, ol, table") ? String.join("\n", block.select("li, tr").eachText()) : block.text();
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
