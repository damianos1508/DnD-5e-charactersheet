# 5. Typed modifiers and structured derivations

Date: 2026-12-20. Status: accepted

## Context

Derived values are never stored, they are calculated from base values and a list of modifiers. Every result must be able to explain itself, for example "AC 15 = 10 + 2 DEX + 3 armour". A modifier needs a way to name the value it changes.

## Options

Modifier target:

1. **Sealed interface**: skills are targets themselves, saving throws and ability scores are small records. The compiler checks that every kind of target is handled, but storing a target needs a conversion later.
2. **One flat enum**: easy to store, but every skill and ability exists twice, with a manual mapping between them.
3. **Text keys**: extensible, but typing mistakes go unnoticed.

Explanation:

1. **Structured list of parts**: independent of the display language and easy to test, but the frontend has to format it.
2. **Finished text**: ready to show, but puts the display language into the engine.

## Decision

A sealed `Target` interface and a structured `DerivedValue`. Its total is not a field but the sum of its parts, so an explanation can never contradict its value.

Modifiers are applied in a fixed order, independent of their order in the list:

1. Proficiency bonus (once, twice with expertise) and additions.
2. `MINIMUM` replaces the result if it is higher. This is how items such as a headband that "makes" a score 19 work in 5e.
3. `SET` replaces everything. It is meant for manual overrides. With several, the last one in the list wins.

Jack of All Trades is a checkbox on the character, as on the PDF sheet, instead of a modifier per skill. The engine adds half the proficiency bonus wherever no proficiency applies.

## Consequences

- A new kind of target does not compile until `RulesEngine.derive` handles it.
- `MINIMUM` and `SET` show up as a single part, because the replaced parts no longer contribute.
- Ability modifiers and the proficiency bonus are plain numbers. Their explanation is the ability score (itself a derived value) and the total level.
- The player has to tick Jack of All Trades. The engine does not check that they have two bard levels. Since 2026-12-22 the sheet warns a bard from level 2 on until it is ticked.
