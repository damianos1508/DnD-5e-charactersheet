package dev.charsheet.content.open5e;

import static dev.charsheet.rules.Ability.CHARISMA;
import static dev.charsheet.rules.Ability.DEXTERITY;
import static dev.charsheet.rules.Ability.INTELLIGENCE;
import static dev.charsheet.rules.Ability.STRENGTH;
import static dev.charsheet.rules.Ability.WISDOM;
import static dev.charsheet.rules.CharacterClass.Progression.FULL;
import static dev.charsheet.rules.CharacterClass.Progression.HALF;
import static dev.charsheet.rules.CharacterClass.Progression.NONE;
import static dev.charsheet.rules.CharacterClass.Progression.PACT;
import static java.util.Map.entry;

import dev.charsheet.content.Attribution;
import dev.charsheet.content.Background;
import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentType;
import dev.charsheet.content.Feature;
import dev.charsheet.content.Item;
import dev.charsheet.content.Race;
import dev.charsheet.content.Spell;
import dev.charsheet.content.Subclass;
import dev.charsheet.content.Trait;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.Armor;
import dev.charsheet.rules.CharacterClass;
import dev.charsheet.rules.CharacterClass.Progression;
import dev.charsheet.rules.Source;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Turns cached Open5e JSON into domain objects. */
final class Open5eMapper {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final String ABILITY = "(Strength|Dexterity|Constitution|Intelligence|Wisdom|Charisma)";
    private static final Pattern ABILITY_INCREASE = Pattern.compile(ABILITY + " score increases by (\\d+)");
    private static final Pattern ALL_ABILITIES_INCREASE = Pattern.compile("ability scores each increase by (\\d+)");
    private static final Pattern SPEED = Pattern.compile("walking speed is (\\d+) feet");
    private static final Pattern SPELLCASTING_ABILITY = Pattern.compile(ABILITY + " is your spellcasting ability");

    /** Open5e has no fields for these, so they come from the Player's Handbook, see ADR 8. */
    private record ClassSupplement(Progression progression, List<Set<Ability>> multiclassRequirement) {
    }

    private static final Map<String, ClassSupplement> CLASS_SUPPLEMENTS = Map.ofEntries(
            entry("Barbarian", new ClassSupplement(NONE, List.of(Set.of(STRENGTH)))),
            entry("Bard", new ClassSupplement(FULL, List.of(Set.of(CHARISMA)))),
            entry("Cleric", new ClassSupplement(FULL, List.of(Set.of(WISDOM)))),
            entry("Druid", new ClassSupplement(FULL, List.of(Set.of(WISDOM)))),
            entry("Fighter", new ClassSupplement(NONE, List.of(Set.of(STRENGTH), Set.of(DEXTERITY)))),
            entry("Monk", new ClassSupplement(NONE, List.of(Set.of(DEXTERITY, WISDOM)))),
            entry("Paladin", new ClassSupplement(HALF, List.of(Set.of(STRENGTH, CHARISMA)))),
            entry("Ranger", new ClassSupplement(HALF, List.of(Set.of(DEXTERITY, WISDOM)))),
            entry("Rogue", new ClassSupplement(NONE, List.of(Set.of(DEXTERITY)))),
            entry("Sorcerer", new ClassSupplement(FULL, List.of(Set.of(CHARISMA)))),
            entry("Warlock", new ClassSupplement(PACT, List.of(Set.of(CHARISMA)))),
            entry("Wizard", new ClassSupplement(FULL, List.of(Set.of(INTELLIGENCE)))));

    private Open5eMapper() {
    }

    /** The type an entry is stored as. Open5e lists subclasses among the classes. */
    static ContentType classType(JsonNode entry) {
        return entry.path("subclass_of").isNull() ? ContentType.CLASS : ContentType.SUBCLASS;
    }

