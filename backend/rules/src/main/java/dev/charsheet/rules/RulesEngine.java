package dev.charsheet.rules;

import dev.charsheet.rules.DerivedValue.Part;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Derives every value from a {@link CharacterBuild}. Nothing is cached or stored.
 */
public final class RulesEngine {

    private static final int MEDIUM_ARMOR_DEXTERITY_CAP = 2;
    private static final int MULTICLASS_MINIMUM_SCORE = 13;
    /** 50 coins weigh a pound. */
    private static final BigDecimal COIN_WEIGHT = new BigDecimal("0.02");

    private final CharacterBuild build;
    private List<Modifier> modifiers;

    public RulesEngine(CharacterBuild build) {
        this.build = build;
        this.modifiers = build.modifiers();
        // Armor effects depend on Strength, which never depends on armor, so they can be derived without them.
        this.modifiers = Stream.concat(modifiers.stream(), armorEffects().stream()).toList();
    }

    public int proficiencyBonus() {
        return 2 + (build.totalLevel() - 1) / 4;
    }

    public int abilityModifier(Ability ability) {
        // The rules round down: a score of 7 gives -2, plain integer division would give -1.
        return Math.floorDiv(score(ability) - 10, 2);
    }

    public DerivedValue derive(Target target) {
        return switch (target) {
            case Target.AbilityScore(Ability ability) ->
                    applyModifiers(target, List.of(new Part(Rule.BASE, build.baseScores().get(ability))));
            case Target.SavingThrow(Ability ability) -> applyModifiers(target, List.of(modifierPart(ability)));
            case Skill skill -> applyModifiers(target, List.of(modifierPart(skill.ability())));
            case Stat.ARMOR_CLASS -> applyModifiers(target, armorClassBase());
            case Stat.INITIATIVE -> applyModifiers(target, List.of(modifierPart(Ability.DEXTERITY)));
            case Stat.SPEED -> applyModifiers(target, List.of());
            case Stat.HIT_POINT_MAXIMUM -> applyModifiers(target, hitPointBase());
        };
    }

    public DerivedValue passivePerception() {
        var perception = derive(Skill.PERCEPTION);
        List<Part> parts = new ArrayList<>();
        parts.add(new Part(Rule.BASE, 10));
        parts.addAll(perception.parts());
        if (perception.advantage()) {
            parts.add(new Part(Rule.ADVANTAGE, 5));
        } else if (perception.disadvantage()) {
            parts.add(new Part(Rule.DISADVANTAGE, -5));
        }
        return new DerivedValue(parts);
    }

    /** Hit dice by size, for example {@code {8=2}} for 2d8. */
    public SortedMap<Integer, Integer> hitDice() {
        return build.classLevels().stream().collect(Collectors.groupingBy(
                c -> c.characterClass().hitDie(), TreeMap::new, Collectors.summingInt(ClassLevel::level)));
    }

    public DerivedValue attackBonus(Ability ability, boolean proficient) {
        return new DerivedValue(proficient
                ? List.of(modifierPart(ability), new Part(Rule.PROFICIENCY_BONUS, proficiencyBonus()))
                : List.of(modifierPart(ability)));
    }

    public DerivedValue damageBonus(Ability ability) {
        return new DerivedValue(List.of(modifierPart(ability)));
    }

    /** For the spellcasting ability of one class. Multiclass characters can have several. */
    public DerivedValue spellSaveDc(Ability spellcastingAbility) {
        return new DerivedValue(List.of(new Part(Rule.BASE, 8),
                new Part(Rule.PROFICIENCY_BONUS, proficiencyBonus()), modifierPart(spellcastingAbility)));
    }

    public DerivedValue spellAttackBonus(Ability spellcastingAbility) {
        return attackBonus(spellcastingAbility, true);
    }

    /** Only warlock levels count. Empty without them. */
    public Optional<PactMagic> pactMagic() {
        int level = levelsWith(CharacterClass.Progression.PACT);
        if (level == 0) {
            return Optional.empty();
        }
        // The warlock table of the Player's Handbook.
        int slots = level == 1 ? 1 : level < 11 ? 2 : level < 17 ? 3 : 4;
        return Optional.of(new PactMagic(slots, Math.min(5, (level + 1) / 2)));
    }

