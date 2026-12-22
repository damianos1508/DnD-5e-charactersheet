package dev.charsheet.pdf;

import static java.util.stream.Collectors.joining;

import dev.charsheet.character.Attack;
import dev.charsheet.character.CharacterDocument;
import dev.charsheet.character.ClassChoice;
import dev.charsheet.character.ContentRef;
import dev.charsheet.character.EquipmentProficiency;
import dev.charsheet.character.InventoryLine;
import dev.charsheet.character.Sheet;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.Feature;
import dev.charsheet.content.Subclass;
import dev.charsheet.content.Trait;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.PactMagic;
import dev.charsheet.rules.Skill;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The values a PDF form can show, by name: ability.STRENGTH.modifier, attack.1.name and so on (ADR 14). Numbered
 * items also get a summary, their one line on the extra page when the form has no row left for them.
 */
final class PdfValues {

    static final String CHECKED = "true";

    // Race traits the sheet shows as numbers elsewhere, and background benefits that are proficiencies or equipment:
    // neither belongs in a list of features. The sheet in the browser has the same rules in features.ts (ADR 22).
    private static final Set<String> NOT_FEATURES = Set.of("Ability Score Increase", "Age", "Alignment", "Size",
            "Speed", "Equipment", "Languages", "Skill Proficiencies", "Tool Proficiencies",
            "Suggested Characteristics");

    private final Map<String, String> values = new LinkedHashMap<>();
    private final CharacterDocument document;
    private final Sheet sheet;
    private final ContentProvider content;

    private PdfValues(CharacterDocument document, Sheet sheet, ContentProvider content) {
        this.document = document;
        this.sheet = sheet;
        this.content = content;
    }

    static Map<String, String> of(CharacterDocument document, Sheet sheet, ContentProvider content) {
        PdfValues pdf = new PdfValues(document, sheet, content);
        pdf.character();
        pdf.abilities();
        pdf.combat();
        pdf.gear();
        pdf.spells();
        pdf.features();
        return pdf.values;
    }

    private void character() {
        put("name", document.name());
        put("player", document.player());
        put("alignment", document.alignment());
        put("experiencePoints", count(document.experiencePoints()));
        put("race", withoutBook(name(document.race())));
        put("background", name(document.background()));
        put("classes", document.classes().stream()
                .map(c -> name(c.characterClass()) + " " + c.level()
                        + (name(c.subclass()).isEmpty() ? "" : " (" + name(c.subclass()) + ")"))
                .collect(joining(" / ")));
        put("personalityTraits", document.personalityTraits());
        put("ideals", document.ideals());
        put("bonds", document.bonds());
        put("flaws", document.flaws());
        put("appearance", document.appearance());
        put("backstory", document.backstory());
        put("notes", document.notes());
    }

    private void abilities() {
        for (Ability ability : Ability.values()) {
            Sheet.AbilityValues scores = sheet.abilities().get(ability);
            put("ability." + ability + ".score", String.valueOf(scores.score().total()));
            put("ability." + ability + ".modifier", signed(scores.modifier()));
            put("save." + ability, signed(scores.savingThrow().total()));
            check("save." + ability + ".proficient", document.savingThrowProficiencies().contains(ability));
        }
        for (Skill skill : Skill.values()) {
            put("skill." + skill, signed(sheet.skills().get(skill).total()));
            check("skill." + skill + ".proficient", document.skillProficiencies().contains(skill));
            check("skill." + skill + ".expertise", document.skillExpertise().contains(skill));
        }
        put("proficiencyBonus", signed(sheet.proficiencyBonus()));
        check("jackOfAllTrades", document.jackOfAllTrades());
        check("inspiration", document.inspiration());
        for (EquipmentProficiency proficiency : EquipmentProficiency.values()) {
            check("proficiency." + proficiency, document.equipmentProficiencies().contains(proficiency));
        }
        put("otherWeapons", document.otherWeapons());
        check("otherWeapons.proficient", !document.otherWeapons().isBlank());
        numbered("language", document.languages());
        numbered("tool", document.tools());
    }

