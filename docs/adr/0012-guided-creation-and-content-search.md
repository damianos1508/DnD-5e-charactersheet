# 12. Guided creation and content search

Date: 2026-12-21. Status: accepted

## Context

A new character follows the order of the Player's Handbook: race, class, ability scores, background, equipment. After that the player edits the sheet freely. Everything that names SRD content (race, class, subclass, background, armor, items) needs a search that shows where an entry comes from. A name that is not in the SRD must stay possible, for homebrew.

## Decisions

**Steps on their own page.** "New character" opens `/characters/new` with five steps, Back and Next, and the steps listed at the top to jump between them. Nothing is stored until "Create character"; then the sheet opens. Considered: hints on the sheet itself, which hardly guide a beginner who sees the whole sheet at once, and all steps on one long page, which is unwieldy on a phone. Leaving the page before the end discards the draft; it is only a few choices.

**Our own combobox.** One component, `RefInput`, follows the ARIA combobox pattern: suggestions while typing, arrow keys, Enter, Escape, and the source next to every suggestion. Leaving the field with a name that matches a suggestion picks it; any other name is kept without a source. Considered: the browser's `datalist`, which cannot show the source and looks different in every browser, and a component library, which adds a dependency for about a hundred lines.

**Two endpoints for content.** `GET /api/content/search?type=RACE&query=elf` returns names with their attribution, at most 20, names starting with the query first. `GET /api/content/{races|classes|backgrounds|items}/{name}` returns one entry, or 404. Both go through the `ContentProvider` port, so the Wikidot provider of M5 appears in the search without changes here.

**What the steps show.** For a picked entry the key figures (speed and ability increases, hit die and saving throws, weight, cost, armor class or damage) and its SRD text to unfold. A class's proficiencies and starting equipment are kept as text from Open5e; the equipment step shows them to read, and the player picks items with the search. Turning "(a) a rapier or (b) a longsword" into buttons was considered and rejected: the text is not uniform enough to parse reliably.

**Ability scores.** Standard array, point buy (27 points, 8 to 15) and rolled. For rolled scores the player rolls at the table and enters the six results; the app only assigns them. Rolling in the app would come close to the dice log, which is out of scope. An assignment offers only the values still free, so a value cannot be used twice.

**Starting class.** The class of the first step is the starting class; its saving throws are set. Skills are ticked on the sheet afterwards, as the class text says which ones are allowed.

## Consequences

- The subclass search lists subclasses of all classes; the search does not know the chosen class. Changed by ADR 20: it now lists only those of the chosen class.
- Spells keep their plain text list on the sheet; a search per line would need its own list editor.
- Half-elf and other chosen ability increases are still set on the sheet, not in the steps.
