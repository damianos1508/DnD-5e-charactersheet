# 14. PDF export into the player's own copy of the sheet

Date: 2026-12-21. Status: accepted

## Context

M4 exports a character as a filled PDF. The template is the German character sheet by André Taendler, v2.8.2. It is copyrighted, so it never enters the repository. The form has 591 fields on four pages.

Three properties of the form shape the export:

- Its font, ScalaSans, is not embedded.
- 44 fields calculate themselves with JavaScript: modifiers, saving throws, skills and load. The formulas follow the basic rules only. They know nothing of manual modifiers, feature effects (ADR 13) or disadvantage.
- Some boxes continue on another page: class features on page 1 and 2, backstory and career in two columns.

## Decisions

**The template comes from a path in the configuration.** `PDF_TEMPLATE` points to the player's own copy. Without it, `GET /api/pdf` answers `available: false` and the sheet shows no PDF button. An upload in the browser was rejected for now. It would make the server read PDFs from strangers, and it only matters for the public demo in M6, where the copy may not lie on the server.

**A YAML file maps fields to values.** `resources/pdf/taendler-2.8.2.yml` names, for each PDF field, a value of `PdfValues`, such as `ability.STRENGTH.modifier`. Rows such as attacks, items and spells are lists: a range of row numbers and one field name pattern per column. Another version of the sheet needs only another YAML file.

**Our values replace the form's calculations.** Every calculated field gets the value of the app, and the export removes the form's scripts. The form stays fillable, for example to tick off spell slots, but it no longer recalculates. Rejected:

- Keeping the scripts. Any edit in a PDF reader would recalculate everything with the basic rules and lose modifiers and features.
- Flattening the form into a print-only sheet. Then nothing could be ticked off at the table.

**Helvetica instead of the missing font.** Every PDF reader has it, so nothing is embedded and the file stays as small as the template. It covers German and English; any other character becomes "?". Embedding a free font was rejected for the larger file.

**Text that does not fit takes smaller type, then flows onto an extra page.** Multiline fields that share a value form one text. It fills the first box and continues in the next. Like the sheet's own automatic size, the last box first tries smaller type in half-point steps down to 7 points. If the text still does not fit, it keeps its size and ends with "(continued on the extra page)". The same goes for list items without a free row, such as a sixth attack, item 53 or a spell whose level the content does not know. They follow on added A4 pages in plain text.

**The race box leaves out the book.** A Wikidot version such as "Changeling (Mordenkainen Presents: Monsters of the Multiverse)" is too long for its box, so the sheet shows "Changeling". The mark "(UA)" stays, because it says the race is playtest material.

**Missing input stays empty, but features come from the content.** The names of race traits and of class, subclass and background features up to the character's level fill their boxes. Generic traits like "Speed" or "Size" are left out, because the sheet shows them elsewhere. Age, senses and the like stay empty for handwriting, as decided in M3. Languages, tools and the proficiency boxes are filled since ADR 20. Texts stay English like the app.

## Consequences

- Tests use a small form built in the test with a few field names of the real one. Whether every field name in the YAML exists in the real sheet is only checked by hand. A missing field is logged as a warning.
- Damage is split at the first space: "1d10 force" becomes dice "1d10" plus the attack's bonus, and type "force".
- The public demo has no PDF export until an upload is added.
