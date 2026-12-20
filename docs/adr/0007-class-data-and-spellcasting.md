# 7. Class data and spellcasting

Date: 2026-12-20. Status: accepted

## Context

Spellcasting and multiclassing need rules data per class: the spellcasting ability, how levels count towards spell slots, and the multiclass requirement. So far a class level only knew its name, level and hit die.

## Options

1. **A separate `CharacterClass`** for what a class is, next to `ClassLevel` for what the player chose. The content provider will deliver `CharacterClass`.
2. **More fields on `ClassLevel`**: less rework, but player input and rules data mixed in one record of seven fields.
3. **A fixed table of the twelve PHB classes** in the engine: least input, but no subclasses with their own spellcasting such as the Eldritch Knight, no Wikidot classes, and rules content in two places.

## Decision

Option 1. A subclass that grants spellcasting is described as its class with that progression, for example "Fighter (Eldritch Knight)" with `THIRD`.

A multiclass requirement is a list of alternatives, each a set of abilities that all need 13, because the fighter accepts STR or DEX while the paladin needs STR and CHA. Unmet requirements are reported, not rejected: tables allow exceptions, and a later drop in a score must not make an existing character invalid.

Spell save DC and spell attack take the spellcasting ability, like weapon attacks, since a multiclass character can have several. Pact Magic is calculated from warlock levels alone and kept apart from other spell slots, as the rules require.

The spell slot table is rules data the engine owns, like the proficiency bonus. It is not content, because every source describes the same table.

## Consequences

- All tests needed new class fixtures, which now live in one place (`TestClasses`).
- Bonuses from items such as a Rod of the Pact Keeper are not modelled yet, like magic weapons they come with items in M2.
- Which classes a player may combine is shown as a warning by the frontend.
