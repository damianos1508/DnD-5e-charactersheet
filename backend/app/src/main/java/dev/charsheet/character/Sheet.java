package dev.charsheet.character;

import dev.charsheet.rules.Ability;
import dev.charsheet.rules.PactMagic;
import dev.charsheet.rules.Skill;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * All derived values of a character. Distances in feet, weights in pounds. {@code pactMagic} is null without warlock
 * levels. {@code warnings} do not stop the calculation, such as an unmet multiclass requirement.
 */
public record Sheet(
        int proficiencyBonus,
        Map<Ability, AbilityValues> abilities,
        Map<Skill, Value> skills,
        Value passivePerception,
        Value armorClass,
        Value initiative,
        Value speed,
        Value hitPointMaximum,
        Map<Integer, Integer> hitDice,
        List<AttackValues> attacks,
        List<Spellcasting> spellcasting,
        List<Integer> spellSlots,
        PactMagic pactMagic,
        int carryingCapacity,
        int pushDragLiftLimit,
        BigDecimal totalLoad,
        List<String> warnings) {

    public record AbilityValues(Value score, int modifier, Value savingThrow) {
    }

    public record AttackValues(String name, Value attackBonus, Value damageBonus, String damage) {
    }

    /** One entry per spellcasting ability, so a warlock/bard has one for Charisma. */
    public record Spellcasting(Ability ability, Value spellSaveDc, Value spellAttackBonus) {
    }
}