    /** {@code byKey} finds the parent race of a subrace, {@code races} are all cached races to find its subraces. */
    static Race race(CachedEntry entry, Function<String, Optional<CachedEntry>> byKey, List<CachedEntry> races) {
        JsonNode race = json(entry);
        List<JsonNode> chain = new ArrayList<>();
        String parentKey = race.path("subspecies_of").asString("");
        if (!parentKey.isEmpty()) {
            chain.add(json(byKey.apply(parentKey).orElseThrow(() -> new IllegalStateException(
                    "Open5e race " + entry.name() + " refers to unknown parent " + parentKey))));
        }
        chain.add(race);

        int speed = 0;
        Map<Ability, Integer> increases = new EnumMap<>(Ability.class);
        List<Trait> traits = new ArrayList<>();
        for (JsonNode node : chain) {
            for (JsonNode trait : node.path("traits")) {
                String description = trait.path("desc").asString();
                Matcher speedMatch = SPEED.matcher(description);
                if (speedMatch.find()) {
                    speed = Integer.parseInt(speedMatch.group(1));
                }
                if (trait.path("name").asString().equals("Ability Score Increase")) {
                    addIncreases(description, increases);
                }
                traits.add(new Trait(trait.path("name").asString(), description));
            }
        }
        if (speed == 0) {
            throw new IllegalStateException("Open5e race " + entry.name() + " has no walking speed");
        }
        List<String> subraces = races.stream()
                .filter(other -> json(other).path("subspecies_of").asString("").equals(entry.key()))
                .map(CachedEntry::name)
                .sorted()
                .toList();
        return new Race(entry.name(), speed, increases, traits, subraces, attribution(entry));
    }

    static ClassDetails classDetails(CachedEntry entry) {
        JsonNode node = json(entry);
        ClassSupplement supplement = CLASS_SUPPLEMENTS.get(entry.name());
        if (supplement == null) {
            throw new IllegalStateException("No spellcasting and multiclass data for Open5e class " + entry.name());
        }
        int hitDie = Integer.parseInt(node.path("hit_dice").asString().toUpperCase(Locale.ROOT).replace("D", ""));
        Optional<Ability> spellcastingAbility = supplement.progression() == NONE
                ? Optional.empty()
                : stream(node.path("features"))
                        .map(feature -> SPELLCASTING_ABILITY.matcher(feature.path("desc").asString()))
                        .filter(Matcher::find)
                        .map(match -> ability(match.group(1)))
                        .findFirst();
        var characterClass = new CharacterClass(entry.name(), hitDie, spellcastingAbility,
                supplement.progression(), supplement.multiclassRequirement());
        List<Ability> savingThrows = stream(node.path("saving_throws"))
                .map(save -> ability(save.path("name").asString()))
                .toList();
        return new ClassDetails(characterClass, savingThrows, text(node, "PROFICIENCIES"),
                text(node, "STARTING_EQUIPMENT"), features(node), attribution(entry));
    }

    static Subclass subclass(CachedEntry entry) {
        JsonNode node = json(entry);
        return new Subclass(entry.name(), node.path("subclass_of").path("name").asString(), features(node),
                Optional.empty(), attribution(entry));
    }

    static Background background(CachedEntry entry) {
        JsonNode node = json(entry);
        List<Trait> benefits = stream(node.path("benefits"))
                .map(benefit -> new Trait(benefit.path("name").asString(), benefit.path("desc").asString()))
                .toList();
        return new Background(entry.name(), node.path("desc").asString(), benefits, attribution(entry));
    }

    static Spell spell(CachedEntry entry) {
        JsonNode node = json(entry);
        List<String> components = new ArrayList<>();
        if (node.path("verbal").asBoolean()) {
            components.add("V");
        }
        if (node.path("somatic").asBoolean()) {
            components.add("S");
        }
        if (node.path("material").asBoolean()) {
            String material = node.path("material_specified").asString("");
            components.add(material.isEmpty() ? "M" : "M (" + material + ")");
        }
        List<String> classes = stream(node.path("classes")).map(c -> c.path("name").asString()).toList();
        boolean concentration = node.path("concentration").asBoolean();
        String duration = node.path("duration").asString();
        return new Spell(entry.name(), node.path("level").asInt(), node.path("school").path("name").asString(),
                classes, castingTime(node), node.path("range_text").asString(),
                String.join(", ", components), concentration ? "Concentration, up to " + duration : duration,
                concentration, node.path("ritual").asBoolean(),
                node.path("desc").asString(), node.path("higher_level").asString(""), attribution(entry));
    }