    public List<Integer> spellSlots() {
        int spellcastingClasses = 0;
        for (ClassLevel classLevel : build.classLevels()) {
            var progression = classLevel.characterClass().progression();
            int level = classLevel.level();
            // Only classes that already have the Spellcasting feature count, see the class tables.
            if (progression == CharacterClass.Progression.FULL
                    || progression == CharacterClass.Progression.HALF_ROUNDED_UP
                    || (progression == CharacterClass.Progression.HALF && level >= 2)
                    || (progression == CharacterClass.Progression.THIRD && level >= 3)) {
                spellcastingClasses++;
            }
        }
        boolean multiclass = spellcastingClasses > 1;

        int casterLevel = 0;
        int halfProgression;
        int thirdProgression;
        for (ClassLevel classLevel : build.classLevels()) {
            int level = classLevel.level();
            if (multiclass) {
                halfProgression = level / 2;
            } else if (level < 2) {
                halfProgression = 0;
            } else {
                halfProgression = Math.ceilDiv(level, 2);
            }
            if (multiclass) {
                thirdProgression = level / 3;
            } else if (level < 3) {
                thirdProgression = 0;
            } else {
                thirdProgression = Math.ceilDiv(level, 3);
            }
            casterLevel += switch (classLevel.characterClass().progression()) {
                case FULL -> level;
                case HALF -> halfProgression;
                // Tasha's Cauldron of Everything: artificer levels round up, also when multiclassing.
                case HALF_ROUNDED_UP -> Math.ceilDiv(level, 2);
                case THIRD -> thirdProgression;
                case NONE, PACT -> 0;
            };
        }

        return SpellSlotTable.forCasterLevel(casterLevel);
    }

    /** Classes whose multiclass requirement is not met. A single class never has one. */
    public List<CharacterClass> unmetMulticlassRequirements() {
        if (build.classLevels().size() < 2) {
            return List.of();
        }
        return build.classLevels().stream()
                .map(ClassLevel::characterClass)
                .filter(c -> !c.multiclassRequirement().isEmpty() && c.multiclassRequirement().stream()
                        .noneMatch(abilities -> abilities.stream()
                                .allMatch(ability -> score(ability) >= MULTICLASS_MINIMUM_SCORE)))
                .toList();
    }

    /** In pounds. */
    public int carryingCapacity() {
        // shortcut: assumes a Small or Medium character like every PHB race, add the size multiplier for Tiny or Large.
        return 15 * score(Ability.STRENGTH);
    }

    /** In pounds. Above the carrying capacity, speed drops to 5 feet. */
    public int pushDragLiftLimit() {
        return 2 * carryingCapacity();
    }

    /** In pounds: every inventory line plus the coins. */
    public BigDecimal totalLoad() {
        BigDecimal total = BigDecimal.ZERO;
        for (InventoryItem item : build.inventory()) {
            total = total.add(item.weight().multiply(BigDecimal.valueOf(item.quantity())));
        }
        total = total.add(COIN_WEIGHT.multiply(BigDecimal.valueOf(build.coins())));
        return total;
    }

    private int levelsWith(CharacterClass.Progression progression) {
        return build.classLevels().stream()
                .filter(c -> c.characterClass().progression() == progression)
                .mapToInt(ClassLevel::level)
                .sum();
    }

    private int score(Ability ability) {
        return derive(new Target.AbilityScore(ability)).total();
    }

    private Part modifierPart(Ability ability) {
        return new Part(ability, abilityModifier(ability));
    }

    private List<Modifier> armorEffects() {
        List<Modifier> effects = new ArrayList<>();
        build.armor().ifPresent(armor -> {
            if (armor.strengthRequirement() > score(Ability.STRENGTH)) {
                effects.add(new Modifier(armor.source(), Stat.SPEED, Operation.ADD, -10));
            }
            if (armor.stealthDisadvantage()) {
                effects.add(new Modifier(armor.source(), Skill.STEALTH, Operation.DISADVANTAGE));
            }
        });
        return effects;
    }

    private List<Part> armorClassBase() {
        return build.armor().map(this::armorParts).orElseGet(this::bestUnarmoredParts);
    }

