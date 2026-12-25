package dev.charsheet.character;

import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.Item;
import dev.charsheet.content.Race;
import dev.charsheet.content.Subclass;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.Armor;
import dev.charsheet.rules.ArmorClassFormula;
import dev.charsheet.rules.CharacterBuild;
import dev.charsheet.rules.CharacterClass;
import dev.charsheet.rules.DerivedValue;
import dev.charsheet.rules.ClassLevel;
import dev.charsheet.rules.InventoryItem;
import dev.charsheet.rules.Modifier;
import dev.charsheet.rules.Operation;
import dev.charsheet.rules.RulesEngine;
import dev.charsheet.rules.Skill;
import dev.charsheet.rules.Source;
import dev.charsheet.rules.Stat;
import dev.charsheet.rules.Target;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/** Turns a character document into a {@link CharacterBuild}, resolving content by name, and runs the engine. */
@Service
public class SheetCalculator {

    private static final int MAX_ATTUNED = 3;
    private static final int SHIELD_BONUS = 2;
    private static final int MAX_SCORE = 30;
    private static final int DEATH_SAVES = 3;
    /** Every line may ask the database, and guests may calculate too: far more than a character needs (ADR 16). */
    private static final int MAX_INVENTORY_LINES = 200;
    private static final int MAX_CLASSES = 20;
    private static final Source CHOSEN_INCREASE = new Source(Source.Type.MANUAL, "Ability score increase");
    private static final Source TICKED = new Source(Source.Type.MANUAL, "Proficiency");
    private static final String UNNAMED_MODIFIER = "Manual modifier";

    private final ContentProvider content;

    public SheetCalculator(ContentProvider content) {
        this.content = content;
    }

