# 10. The character sheet in the frontend

Date: 2026-12-21. Status: accepted

## Context

M3 part 2 shows the sheet in the browser. The project requires a mobile-first, one-handed, dark interface with high contrast, hit points, armor class, initiative and proficiency bonus always in view, and an explanation for every derived value. The layout follows the grouping of the German sheet by André Taendler, without its graphics or font.

## Decisions

**Explanations open in a bar at the bottom.** Tapping or clicking any value shows its parts ("15 = Chain Shirt 13 + Dexterity 2") in one bar above the tab bar. It works the same with finger and mouse and stays within thumb reach. It uses the HTML popover attribute, so closing by tapping elsewhere or pressing Escape comes with the browser. A small window next to each value was rejected because placing it at the screen edge needs CSS anchor positioning or our own code; showing all explanations at once crowds the sheet.

**The sheet is the form.** Every input is edited where it appears, and the values are recalculated through `POST /api/sheet` while the player types. Race, class, armor and items are plain text fields for now; part 3 puts the content search into the same component (`RefInput`). A separate edit page would show the same data twice.

**Changes save themselves.** 0.4 seconds after the last change the sheet recalculates and saves. Leaving the page saves before the next page loads, and closing the tab sends the last change with `keepalive`. A save button was rejected because it is easily forgotten at the table.

**Tabs at the bottom on phones, columns on desktop.** Abilities, Combat, Spells, Gear and Notes sit in a bottom bar within thumb reach. From 900 px wide all sections show side by side and the tab bar disappears. Changed in ADR 23.

**Cinzel and amber.** Headings and labels use Cinzel (SIL Open Font License, bundled through Fontsource so it works offline), the rest the system font. Amber has the best contrast of the accent colours tried on the dark background.

**Vitest for logic only.** Pure functions such as the explanation text have unit tests. The interface is checked by hand in the browser; browser tests with Playwright were rejected for now because they need their own browsers and a running backend.

## Consequences

- Two tabs on the same character overwrite each other: the last save wins. Acceptable while every user has their own characters.
- Feats are stored but not looked up; their list is one name per line. The same went for spells until ADR 21.
- The death saves component is the student's task of this part.
