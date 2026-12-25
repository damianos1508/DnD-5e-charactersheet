# 6. Combat values: armor class, hit points, attacks and carrying

Date: 2026-12-20. Status: accepted

## Context

Part 2 of the rules engine adds armor class, hit points, hit dice, initiative, speed, attacks and carrying capacity. Each needed a decision the original plan left open.

## Decisions

**Armor class: a list of formulas, the best one wins.** Without armor, AC is 10 + DEX unless a formula such as Mage Armor (13 + DEX) or Unarmored Defense (10 + DEX + CON) gives more. Worn armor is a separate input rather than one more formula, because it brings rules no formula has: medium armor caps DEX at +2, heavy armor ignores DEX, may need a minimum Strength (otherwise speed -10 ft) and may impose disadvantage on Stealth. Unarmored formulas only apply while no armor is worn. A shield is an ordinary `ADD` modifier. The alternative, worn armor only with manual overrides for special cases, would not recalculate when DEX changes.

**Hit points: rolled, otherwise average.** The very first character level always gets the full hit die. Every later level takes the player's roll if there is one, otherwise the average (half the die + 1). Constitution counts once per level and applies retroactively. Every level after the first adds at least 1 hit point, as the errata of the Player's Handbook say. "Always average" was rejected because it cannot represent a rolled sheet.

**Attacks: the player chooses ability and proficiency**, as on the paper sheet. The engine only calculates bonus, damage and their explanation. Special rules such as Hex Warrior (Charisma for weapon attacks) therefore need no code. The engine does not check whether a choice is legal. Deriving everything from weapon properties was rejected as much more code for a check the player can do. Added in M4: the player also chooses whether the ability modifier adds to the damage, because most spell attacks such as Eldritch Blast and the off-hand attack leave it out, while Agonizing Blast puts it back.

**Carrying: basic rule only for now.** Capacity is 15 × STR, pushing, dragging and lifting 30 × STR. The variant encumbrance rule needs the weight of every item, which arrives with the content provider in M2.

**Units are those of the rules**, feet and pounds. Converting to metres and kilograms is a display concern.

## Consequences

- Armor effects are modifiers the engine adds itself, so they show up in explanations like any other ("speed 20 = 30 race - 10 chain mail").
- Disadvantage is a new operation. Advantage and disadvantage cancel out, and passive Perception loses 5 with disadvantage.
- Size does not change carrying capacity yet. All PHB races are Small or Medium, which share the same limits.
- Magic weapons (+1 and so on) are not modelled yet. They will come with items in M2.
