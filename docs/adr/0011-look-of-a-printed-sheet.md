# 11. The look of a printed sheet, with our own logo

Date: 2026-12-21. Status: accepted

## Context

The first version of the sheet used rounded cards with filled backgrounds and looked like any web app. The student asked for something more natural and closer to the game, and named what to leave out: purple or neon gradients, glow, glass and blur, rounded cards with soft shadows, a kicker line above titles, emoji, icon tiles, gradient text, bouncing, elastic, zooming or spinning motion, decorative particles, mouse effects, and monospace as a costume for body text. The project already rules out parchment textures and ornate frames. The colours stay.

## Decisions

**A printed sheet as the model.** Inputs are writing lines with their label in small Cinzel capitals underneath, as on paper. Sections are thin square frames with their title set into the top line. The header values sit in square boxes with their name below. Proficiency, inspiration and death saves are circles to fill in. Lists of characters are ruled lines like a ledger. Considered and rejected: only squaring the corners, which still looks like an app, and warmer leather-like surfaces, which change the colours but not the structure.

**Our own d20 instead of the D&D logo.** The ampersand logo with the dragon is a trademark of Wizards of the Coast. The SRD licence covers the rules text, not trademarks, and the public demo in M6 must not use it or an imitation of it. A twenty-sided die drawn in lines is clearly about the game and belongs to us. It is the app's logo, its favicon and later its PWA icon. Considered: a plain wordmark, and a seal with a monogram, which says less about the game.

## Consequences

- Checkboxes are drawn by the app (`appearance: none`). In Windows high-contrast mode they fall back to system colours so their state stays visible.
- Lines that carry meaning (writing lines, checkboxes) keep a contrast of at least 3:1 against the background; lines that only group may be fainter.
- New screens, such as the guided creation in M3 part 3, follow the same style from `frontend/src/app.css`.
