# 24. Spell slots to tick off

Date: 2026-12-22. Status: accepted, replaces the note on used slots in ADR 21

## Context

The sheet showed how many spell slots a character has, but not how many are left. At the table the players counted on paper.

## Decisions

**A circle for each slot, next to its level.** They fill from the left like the death saves, and both use the same component. The document stores how many slots of each level are used, not how many are left, so a new level brings its new slot unused.

**Two buttons for resting, for slots only.** "Long rest" frees all slots, "Short rest" those of pact magic, and is only there for a warlock. A long rest that also restores hit points and clears the death saves was rejected: one wrong tap would overwrite numbers nobody can bring back. Circles without buttons were rejected because a high-level caster would have to clear nine levels after every long rest.

**The PDF shows the used slots too,** in the field the sheet has for them.

## Consequences

- Features that bring back slots in another way, such as Arcane Recovery, are entered by hand: a tap on a used slot frees it.
- If a character loses slots, the number stored may be higher than the slots there are. The sheet then shows all of them as used, until the next long rest.
