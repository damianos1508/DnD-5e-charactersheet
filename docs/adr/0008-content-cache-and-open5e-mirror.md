# 8. Content cache and Open5e mirror

Date: 2026-12-21. Status: accepted

## Context

Open5e's API v2 serves the SRD 5.1 as the document `srd-2014`: 13 races, 12 classes with one subclass each, 1 background, 319 spells and 237 items. The app needs fast autocompletion, has to keep working when Open5e is down, and must show the source and licence of every entry. Open5e describes rules well for items and spells, but for classes it has no field for how levels count towards spell slots, nor for the multiclass requirement.

## Decisions

**Mirror once instead of fetching on demand.** On startup the app copies every Open5e endpoint whose content type is still empty in the cache; with the SRD that takes a few seconds. Searching and autocompletion then run against PostgreSQL. Fetching each entry on first use was rejected: autocompletion would call the API on every keystroke, and searching would only know what had been looked at before. An endpoint that fails is logged and retried on the next start; the app starts anyway.

**One cache table holding Open5e's answer unchanged.** `content_cache` stores source, type, key, name, licence note, fetch date and the JSON as `jsonb`. Converting into domain objects happens on every read, which costs little and means mapping bugs are fixed without fetching again. Storing converted objects would need a new download after every mapping change; one table per type would need migrations for data that is only read.

**A small supplement table for class data.** Progression (full, half, pact, none) and multiclass requirement come from a table of the twelve SRD classes in the Open5e adapter. The spellcasting ability is read from the class text ("Charisma is your spellcasting ability"). Parsing everything from text was rejected because it breaks when Open5e changes its formatting; asking the player was rejected because the guided character creation should fill these in. ADR 7 rejected such a table inside the rules engine. Here it only completes one source.

**Only the SRD.** Entries of other documents are dropped even if the API ignored the filter, and the client follows pagination links only on the configured host.

**Lookups by name, ignoring case.** Names are what other providers share; keys like `srd_warlock` are Open5e's own. Search finds names containing the query, those starting with it first, and treats `%` and `_` literally.

**The composite asks providers in order.** The first provider with an answer wins, so Open5e beats Wikidot. Search results are merged, and a name found earlier hides the same name later.

## Consequences

- To refresh, delete the rows of a type; the next start mirrors it again.
- The SRD is thin: one background, one feat, one subclass per class and no Hexblade. More content needs the Wikidot provider (M5) or manual entry.
- The half-elf's two free ability increases are not parsed; the trait text describes them and the player picks them in M3.
- The shield has no armor data in Open5e. Its +2 is an `ADD` modifier, as in the engine tests.
- Tests use shortened real SRD answers, allowed by CC-BY-4.0 with the notice next to them. Wikidot tests will use invented content instead.