    /** @throws IncompleteCharacterException listing everything that is missing or wrong */
    public Sheet calculate(CharacterDocument document) {
        List<String> problems = new ArrayList<>();
        if (document.inventory().size() > MAX_INVENTORY_LINES) {
            problems.add("The inventory takes at most " + MAX_INVENTORY_LINES + " lines");
        }
        if (document.classes().size() > MAX_CLASSES) {
            problems.add("A character has at most " + MAX_CLASSES + " classes");
        }
        if (!problems.isEmpty()) {
            throw new IncompleteCharacterException(problems);
        }
        List<String> warnings = new ArrayList<>();
        List<Modifier> modifiers = new ArrayList<>();

        if (document.abilityScores().size() != Ability.values().length) {
            problems.add("Enter all six ability scores");
        }
        notNegative("Experience points", document.experiencePoints(), problems);
        notNegative("Current hit points", document.currentHitPoints(), problems);
        notNegative("Temporary hit points", document.temporaryHitPoints(), problems);
        if (Math.min(document.deathSaveSuccesses(), document.deathSaveFailures()) < 0
                || Math.max(document.deathSaveSuccesses(), document.deathSaveFailures()) > DEATH_SAVES) {
            problems.add("Death saves are 0 to " + DEATH_SAVES + " each");
        }
        Optional<Race> race = resolve(document.race(), "race", content::findRace, problems);
        race.ifPresent(r -> {
            modifiers.addAll(raceModifiers(r));
            if (!r.subraces().isEmpty()) {
                warnings.add("Pick a subrace or version of " + r.name() + ": " + String.join(", ", r.subraces()));
            }
            if (!r.chosenIncreases().isEmpty() && document.abilityScoreIncreases().isEmpty()) {
                warnings.add("Enter the ability score increases you choose for " + r.name() + ", under Character: "
                        + r.chosenIncreases());
            }
        });
        if (document.classes().isEmpty()) {
            problems.add("Add a class");
        }
        List<ClassLevel> classLevels = new ArrayList<>();
        Set<String> subclasses = new HashSet<>();
        for (ClassChoice choice : document.classes()) {
            Optional<ClassDetails> details = resolve(choice.characterClass(), "class", content::findClass, problems);
            Optional<Subclass> subclass = details.flatMap(found -> subclass(found, choice.subclass(), warnings));
            details.flatMap(found -> classLevel(found, subclass, choice, problems)).ifPresent(classLevels::add);
            subclass.map(Subclass::name).ifPresent(subclasses::add);
        }
        Map<String, Integer> levels = new LinkedHashMap<>();
        for (ClassLevel classLevel : classLevels) {
            String name = classLevel.characterClass().name();
            if (levels.putIfAbsent(name, classLevel.level()) != null) {
                problems.add(name + " is listed twice, raise its level instead");
            }
        }
        String raceName = race.map(Race::name).orElse("");
        Optional<Armor> armor = FeatureEffects.armorFor(raceName, Optional.ofNullable(document.armor()).flatMap(ref ->
                resolve(ref, "armor", content::findItem, problems).flatMap(item -> armorOf(item, problems))));
        modifiers.addAll(FeatureEffects.modifiers(raceName, levels, subclasses, armor, document.shield()));
        List<ArmorClassFormula> formulas = FeatureEffects.armorClassFormulas(levels, subclasses, document.shield());
        armor.ifPresent(worn -> untrained(document.armor().name().strip(),
                EquipmentProficiency.valueOf(worn.category() + "_ARMOR"), document, warnings));
        if (levels.getOrDefault("Bard", 0) >= 2 && !document.jackOfAllTrades()) {
            warnings.add("Tick Jack of All Trades, under Character: a bard has it from level 2");
        }
        if (document.shield()) {
            untrained("The shield", EquipmentProficiency.SHIELDS, document, warnings);
        }

        document.abilityScoreIncreases().forEach((ability, increase) -> modifiers.add(
                new Modifier(CHOSEN_INCREASE, new Target.AbilityScore(ability), Operation.ADD, increase)));
        document.savingThrowProficiencies().forEach(ability ->
                modifiers.add(new Modifier(TICKED, new Target.SavingThrow(ability), Operation.PROFICIENCY)));
        document.skillProficiencies().forEach(skill ->
                modifiers.add(new Modifier(TICKED, skill, Operation.PROFICIENCY)));
        document.skillExpertise().forEach(skill ->
                modifiers.add(new Modifier(TICKED, skill, Operation.EXPERTISE)));
        for (Skill skill : Skill.values()) {
            if (document.skillExpertise().contains(skill) && !document.skillProficiencies().contains(skill)) {
                String name = skill.name().charAt(0) + skill.name().substring(1).toLowerCase(Locale.ROOT);
                warnings.add("Expertise in " + name.replace('_', ' ') + " needs proficiency in it");
            }
        }
        if (document.shield()) {
            modifiers.add(new Modifier(new Source(Source.Type.ITEM, "Shield"), Stat.ARMOR_CLASS, Operation.ADD,
                    SHIELD_BONUS));
        }
        for (ManualModifier manual : document.modifiers()) {
            String label = manual.source() == null || manual.source().isBlank() ? UNNAMED_MODIFIER : manual.source();
            if (manual.operation() == null) {
                problems.add("Choose an operation for the modifier '" + label + "'");
                continue;
            }
            target(manual.target()).ifPresentOrElse(
                    target -> modifiers.add(new Modifier(new Source(Source.Type.MANUAL, label), target,
                            manual.operation(), manual.value())),
                    () -> problems.add("Unknown modifier target '" + manual.target() + "' of '" + label + "'"));
        }
        for (Attack attack : document.attacks()) {
            if (attack.ability() == null) {
                problems.add(attack.name() == null || attack.name().isBlank()
                        ? "Choose an ability for the attack without a name"
                        : "Choose an ability for the attack " + attack.name());
            }
        }
        List<InventoryItem> inventory = inventory(document, warnings, problems);
        if (!problems.isEmpty()) {
            throw new IncompleteCharacterException(problems);
        }

        CharacterBuild build;
        try {
            build = new CharacterBuild(document.abilityScores(), classLevels, document.jackOfAllTrades(), armor,
                    formulas, modifiers, inventory, document.coins().count());
        } catch (IllegalArgumentException e) {
            throw new IncompleteCharacterException(List.of(e.getMessage()));
        }
        return sheet(new RulesEngine(build), document, classLevels, warnings);
    }