    private void combat() {
        put("passivePerception", String.valueOf(sheet.passivePerception().total()));
        put("armorClass", String.valueOf(sheet.armorClass().total()));
        put("initiative", signed(sheet.initiative().total()));
        put("speed", sheet.speed().total() + " ft"); // the German sheet would be read in metres otherwise
        put("hitPointMaximum", String.valueOf(sheet.hitPointMaximum().total()));
        put("currentHitPoints", String.valueOf(document.currentHitPoints()));
        put("temporaryHitPoints", count(document.temporaryHitPoints()));
        put("hitDice", sheet.hitDice().entrySet().stream()
                .sorted(Map.Entry.<Integer, Integer>comparingByKey().reversed())
                .map(dice -> dice.getValue() + "d" + dice.getKey())
                .collect(joining(" + ")));
        for (int i = 1; i <= 3; i++) {
            check("deathSaves.success." + i, i <= document.deathSaveSuccesses());
            check("deathSaves.failure." + i, i <= document.deathSaveFailures());
        }
        for (int i = 0; i < sheet.attacks().size(); i++) {
            Sheet.AttackValues computed = sheet.attacks().get(i);
            Attack attack = document.attacks().get(i);
            String key = "attack." + (i + 1);
            String bonus = signed(computed.attackBonus().total());
            int damageBonus = computed.damageBonus().total();
            // shortcut: the first word counts as the dice, so "2d6 + 1d6 fire" puts "+ 1d6 fire" into the type;
            // split dice and type properly if players write damage like that.
            String[] diceAndType = blankToEmpty(computed.damage()).strip().split("\\s+", 2);
            String damage = (diceAndType[0] + (damageBonus == 0 ? "" : " " + signed(damageBonus))).strip();
            String type = diceAndType.length > 1 ? diceAndType[1] : "";
            put(key + ".name", computed.name());
            put(key + ".bonus", bonus);
            put(key + ".damage", damage);
            put(key + ".damageType", type);
            put(key + ".ability", attack.ability() == null ? "" : attack.ability().name());
            check(key + ".proficient", attack.proficient());
            put(key + ".summary", (blankToEmpty(computed.name()) + " " + bonus + ", " + damage + " " + type).strip());
        }
    }

    private void gear() {
        put("coins.platinum", count(document.coins().platinum()));
        put("coins.gold", count(document.coins().gold()));
        put("coins.electrum", count(document.coins().electrum()));
        put("coins.silver", count(document.coins().silver()));
        put("coins.copper", count(document.coins().copper()));
        Map<String, Integer> numbers = new HashMap<>();
        for (InventoryLine line : document.inventory()) {
            String name = name(line.item());
            if (name.isEmpty()) {
                continue;
            }
            String list = line.attuned() ? "attuned" : "item";
            String key = list + "." + numbers.merge(list, 1, Integer::sum);
            String weight = line.weight() == null ? "" : plain(line.weight());
            put(key + ".name", name);
            put(key + ".quantity", String.valueOf(line.quantity()));
            put(key + ".weight", weight);
            put(key + ".summary",
                    name + " (" + line.quantity() + (weight.isEmpty() ? "" : ", " + weight + " lb") + ")");
        }
        put("totalLoad", plain(sheet.totalLoad()) + " lb");
        put("pushDragLift", sheet.pushDragLiftLimit() + " lb");
    }

    private void spells() {
        put("spellcasting.classes", document.classes().stream()
                .filter(choice -> content.findClass(name(choice.characterClass()))
                        .flatMap(details -> details.characterClass().spellcastingAbility()).isPresent()
                        || !name(choice.subclass()).isEmpty()
                        && content.findSubclass(name(choice.characterClass()), name(choice.subclass()))
                        .flatMap(Subclass::spellcastingAbility).isPresent())
                .map(choice -> name(choice.characterClass()))
                .collect(joining(" / ")));
        put("spellcasting.ability", sheet.spellcasting().stream()
                .map(casting -> casting.ability().name().substring(0, 3)).collect(joining(" / ")));
        put("spellcasting.saveDc", sheet.spellcasting().stream()
                .map(casting -> String.valueOf(casting.spellSaveDc().total())).collect(joining(" / ")));
        put("spellcasting.attackBonus", sheet.spellcasting().stream()
                .map(casting -> signed(casting.spellAttackBonus().total())).collect(joining(" / ")));
        PactMagic pact = sheet.pactMagic();
        for (int level = 1; level <= 9; level++) {
            int slots = level <= sheet.spellSlots().size() ? sheet.spellSlots().get(level - 1) : 0;
            int pactSlots = pact != null && pact.slotLevel() == level ? pact.slots() : 0;
            put("spellSlots." + level, slots(slots, pactSlots));
            put("usedSpellSlots." + level, slots(Math.min(document.usedSpellSlots().getOrDefault(level, 0), slots),
                    Math.min(document.usedPactSlots(), pactSlots)));
        }
        Map<String, Integer> numbers = new HashMap<>();
        for (ContentRef spell : document.spells()) {
            String name = name(spell);
            if (name.isEmpty()) {
                continue;
            }
            String list = content.findSpell(name).map(found -> "spell." + found.level()).orElse("spell.unknown");
            String key = list + "." + numbers.merge(list, 1, Integer::sum);
            put(key + ".name", name);
            put(key + ".summary", name);
        }
    }

