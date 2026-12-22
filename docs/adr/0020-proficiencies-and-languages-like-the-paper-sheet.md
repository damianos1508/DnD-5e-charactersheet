# 20. Proficiencies and languages like the paper sheet

Date: 2026-12-22. Status: accepted

## Context

The paper sheet has boxes for light, medium and heavy armor, shields, simple and martial weapons, a line for other weapons, and six lines each for languages and for tools and other proficiencies. Until now the app left all of them to the notes and the PDF left them empty (ADR 14). Wearing armor without proficiency changes the rules: disadvantage on Strength and Dexterity rolls, and no spellcasting.

## Decisions

**Boxes for armor and weapons, a line for other weapons, a text field each for languages and tools.** The six kinds are a fixed set in the document, ticked by the player as with skills (ADR 9). Languages and tools are one entry per line, like feats. Rejected: a searchable list of languages and tools, because Open5e has no list of them and players write entries like "+1 of your choice".

**The creation wizard ticks the boxes of the starting class.** It reads the "Armor:" and "Weapons:" lines of the class text, as Open5e and Wikidot both write them. "All armor" ticks light, medium and heavy; "Simple and martial weapons" ticks both groups. Every other weapon goes to the other weapons line. Languages and tools stay empty, because classes and backgrounds mostly offer choices.

**Armor or a shield without proficiency is a warning.** The sheet still calculates, as for the other warnings (ADR 13). The engine does not apply the disadvantage itself.

**The subclass search knows the class.** `GET /api/content/search?type=SUBCLASS&forClass=Warlock` lists only the subclasses of that class, in the wizard and on the sheet. Without `forClass` it lists all, as before.

## Consequences

- Characters stored before have no box ticked, so a worn armor shows a warning until the player ticks it.
- A class text the parser does not recognise leaves the boxes empty, which the player sees in the warning.
- On the PDF, more than six languages or tools continue on the extra page. A line too long for its field gets smaller type down to 5 points; the rest is cut off.
- A homebrew class name finds no subclasses.
