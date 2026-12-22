# 22. Class, subclass and race features on the sheet

Date: 2026-12-22. Status: accepted, adds to ADR 10, ADR 18 and ADR 21

## Context

The paper sheet has a large box for class features. The app showed them only while a character was created, and wrote their names into the PDF (ADR 14). During the game nobody could look up what a feature does.

## Decisions

**Features get a tab of their own.** On phones it is the sixth tab, between Combat and Spells; on desktop it is a section between the same two (a tab there too since ADR 23). Rejected: a box under the attacks, which makes the combat tab long and mixes in traits that have nothing to do with fighting; a box under the notes, where nobody looks for it.

**Only features up to the current level are listed.** That is what the character has, as on paper and in the PDF, and a level up brings the new ones by itself. A feature that improves later shows the level at which it was gained. Rejected: later features in a folded block or in grey, which helps with planning but is easily mistaken for something the character can already do.

**The list follows the PDF.** Each class with its subclass, by the level of that class, then the race and the background, and the feats by name. General traits such as "Size" and "Languages" are left out, because the sheet shows them elsewhere.

**The browser builds the list from the rules content, as it does for the spells (ADR 21).** It asks for each class, subclass, race and background once per page load, and keeps them for reading offline along with the copies of the characters. A class or race the rules content does not know gets a line saying so, and the others still show their features, although no values can be calculated then. Rejected: a list from the server, together with the calculated values. The PDF could have used the same list, but it would be empty whenever the values are.

**One test case ties the sheet to the PDF.** The rules for the list now exist twice, in `features.ts` and in `PdfValues.java`. Both test suites read the same file, `features/multiclass.json`, with an invented character and the lines expected from it. A change on one side only makes a test fail.

## Consequences

- The tab bar is full: six labels just fit on a screen 360 pixels wide.
- Choices within a feature, such as the fighting style, are not marked; the text lists all options.
- Uses of a feature, such as rages per day, cannot be ticked off in the app.
- A character whose copy was made before this change gets its features offline once its sheet was opened, or once it changed.