    /** Both kinds on one line, as they share a field: "2 + 1 pact". */
    private static String slots(int slots, int pactSlots) {
        List<String> parts = new ArrayList<>();
        if (slots > 0) {
            parts.add(String.valueOf(slots));
        }
        if (pactSlots > 0) {
            parts.add(pactSlots + " pact");
        }
        return String.join(" + ", parts);
    }

    /** Names only: the full texts would not fit, and the rules are in the SRD. */
    private void features() {
        List<String> lines = new ArrayList<>();
        for (ClassChoice choice : document.classes()) {
            String className = name(choice.characterClass());
            content.findClass(className).ifPresent(details ->
                    lines.addAll(featureLines(className, details.features(), choice.level())));
            String subclassName = name(choice.subclass());
            if (!subclassName.isEmpty()) {
                content.findSubclass(className, subclassName).ifPresent(subclass ->
                        lines.addAll(featureLines(subclass.name(), subclass.features(), choice.level())));
            }
        }
        String background = name(document.background());
        if (!background.isEmpty()) {
            content.findBackground(background).ifPresent(found -> found.benefits().stream()
                    .map(Trait::name)
                    .filter(name -> !NOT_FEATURES.contains(name))
                    .forEach(name -> lines.add(found.name() + ": " + name)));
        }
        document.feats().stream().filter(feat -> feat != null && !feat.isBlank())
                .forEach(feat -> lines.add("Feat: " + feat.strip()));
        put("features", String.join("\n", lines));
        String race = name(document.race());
        if (!race.isEmpty()) {
            content.findRace(race).ifPresent(found -> put("raceTraits", found.traits().stream()
                    .map(Trait::name)
                    .filter(name -> !NOT_FEATURES.contains(name))
                    .distinct()
                    .collect(joining("\n"))));
        }
    }

    /** "Fighter 2: Action Surge" for every feature gained up to the given level, by the level first gained. */
    private static List<String> featureLines(String source, List<Feature> features, int level) {
        return features.stream()
                .filter(feature -> !feature.levels().isEmpty())
                .filter(feature -> firstLevel(feature) <= level)
                .sorted(Comparator.comparing(PdfValues::firstLevel))
                .map(feature -> source + " " + firstLevel(feature) + ": " + feature.name())
                .toList();
    }

    private static int firstLevel(Feature feature) {
        return Collections.min(feature.levels());
    }

    private void put(String key, String value) {
        if (value != null && !value.isBlank()) {
            values.put(key, value.strip());
        }
    }

    /** Blank entries leave no gap, so the sheet's lines fill from the top. */
    private void numbered(String list, List<String> entries) {
        int number = 0;
        for (String entry : entries) {
            if (!entry.isBlank()) {
                put(list + "." + ++number + ".name", entry);
            }
        }
    }

    private void check(String key, boolean checked) {
        if (checked) {
            values.put(key, CHECKED);
        }
    }

    /** "Changeling (Eberron - Rising from the Last War)" is too long for its box, a mark of Unearthed Arcana not. */
    static String withoutBook(String race) {
        return race.replaceFirst(" \\((?!UA\\b|Unearthed)[^()]+\\)$", "");
    }

    private static String name(ContentRef ref) {
        return ref == null ? "" : blankToEmpty(ref.name()).strip();
    }

    private static String blankToEmpty(String text) {
        return text == null ? "" : text;
    }

    private static String signed(int value) {
        return value >= 0 ? "+" + value : String.valueOf(value);
    }

    /** Empty for 0, so the paper shows an empty box rather than a zero. */
    private static String count(int number) {
        return number > 0 ? String.valueOf(number) : "";
    }

    private static String plain(BigDecimal number) {
        return number.stripTrailingZeros().toPlainString();
    }
}