    private Sheet sheet(RulesEngine engine, CharacterDocument document, List<ClassLevel> classLevels,
            List<String> warnings) {
        Map<Ability, Sheet.AbilityValues> abilities = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            Value score = Value.of(engine.derive(new Target.AbilityScore(ability)));
            if (score.total() > MAX_SCORE) {
                warnings.add(Value.title(ability) + " is " + score.total() + ", above the maximum of " + MAX_SCORE);
            }
            abilities.put(ability, new Sheet.AbilityValues(score, engine.abilityModifier(ability),
                    Value.of(engine.derive(new Target.SavingThrow(ability)))));
        }
        Map<Skill, Value> skills = new EnumMap<>(Skill.class);
        for (Skill skill : Skill.values()) {
            skills.put(skill, Value.of(engine.derive(skill)));
        }
        List<Sheet.AttackValues> attacks = document.attacks().stream()
                .map(attack -> new Sheet.AttackValues(attack.name(),
                        Value.of(engine.attackBonus(attack.ability(), attack.proficient())),
                        Value.of(attack.modifierOnDamage() ? engine.damageBonus(attack.ability())
                                : new DerivedValue(List.of())), attack.damage()))
                .toList();
        List<Sheet.Spellcasting> spellcasting = classLevels.stream()
                .map(level -> level.characterClass().spellcastingAbility())
                .flatMap(Optional::stream)
                .distinct()
                .map(ability -> new Sheet.Spellcasting(ability, Value.of(engine.spellSaveDc(ability)),
                        Value.of(engine.spellAttackBonus(ability))))
                .toList();
        engine.unmetMulticlassRequirements().forEach(c ->
                warnings.add("The multiclass requirement of " + c.name() + " is not met"));
        Value hitPointMaximum = Value.of(engine.derive(Stat.HIT_POINT_MAXIMUM));
        if (document.currentHitPoints() > hitPointMaximum.total()) {
            warnings.add("Current hit points are above the maximum of " + hitPointMaximum.total());
        }

