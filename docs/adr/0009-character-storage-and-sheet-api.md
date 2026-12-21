# 9. Character storage and the sheet API

Date: 2026-12-21. Status: accepted

## Context

M3 adds characters: the player's input must be stored, and the frontend needs every derived value with its explanation, while the player edits and during the guided creation.

## Decisions

**One JSON document per character, holding only input.** The table `player_character` keeps id, name, change date and the input as `jsonb`. Derived values are never stored, as the project requires. Normalised tables for class levels, inventory, spells and so on were rejected: many tables and migrations for data that is always loaded and saved as a whole.

**Drafts are allowed.** Whatever the player entered is stored, even without a class. Missing texts and lists become empty, missing numbers and checkboxes 0 and false (Jackson 3 refuses that by default, so it is configured). Only calculating needs a complete character.

**Calculating does not store.** `POST /api/sheet` takes a document and returns all derived values, `PUT /api/characters/{id}` stores it. The frontend can show values while the player types, before anything is saved. If something is missing the answer is `422` with a list of problems in plain English ("Choose a race", "Unknown race 'Tabaxi' from wikidot") rather than a single error. Problems that do not stop the calculation, such as an unmet multiclass requirement or more than three attuned items, come as warnings in the sheet.

**Content is referenced by name and source.** The calculation looks every reference up through the composite provider each time. Fixes to the source data apply at once; if a provider is switched off later, its references become problems instead of silently wrong values.

**The player ticks proficiencies.** Saving throws, skills and expertise are checkboxes, as on the paper sheet; Open5e lists most proficiency choices only as text. Ability score increases the player chooses, such as the half-elf's or those at level 4, are one map on top of the race's fixed increases.

**Explanations are labelled on the server.** Each part of a value comes with an English label ("Chain Shirt 13 + Dexterity 2"), so the tooltip needs no knowledge of the engine's types.

## Consequences

- A shield adds 2 as an `ADD` modifier. Inventory items without a weight count as 0 lb with a warning.
- There is no login and no limit on document size yet. Both come with M6, before the public demo.
- Deleting characters is the student's task of this part.
