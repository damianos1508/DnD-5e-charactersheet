# 25. Ability score increases the player chooses

Date: 2026-12-22. Status: accepted, replaces the note on chosen increases in ADR 12

## Context

Some races leave ability score increases to the player: a half-elf raises two scores of their choice. The steps for a new character did not mention it, so it was easily forgotten, and nothing on the sheet pointed it out.

## Decisions

**The step for the abilities asks for them.** For such a race it shows the rule and a field next to each score. Showing only the rule, and leaving the entry to the sheet, was rejected because it is as easily forgotten.

**The sheet warns until one is entered.** This also reaches characters made before.

**The rule is recognised by its words.** The rules content has it only as text, so the server looks for "choice", "choose", "either" or "different" in the trait "Ability Score Increase". It does not read how many points there are to spend; the player reads that in the rule.

## Consequences

- Nobody checks whether the points entered match the rule.
- Whoever adds the points to the base scores instead keeps seeing the warning, as the sheet cannot tell.