        return new Sheet(engine.proficiencyBonus(), abilities, skills, Value.of(engine.passivePerception()),
                Value.of(engine.derive(Stat.ARMOR_CLASS)), Value.of(engine.derive(Stat.INITIATIVE)),
                Value.of(engine.derive(Stat.SPEED)), hitPointMaximum,
                engine.hitDice(), attacks, spellcasting, engine.spellSlots(), engine.pactMagic().orElse(null),
                engine.carryingCapacity(), engine.pushDragLiftLimit(), engine.totalLoad(), List.copyOf(warnings));
    }

    private static void untrained(String worn, EquipmentProficiency needed, CharacterDocument document,
            List<String> warnings) {
        if (!document.equipmentProficiencies().contains(needed)) {
            warnings.add(worn + " needs proficiency with " + needed.label()
                    + ": disadvantage on Strength and Dexterity rolls, no spellcasting");
        }
    }

    private static void notNegative(String label, int value, List<String> problems) {
        if (value < 0) {
            problems.add(label + " cannot be negative");
        }
    }

    private static List<Modifier> raceModifiers(Race race) {
        Source source = new Source(Source.Type.RACE, race.name());
        List<Modifier> modifiers = new ArrayList<>();
        modifiers.add(new Modifier(source, Stat.SPEED, Operation.ADD, race.speed()));
        race.abilityIncreases().forEach((ability, increase) ->
                modifiers.add(new Modifier(source, new Target.AbilityScore(ability), Operation.ADD, increase)));
        return modifiers;
    }

    private static Optional<ClassLevel> classLevel(ClassDetails details, Optional<Subclass> subclass,
            ClassChoice choice, List<String> problems) {
        CharacterClass base = details.characterClass();
        CharacterClass characterClass = subclass.flatMap(Subclass::spellcastingAbility)
                .filter(ability -> base.progression() == CharacterClass.Progression.NONE)
                .map(ability -> new CharacterClass(base.name(), base.hitDie(), Optional.of(ability),
                        CharacterClass.Progression.THIRD, base.multiclassRequirement()))
                .orElse(base);
        try {
            return Optional.of(new ClassLevel(characterClass, choice.level(), choice.hitPointRolls()));
        } catch (IllegalArgumentException e) {
            problems.add(e.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<Armor> armorOf(Item item, List<String> problems) {
        if (item.armor().isEmpty()) {
            problems.add(item.name() + " is not armor");
        }
        return item.armor();
    }

    private List<InventoryItem> inventory(CharacterDocument document, List<String> warnings, List<String> problems) {
        List<InventoryLine> lines = document.inventory();
        List<InventoryItem> items = new ArrayList<>();
        for (InventoryLine line : lines) {
            String name = line.item() == null || line.item().name() == null ? "" : line.item().name().strip();
            if (name.isEmpty()) {
                continue; // a line the player has added but not filled in yet
            }
            if (line.quantity() < 0 || line.weight() != null && line.weight().signum() < 0) {
                problems.add(name + ": quantity and weight cannot be negative");
                continue;
            }
            BigDecimal weight = Optional.ofNullable(line.weight())
                    .or(() -> content.findItem(name).map(Item::weight))
                    .orElseGet(() -> {
                        warnings.add(name + " has no weight, counted as 0 lb."
                                + " Enter its weight, 0 if it weighs nothing");
                        return BigDecimal.ZERO;
                    });
            items.add(new InventoryItem(name, weight, line.quantity()));
        }
        // Worn armor and the shield are carried too, unless the player also listed them.
        Set<String> listed = items.stream().map(item -> item.name().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        Stream.concat(Optional.ofNullable(document.armor()).map(ContentRef::name).stream(),
                        document.shield() ? Stream.of("Shield") : Stream.empty())
                .filter(name -> !listed.contains(name.toLowerCase(Locale.ROOT)))
                .forEach(name -> content.findItem(name).map(Item::weight)
                        .ifPresent(weight -> items.add(new InventoryItem(name, weight, 1))));
        long attuned = lines.stream().filter(InventoryLine::attuned).count();
        if (attuned > MAX_ATTUNED) {
            warnings.add("Only " + MAX_ATTUNED + " items can be attuned, " + attuned + " are");
        }
        return items;
    }

    /** The subclass if the provider knows it; unknown ones only cost their features, so they are a warning. */
    private Optional<Subclass> subclass(ClassDetails details, ContentRef ref, List<String> warnings) {
        if (ref == null || ref.name() == null || ref.name().isBlank()) {
            return Optional.empty();
        }
        String className = details.characterClass().name();
        Optional<Subclass> found = content.findSubclass(className, ref.name());
        if (found.isEmpty()) {
            warnings.add("Unknown subclass '" + ref.name() + "' of " + className + ", its features are not counted");
        }
        return found;
    }

    private static <T> Optional<T> resolve(ContentRef ref, String kind, Function<String, Optional<T>> lookup,
            List<String> problems) {
        if (ref == null || ref.name() == null || ref.name().isBlank()) {
            problems.add("Choose a " + kind);
            return Optional.empty();
        }
        Optional<T> found = lookup.apply(ref.name());
        if (found.isEmpty()) {
            problems.add("Unknown " + kind + " '" + ref.name() + "'"
                    + (ref.source() == null ? "" : " from " + ref.source()));
        }
        return found;
    }

    /** Parses {@code score:STRENGTH}, {@code save:DEXTERITY}, {@code skill:STEALTH} or {@code stat:SPEED}. */
    static Optional<Target> target(String text) {
        String[] parts = text == null ? new String[0] : text.split(":", 2);
        if (parts.length != 2) {
            return Optional.empty();
        }
        try {
            return Optional.of(switch (parts[0]) {
                case "score" -> new Target.AbilityScore(Ability.valueOf(parts[1]));
                case "save" -> new Target.SavingThrow(Ability.valueOf(parts[1]));
                case "skill" -> Skill.valueOf(parts[1]);
                case "stat" -> Stat.valueOf(parts[1]);
                default -> throw new IllegalArgumentException(parts[0]);
            });
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
