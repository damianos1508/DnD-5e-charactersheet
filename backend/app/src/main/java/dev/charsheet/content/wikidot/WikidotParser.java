package dev.charsheet.content.wikidot;

import static java.util.stream.Collectors.joining;

import dev.charsheet.content.Attribution;
import dev.charsheet.content.Background;
import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.Feature;
import dev.charsheet.content.Race;
import dev.charsheet.content.Spell;
import dev.charsheet.content.Subclass;
import dev.charsheet.content.Trait;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.CharacterClass;
import dev.charsheet.rules.CharacterClass.Progression;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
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
    private static final String ABILITY = "(Strength|Dexterity|Constitution|Intelligence|Wisdom|Charisma)";
    private static final Pattern SPEED = Pattern.compile("walking speed is (\\d+) feet");
    // "either your Dexterity or your Intelligence score increases by 1" is a choice, not a fixed increase.
    private static final Pattern INCREASE =
            Pattern.compile("(?<!or your )(?<!or )" + ABILITY + " score increases by (\\d)");
    private static final int MAX_TRAIT_WORDS = 6;
    private static final Pattern UA_PATH = Pattern.compile("-ua(-|$)");
    private static final Pattern ABILITY_NAME = Pattern.compile(ABILITY);
    private static final Pattern SPELLCASTING = Pattern.compile(ABILITY + " is your spellcasting ability");
    private static final Pattern HIT_DIE = Pattern.compile("Hit Dice: 1d(\\d+)");
    private static final Pattern MULTICLASS = Pattern.compile("[^.]*in order to multiclass");
    private static final Pattern FEATURE_LEVEL =
            Pattern.compile("\\b(?:at|reach|reaching) (\\d{1,2})(?:st|nd|rd|th) level", Pattern.CASE_INSENSITIVE);
    private static final Pattern TABLE_LEVEL = Pattern.compile("(\\d{1,2})(?:st|nd|rd|th)");

    /** The class pages the home page links to. The SRD ones come from Open5e, here they lead to their subclasses. */
    // shortcut: a fixed list, as the home page does not mark its classes; a class the site adds needs an entry.
    // Left out: sidekicks, and the Ambuscade Ranger with its 2d6 hit dice per level, as the rules know one die.
    static final Set<String> CLASSES = Set.of("artificer", "barbarian", "bard", "blood-hunter", "cleric", "druid",
            "fighter", "monk", "mystic", "paladin", "ranger", "ranger-no-spells", "ranger-revised", "rogue",
            "rune-scribe", "sorcerer", "warlock", "wizard");
    /** Pages under a class that are no subclass of their own: option lists, and the SRD subclasses Open5e has. */
    private static final Set<String> NOT_SUBCLASSES = Set.of("artificer:infusions", "blood-hunter:blood-curse",
            "blood-hunter:mutagens", "warlock:eldritch-invocations",
            "barbarian:berserker", "bard:lore", "cleric:life", "druid:land", "fighter:champion", "monk:open-hand",
            "paladin:devotion", "ranger:hunter", "rogue:thief", "sorcerer:draconic-bloodline", "warlock:fiend",
            "wizard:evocation");
    // shortcut: recognises the 2024 playtest by words in its source line; extend it if a playtest page gets in.
    private static final Pattern PLAYTEST =
            Pattern.compile("one d&d|playtest|\\b202[2-4]\\b", Pattern.CASE_INSENSITIVE);

    private WikidotParser() {
    }

    /** The links of a list page to the pages wanted, such as those starting with "spell:", once each. */
    static List<Link> links(String html, Predicate<String> wanted) {
        Map<String, Link> links = new LinkedHashMap<>();
        for (Element a : Jsoup.parseBodyFragment(html).select("a[href]")) {
            String path = a.attr("href").replaceFirst("^(https?://[^/]+)?/", "");
            // shortcut: skips variants that are a section of another page, such as the Gladiator; read them when asked.
            if (wanted.test(path) && !path.contains("#") && !a.text().isBlank()) {
                String name = a.text().strip();
                boolean unmarked = UA_PATH.matcher(path).find() && !name.contains("(UA)");
                links.putIfAbsent(path, new Link(path, unmarked ? name + " (UA)" : name));
            }
        }
        return List.copyOf(links.values());
    }

    /** A page under a class, such as "warlock:hexblade", that describes a subclass. */
    static boolean isSubclass(String path) {
        int colon = path.indexOf(':');
        return colon > 0 && CLASSES.contains(path.substring(0, colon)) && !NOT_SUBCLASSES.contains(path);
    }

    /**
     * Empty if the page holds no class the rules can use, such as a sidekick without a hit die, or belongs to the
     * 2024 playtest. Levels and spell slots come from the class table.
     */
    static Optional<ClassDetails> characterClass(CachedEntry entry, String html) {
        Element page = body(html);
        String text = page.text();
        String source = sourceLine(page.select("p")).orElse("");
        Matcher hitDie = HIT_DIE.matcher(text);
        Optional<Element> table = page.select("table").stream()
                .filter(candidate -> header(candidate).contains("Features")).findFirst();
        Optional<Element> proficiencies =
                page.select("p:has(strong:containsOwn(Saving Throws))").stream().findFirst();
        if (!hitDie.find() || table.isEmpty() || proficiencies.isEmpty() || PLAYTEST.matcher(source).find()) {
            return Optional.empty();
        }
        List<String> header = header(table.get());
        List<List<String>> rows = table.get().select("tr").stream().map(row -> row.select("th, td").eachText())
                .filter(cells -> cells.size() == header.size() && TABLE_LEVEL.matcher(cells.getFirst()).matches())
                .toList();
        Map<String, List<Integer>> levels = new LinkedHashMap<>();
        for (List<String> row : rows) {
            Matcher level = TABLE_LEVEL.matcher(row.getFirst());
            level.matches();
            for (String feature : row.get(header.indexOf("Features")).split(",")) {
                levels.computeIfAbsent(feature.strip(), name -> new ArrayList<>())
                        .add(Integer.parseInt(level.group(1)));
            }
        }
        Optional<Ability> castingAbility =
                SPELLCASTING.matcher(text).results().findFirst().map(match -> ability(match.group(1)));
        Progression progression = castingAbility.isEmpty() ? Progression.NONE : progression(header, rows);
        Map<String, String> labelled = labelled(proficiencies.get());
        String equipment = page.select("h5").stream().filter(heading -> heading.text().equals("Equipment"))
                .findFirst().map(heading -> section(heading, "h1, h3, h5")).orElse("");
        try {
            var characterClass = new CharacterClass(entry.name(), Integer.parseInt(hitDie.group(1)),
                    progression == Progression.NONE ? Optional.empty() : castingAbility, progression,
                    multiclassRequirement(text));
            return Optional.of(new ClassDetails(characterClass,
                    abilities(labelled.getOrDefault("Saving Throws", "")),
                    String.join("\n", labelled.entrySet().stream()
                            .map(field -> field.getKey() + ": " + field.getValue()).toList()),
                    equipment, features(page, levels), attribution(entry, source)));
        } catch (IllegalArgumentException e) {
            return Optional.empty(); // a hit die the rules do not know
        }
    }

    /** Empty if the page holds no features or belongs to the 2024 playtest. */
    static Optional<Subclass> subclass(CachedEntry entry, String html, String className) {
        Element page = body(html);
        String source = sourceLine(page.select("p")).orElse("");
        List<Feature> features = features(page, Map.of());
        if (features.isEmpty() || PLAYTEST.matcher(source).find()) {
            return Optional.empty();
        }
        // A subclass that grants spellcasting, such as the Eldritch Knight, has it as a feature of its own.
        Optional<Ability> spellcasting = features.stream().filter(feature -> feature.name().equals("Spellcasting"))
                .map(feature -> SPELLCASTING.matcher(feature.description())).filter(Matcher::find)
                .map(match -> ability(match.group(1))).findFirst();
        return Optional.of(new Subclass(entry.name(), className, features, spellcasting, attribution(entry, source)));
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
                increases.merge(ability(increase.group(1)), Integer.parseInt(increase.group(2)), Integer::sum);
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

    /**
     * The h3 sections of a class or subclass page, or its h2 sections if it has no h3. A feature gets its levels from
     * the class table or from its text; one with neither, such as an expanded spell list, comes with the first.
     */
    private static List<Feature> features(Element page, Map<String, List<Integer>> tableLevels) {
        String heading = page.select("h3").isEmpty() ? "h2" : "h3";
        List<Feature> features = new ArrayList<>();
        for (Element title : page.select(heading)) {
            String description = section(title, "h1, h2, h3");
            Matcher level = FEATURE_LEVEL.matcher(description);
            List<Integer> levels = tableLevels.getOrDefault(title.text(),
                    level.find() ? List.of(Integer.parseInt(level.group(1))) : List.of());
            features.add(new Feature(title.text(), description, levels));
        }
        List<Integer> first = features.stream().flatMap(feature -> feature.levels().stream())
                .min(Integer::compare).map(List::of).orElse(List.of());
        return features.stream()
                .map(feature -> feature.levels().isEmpty()
                        ? new Feature(feature.name(), feature.description(), first) : feature)
                .toList();
    }

    /** The text after a heading up to the next one of those given. */
    private static String section(Element heading, String until) {
        List<String> texts = new ArrayList<>();
        for (Element block = heading.nextElementSibling(); block != null && !block.is(until);
                block = block.nextElementSibling()) {
            texts.add(text(block));
        }
        return String.join("\n\n", texts);
    }

    /** The column names of a class table: its first row that names the levels. */
    private static List<String> header(Element table) {
        return table.select("tr").stream().map(row -> row.select("th, td").eachText())
                .filter(cells -> cells.contains("Level")).findFirst().orElse(List.of());
    }

    /** From the spell slot columns of the class table: up to 9th level full, up to 5th half, and so on. */
    private static Progression progression(List<String> header, List<List<String>> rows) {
        if (header.contains("Slot Level")) {
            return Progression.PACT;
        }
        int firstSlot = header.indexOf("1st");
        long slotLevels = header.stream().filter(cell -> cell.matches("[1-9](st|nd|rd|th)")).count();
        boolean fromLevelOne = firstSlot >= 0 && !rows.isEmpty() && rows.getFirst().get(firstSlot).matches("\\d+");
        return switch ((int) slotLevels) {
            case 9 -> Progression.FULL;
            case 5 -> fromLevelOne ? Progression.HALF_ROUNDED_UP : Progression.HALF;
            case 4 -> Progression.THIRD;
            default -> Progression.NONE;
        };
    }

    /**
     * "an Intelligence score of 13 or higher and a Strength or Dexterity score of 13 or higher" as the sets of
     * abilities that would each do: Intelligence and Strength, or Intelligence and Dexterity.
     */
    private static List<Set<Ability>> multiclassRequirement(String text) {
        Matcher sentence = MULTICLASS.matcher(text);
        if (!sentence.find()) {
            return List.of();
        }
        List<Set<Ability>> options = List.of(EnumSet.noneOf(Ability.class));
        for (String part : sentence.group().split(" and ")) {
            List<Ability> alternatives = abilities(part);
            if (!alternatives.isEmpty()) {
                options = options.stream().flatMap(chosen -> alternatives.stream().map(ability -> {
                    Set<Ability> option = EnumSet.of(ability);
                    option.addAll(chosen);
                    return option;
                })).toList();
            }
        }
        return options.getFirst().isEmpty() ? List.of() : options;
    }

    private static List<Ability> abilities(String text) {
        return ABILITY_NAME.matcher(text).results().map(match -> ability(match.group())).distinct().toList();
    }

    private static Ability ability(String name) {
        return Ability.valueOf(name.toUpperCase(Locale.ROOT));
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
