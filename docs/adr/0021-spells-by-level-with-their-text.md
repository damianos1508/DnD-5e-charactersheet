# 21. Spells by level, with their text

Date: 2026-12-22. Status: accepted, replaces the plain text list of ADR 10 and ADR 12

## Context

The spells of a character were a text box with one name per line. Nothing told a cantrip from a 9th level spell, and nothing said what a spell does. The rules content knew both: the PDF export already sorted the spells by level (ADR 14).

## Decisions

**The sheet groups the spells by level.** Cantrips come first, then 1st to 9th level, as on the printed sheet. Levels without a spell are left out. A tap on a spell opens casting time, range, duration and components, and from there its effect and what it does at higher levels. Concentration and rituals are marked in the list, because only one concentration spell can be active at a time.

**The document still holds names only.** The level and the text come from the rules content each time, so characters from before need no change. A spell the rules content does not know stays in the list under "Own spells".

**Spells are kept for reading offline.** They lie next to the copies of the characters (ADR 18), and come along whenever a copy is made or a sheet is opened.

**Details are looked up with `?name=`, not in the path.** The server refuses a path with an encoded slash or percent sign, and three SRD spells have a slash, such as Blindness/Deafness. This also covers names the players make up.

## Consequences

- The app does not check how many spells a character may know, or whether they are on the list of the class.
- Used spell slots cannot be ticked off in the app, only in the exported PDF. Changed in ADR 24.
- A character whose copy was made before this change gets its spells offline once its sheet was opened, or once it changed.
