# 23. Skills and combat in view, the rest in tabs

Date: 2026-12-22. Status: accepted, replaces the columns on desktop of ADR 10 and moves the features of ADR 22 into a tab there

## Context

On desktop all sections showed at once in up to three columns. The more a character owned, the longer the page became: a level 2 character with 14 items and 10 spells was five windows high on a laptop. Players scrolled between their skills, attacks and spells all the time, past race, classes and base scores, which only change with a level up.

## Decisions

**What every turn needs stays in view.** From 1200 px wide the abilities with the skills, and combat with the attacks, stand still on the left; features, spells, gear and character share the third column as tabs. From 768 px, such as a tablet or a phone held sideways, only the abilities stand still, and combat is a tab too. On phones held upright all six are tabs at the bottom, as before. Rejected: everything on one page without tabs, only more compact. It needs no click, but was still up to three windows high.

**What is only entered once has a tab of its own.** "Character" takes the place of "Notes": the notes at the top, then race, classes, base scores, proficiencies, background and modifiers. The abilities tab keeps what is rolled. A draft that still misses its race, class or scores opens on this tab.

**Lists have one line per entry.** The inventory names its columns once above the list instead of at every item, and leaves out where an item comes from. An attack takes two lines: what to roll to hit, then the damage dice with their bonus right beside them.

**What is used most, or stays short, comes first.** Attacks stand above armor and death saves, and coins above the inventory, which grows with every find.

## Consequences

- The same character is now 1.1 to 1.3 windows high on the laptop, and the abilities and gear tabs on the phone are half as long. Only the character tab is longer than two windows.
- Changing a base score takes a tab change; the abilities show the results only.
- If the window is too low for the skills or the attacks, their column scrolls on its own.
- Changing the tab starts at its top; the app does not remember how far each tab was scrolled.