    private List<Part> armorParts(Armor armor) {
        Part base = new Part(armor.source(), armor.baseArmorClass());
        Part dexterity = modifierPart(Ability.DEXTERITY);
        return switch (armor.category()) {
            case LIGHT -> List.of(base, dexterity);
            case MEDIUM -> List.of(base,
                    new Part(Ability.DEXTERITY, Math.min(dexterity.value(), MEDIUM_ARMOR_DEXTERITY_CAP)));
            case HEAVY -> List.of(base);
        };
    }

    private List<Part> bestUnarmoredParts() {
        List<Part> unarmored = List.of(new Part(Rule.BASE, 10), modifierPart(Ability.DEXTERITY));
        return build.armorClassFormulas().stream()
                .map(formula -> Stream.concat(Stream.of(new Part(formula.source(), formula.base())),
                        formula.abilities().stream().map(this::modifierPart)).toList())
                .reduce(unarmored, (best, candidate) -> sum(candidate) > sum(best) ? candidate : best);
    }

    private List<Part> hitPointBase() {
        List<Part> parts = new ArrayList<>();
        List<ClassLevel> classes = build.classLevels();
        int constitution = abilityModifier(Ability.CONSTITUTION);
        int raised = 0;
        for (int i = 0; i < classes.size(); i++) {
            ClassLevel classLevel = classes.get(i);
            // The very first character level always gets the full hit die, every other level a roll or the average.
            int maximumLevels = i == 0 ? 1 : 0;
            int averageLevels = classLevel.level() - maximumLevels - classLevel.hitPointRolls().size();
            int hitDie = classLevel.characterClass().hitDie();
            int hitPoints = maximumLevels * hitDie
                    + classLevel.hitPointRolls().stream().mapToInt(Integer::intValue).sum()
                    + averageLevels * (hitDie / 2 + 1);
            // PHB errata: a level gained adds at least 1 hit point, however low Constitution is.
            raised += classLevel.hitPointRolls().stream().mapToInt(roll -> Math.max(0, 1 - constitution - roll)).sum()
                    + averageLevels * Math.max(0, 1 - constitution - (hitDie / 2 + 1));
            parts.add(new Part(new Source(Source.Type.CLASS, classLevel.characterClass().name()), hitPoints));
        }
        parts.add(new Part(Ability.CONSTITUTION, constitution * build.totalLevel()));
        if (raised > 0) {
            parts.add(new Part(Rule.MINIMUM_PER_LEVEL, raised));
        }
        return parts;
    }

    private DerivedValue applyModifiers(Target target, List<Part> base) {
        List<Modifier> applicable = modifiers.stream().filter(m -> m.target().equals(target)).toList();

        List<Part> parts = new ArrayList<>(base);
        if (has(applicable, Operation.EXPERTISE)) {
            parts.add(new Part(Rule.PROFICIENCY_BONUS, proficiencyBonus()));
            parts.add(new Part(Rule.EXPERTISE, proficiencyBonus()));
        } else if (has(applicable, Operation.PROFICIENCY)) {
            parts.add(new Part(Rule.PROFICIENCY_BONUS, proficiencyBonus()));
        } else if (build.jackOfAllTrades() && (target instanceof Skill || target == Stat.INITIATIVE)) {
            parts.add(new Part(Rule.JACK_OF_ALL_TRADES, proficiencyBonus() / 2));
        }
        partsOf(applicable, Operation.ADD).forEach(parts::add);

        int sum = sum(parts);
        List<Part> result = partsOf(applicable, Operation.SET).reduce((earlier, later) -> later)
                .or(() -> partsOf(applicable, Operation.MINIMUM)
                        .filter(minimum -> minimum.value() > sum)
                        .max(Comparator.comparingInt(Part::value)))
                .map(List::of)
                .orElse(parts);
        boolean advantage = has(applicable, Operation.ADVANTAGE);
        boolean disadvantage = has(applicable, Operation.DISADVANTAGE);
        return new DerivedValue(result, advantage && !disadvantage, disadvantage && !advantage);
    }

    private static int sum(List<Part> parts) {
        return parts.stream().mapToInt(Part::value).sum();
    }

    private static boolean has(List<Modifier> modifiers, Operation operation) {
        return modifiers.stream().anyMatch(m -> m.operation() == operation);
    }

    private static Stream<Part> partsOf(List<Modifier> modifiers, Operation operation) {
        return modifiers.stream()
                .filter(m -> m.operation() == operation)
                .map(m -> new Part(m.source(), m.value()));
    }
}