    /** Open5e writes "bonus-action" and "10minutes"; the books and Wikidot "1 bonus action" and "10 minutes". */
    private static String castingTime(JsonNode node) {
        String time = node.path("casting_time").asString().replace('-', ' ').replaceFirst("(?<=\\d)(?=[a-z])", " ");
        String condition = node.path("reaction_condition").asString("");
        return (time.matches("\\d.*") ? "" : "1 ") + time + (condition.isEmpty() ? "" : ", " + condition);
    }

    static Item item(CachedEntry entry) {
        JsonNode node = json(entry);
        if (!node.path("weight_unit").asString().equals("lb")) {
            throw new IllegalStateException("Open5e item " + entry.name() + " is not weighed in pounds");
        }
        Optional<Armor> armor = Optional.of(node.path("armor"))
                .filter(JsonNode::isObject)
                .map(a -> new Armor(new Source(Source.Type.ITEM, entry.name()),
                        Armor.Category.valueOf(a.path("category").asString().toUpperCase(Locale.ROOT)),
                        a.path("ac_base").asInt(), a.path("strength_score_required").asInt(0),
                        a.path("grants_stealth_disadvantage").asBoolean()));
        Optional<Item.Weapon> weapon = Optional.of(node.path("weapon"))
                .filter(JsonNode::isObject)
                .map(w -> new Item.Weapon(w.path("damage_dice").asString(),
                        w.path("damage_type").path("name").asString(), w.path("is_martial").asBoolean(),
                        stream(w.path("properties")).map(Open5eMapper::weaponProperty).toList()));
        return new Item(entry.name(), node.path("category").path("key").asString(),
                new BigDecimal(node.path("weight").asString()), new BigDecimal(node.path("cost").asString()),
                node.path("desc").asString(), armor, weapon, attribution(entry));
    }

    private static String weaponProperty(JsonNode property) {
        String name = property.path("property").path("name").asString();
        String detail = property.path("detail").asString("");
        return detail.isEmpty() ? name : name + " (" + detail + ")";
    }

    private static void addIncreases(String description, Map<Ability, Integer> increases) {
        Matcher all = ALL_ABILITIES_INCREASE.matcher(description);
        if (all.find()) {
            for (Ability ability : Ability.values()) {
                increases.merge(ability, Integer.parseInt(all.group(1)), Integer::sum);
            }
        }
        Matcher single = ABILITY_INCREASE.matcher(description);
        while (single.find()) {
            increases.merge(ability(single.group(1)), Integer.parseInt(single.group(2)), Integer::sum);
        }
    }

    /** The text of a feature without a level, such as the starting equipment; empty if there is none. */
    private static String text(JsonNode node, String featureType) {
        return stream(node.path("features"))
                .filter(feature -> feature.path("feature_type").asString("").equals(featureType))
                .map(feature -> feature.path("desc").asString(""))
                .findFirst()
                .orElse("");
    }

    /** Features gained at a level. Table columns such as "Spell Slots" are left out, the engine computes them. */
    private static List<Feature> features(JsonNode node) {
        return stream(node.path("features"))
                .filter(feature -> !feature.path("gained_at").isEmpty())
                .map(feature -> new Feature(feature.path("name").asString(), feature.path("desc").asString(),
                        stream(feature.path("gained_at")).map(gained -> gained.path("level").asInt()).sorted()
                                .toList()))
                .sorted((a, b) -> Integer.compare(a.levels().getFirst(), b.levels().getFirst()))
                .toList();
    }

    private static Ability ability(String name) {
        return Ability.valueOf(name.toUpperCase(Locale.ROOT));
    }

    static Attribution attribution(CachedEntry entry) {
        return new Attribution(entry.source(), entry.licenseNote(), entry.fetchedAt());
    }

    private static JsonNode json(CachedEntry entry) {
        return JSON.readTree(entry.payload());
    }

    private static Stream<JsonNode> stream(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false);
    }
}
